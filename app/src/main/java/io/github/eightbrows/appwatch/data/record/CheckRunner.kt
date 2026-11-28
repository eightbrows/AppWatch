package io.github.eightbrows.appwatch.data.record

import io.github.eightbrows.appwatch.model.InstalledApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/** チェックの結果を保存する側（データベース）。テストでは偽物に差し替える。 */
interface CheckRecorder {
    /** 最後にチェックした時刻。まだ一度もなければ null。 */
    suspend fun lastCheckAt(): Long?

    /**
     * 今回取得したアプリを記録する（最初なら基準、2回目以降は変化）。
     * [changed] は、前回から変化したパッケージの問い合わせの結果（A）。あれば「入れてすぐ消した」アプリも記録する
     */
    suspend fun record(scanned: List<InstalledApp>, now: Long, changed: ChangedPackages? = null): RecordOutcome
}

/**
 * 前回のチェックから変化したパッケージの問い合わせ（A、仕様書 5章）。Android の部分は data.apps の ChangedPackagesReader。
 * [read] はチェックの直前に呼び、記録が済んだら [commit] で次の問い合わせの番号を保存する（記録に失敗したら保存しない）。
 */
interface ChangedPackagesSource {
    /** 変化したパッケージ。初めて（前回の番号がない）など、使えない時は null（番号だけ覚えて、次から使う） */
    suspend fun read(): Pending

    /** 記録が済んだ後に、次の問い合わせの番号を保存する。 */
    suspend fun commit(pending: Pending)

    /** 読んだ結果と、保存する番号。 */
    data class Pending(val changed: ChangedPackages?, val nextSequence: Int, val bootCount: Int)

    companion object {
        /** 問い合わせない（テスト・Android 8 より前など）。 */
        val NONE = object : ChangedPackagesSource {
            override suspend fun read() = Pending(changed = null, nextSequence = 0, bootCount = -1)
            override suspend fun commit(pending: Pending) = Unit
        }
    }
}

/** 1回のチェックで記録した内容。 */
data class RecordOutcome(
    /** 最初のチェック（基準を作った）なら true */
    val isBaseline: Boolean,
    val appCount: Int,
    val changes: List<AppChange>,
)

/** チェックの状態（画面の表示用）。 */
data class CheckState(
    val isChecking: Boolean = false,
    /** 直前のチェックに失敗したか */
    val failed: Boolean = false,
)

/** 1回のチェックの結末。 */
sealed interface CheckOutcome {
    data class Recorded(val outcome: RecordOutcome) : CheckOutcome

    /** 直前1分以内にチェック済みなので省略した */
    data object SkippedRecent : CheckOutcome

    /** 別のチェックが動いていたので省略した */
    data object AlreadyRunning : CheckOutcome

    /** 自動のチェックが許されていない（初回設定の前）ので行わなかった */
    data object NotAllowed : CheckOutcome

    data class Failed(val error: Exception) : CheckOutcome
}

/**
 * チェックを動かす（仕様書 5章）。アプリ全体で1つだけ持つ。
 * - 同時に2回は動かない（動いている間に頼まれたら省略する）
 * - 直前1分以内にチェック済みなら省略する（[force] のときを除く）
 * - 一覧の取得は裏のスレッドで行う
 */
class CheckRunner(
    private val scope: CoroutineScope,
    private val scanner: () -> List<InstalledApp>,
    private val recorder: CheckRecorder,
    private val clock: () -> Long = System::currentTimeMillis,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val minIntervalMillis: Long = MIN_INTERVAL_MILLIS,
    /** 自動のチェック（アプリを開いたとき・定期チェック）を行ってよいか。初回設定の前は false */
    private val isAutomaticCheckAllowed: suspend () -> Boolean = { true },
    private val onRecorded: (RecordOutcome) -> Unit = {},
    /** 前回から変化したパッケージの問い合わせ（A）。入れてすぐ消したアプリを拾うのに使う */
    private val changedPackages: ChangedPackagesSource = ChangedPackagesSource.NONE,
) {
    private val mutex = Mutex()
    private val forceNext = AtomicBoolean(false)
    private val _state = MutableStateFlow(CheckState())
    val state: StateFlow<CheckState> = _state.asStateFlow()

    /**
     * 次の [request] だけは1分以内でもチェックする。
     * アプリから削除やアプリ情報の画面を開いたとき、戻ってきてすぐに結果を反映するために使う。
     */
    fun forceNextRequest() {
        forceNext.set(true)
    }

    /** 裏でチェックを頼む（アプリを開いたとき・戻ってきたときなど）。自動のチェックが許されていなければ何もしない。 */
    fun request(): Job = scope.launch { checkIfAllowed(force = forceNext.getAndSet(false)) }

    /** 自動のチェックが許されていれば、チェックを1回行う（定期チェックもこれを使う）。 */
    suspend fun checkIfAllowed(force: Boolean = false): CheckOutcome {
        if (!isAutomaticCheckAllowed()) return CheckOutcome.NotAllowed
        return check(force)
    }

    /** チェックを1回行い、終わるまで待つ。初回設定の「最初のチェック」は、許可を見ずにこれを直接呼ぶ。 */
    suspend fun check(force: Boolean = false): CheckOutcome {
        if (!mutex.tryLock()) return CheckOutcome.AlreadyRunning
        try {
            if (!force && isRecentlyChecked()) return CheckOutcome.SkippedRecent
            _state.update { it.copy(isChecking = true) }
            // 変化したパッケージの問い合わせは、一覧を取る前に行う（取った後に変わった分は、次のチェックで問い合わせる）
            val pending = withContext(ioDispatcher) { changedPackages.read() }
            val scanned = withContext(ioDispatcher) { scanner() }
            val outcome = recorder.record(scanned, clock(), pending.changed)
            changedPackages.commit(pending)
            _state.value = CheckState(isChecking = false, failed = false)
            onRecorded(outcome)
            return CheckOutcome.Recorded(outcome)
        } catch (e: CancellationException) {
            _state.update { it.copy(isChecking = false) }
            throw e
        } catch (e: Exception) {
            _state.value = CheckState(isChecking = false, failed = true)
            return CheckOutcome.Failed(e)
        } finally {
            mutex.unlock()
        }
    }

    /**
     * チェックと同時に動かしてはいけない処理（復元）を行う。動いているチェックが終わるのを待ち、
     * 処理の間に頼まれたチェックは省略される。[block] には、端末のアプリを取得する関数を渡す。
     */
    suspend fun <T> exclusive(block: suspend (scan: suspend () -> List<InstalledApp>) -> T): T =
        mutex.withLock { block { withContext(ioDispatcher) { scanner() } } }

    private suspend fun isRecentlyChecked(): Boolean {
        val last = recorder.lastCheckAt() ?: return false
        val elapsed = clock() - last
        // 時計が戻された（elapsed が負）ときは、直前とはみなさない
        return elapsed in 0 until minIntervalMillis
    }

    companion object {
        const val MIN_INTERVAL_MILLIS: Long = 60_000
    }
}
