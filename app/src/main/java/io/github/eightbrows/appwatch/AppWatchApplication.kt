package io.github.eightbrows.appwatch

import android.app.Application
import android.os.Build
import android.util.Log
import io.github.eightbrows.appwatch.data.apps.AppClassifier
import io.github.eightbrows.appwatch.data.apps.PackageScanner
import io.github.eightbrows.appwatch.data.apps.ChangedPackagesReader
import io.github.eightbrows.appwatch.data.db.AppWatchDatabase
import io.github.eightbrows.appwatch.data.record.CheckRunner
import io.github.eightbrows.appwatch.data.record.QuickRemovalRules
import io.github.eightbrows.appwatch.data.record.DeviceEnvironment
import io.github.eightbrows.appwatch.data.record.RecordOutcome
import io.github.eightbrows.appwatch.data.record.RecordRepository
import io.github.eightbrows.appwatch.data.settings.SettingsRepository
import io.github.eightbrows.appwatch.data.transfer.DataSelector
import io.github.eightbrows.appwatch.data.transfer.TransferRepository
import io.github.eightbrows.appwatch.widget.AppWatchWidget
import io.github.eightbrows.appwatch.widget.WidgetLocale
import io.github.eightbrows.appwatch.work.MonitoringEffects
import io.github.eightbrows.appwatch.work.MonitoringPolicy
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** アプリ全体で1つだけ持つものを置く。 */
class AppWatchApplication : Application() {

    /** アプリが動いている間ずっと続く処理用。 */
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }

    val database: AppWatchDatabase by lazy { AppWatchDatabase.create(this) }

    /** この端末の情報（dataset と書き出しファイルに書く）。 */
    val deviceEnvironment: DeviceEnvironment by lazy {
        DeviceEnvironment(
            deviceModel = Build.MODEL,
            osVersion = "Android ${Build.VERSION.RELEASE}",
            sdkInt = Build.VERSION.SDK_INT,
            appVersion = BuildConfig.VERSION_NAME,
        )
    }

    val recordRepository: RecordRepository by lazy {
        RecordRepository(
            db = database,
            environment = deviceEnvironment,
            selfPackageName = packageName,
            // 開発版だけ、端末上のテストのテスト用パッケージを「入れてすぐ消した」から除く
            ignoredQuickPackages = QuickRemovalRules.ignoredPackages(packageName, BuildConfig.DEBUG),
        )
    }

    /** 書き出し・取り込み・復元（仕様書『ファイルとデータの決まり』）。 */
    val transferRepository: TransferRepository by lazy {
        TransferRepository(db = database, records = recordRepository, environment = deviceEnvironment)
    }

    /** 選択中のデータ（確認状態・履歴と比較・アプリの詳細で共通）。 */
    val dataSelector: DataSelector by lazy { DataSelector(settingsRepository, recordRepository, transferRepository) }

    val checkRunner: CheckRunner by lazy {
        val scanner = PackageScanner(this)
        CheckRunner(
            scope = appScope,
            scanner = { scanner.scan().map { AppClassifier.classify(it, packageName) } },
            recorder = recordRepository,
            // 初回設定が終わるまでは、自動のチェックを行わない
            isAutomaticCheckAllowed = { settingsRepository.setupState.first().completed },
            onRecorded = { outcome ->
                if (BuildConfig.DEBUG) logOutcome(outcome)
                // チェックのあとウィジェットを更新する（アプリを開いたときのチェックも含む）
                appScope.launch { AppWatchWidget.updateAll(this@AppWatchApplication) }
            },
            // 前回のチェックから変化したパッケージの問い合わせ（チェックの間に入れて消したアプリを拾う A）
            changedPackages = ChangedPackagesReader(this, settingsRepository),
        )
    }

    override fun onCreate() {
        super.onCreate()
        // 起動時と、初回設定・チェック間隔が変わったときに、見守りの仕組み（定期チェック・ウィジェット）を合わせる。
        // チェック間隔を変えたときは、新しい間隔で登録し直される。記録（データベース）はどの場合も消さない
        appScope.launch {
            combine(settingsRepository.setupState, settingsRepository.checkIntervalMinutes, MonitoringPolicy::decide)
                .distinctUntilChanged()
                .collect { decision -> MonitoringEffects.apply(this@AppWatchApplication, decision) }
        }
    }

    /** ウィジェットを更新する（言語やテーマを切り替えた後など）。画面が作り直されても続くよう、アプリ全体の処理で行う。 */
    fun refreshWidget(delayMillis: Long = 0) {
        appScope.launch {
            if (delayMillis > 0) {
                delay(delayMillis)
                WidgetLocale.notifyChanged()
            }
            AppWatchWidget.updateAll(this@AppWatchApplication)
        }
    }

    /** 開発版だけ、チェックの結果をログに出す（adb logcat -s AppWatch で見られる）。 */
    private fun logOutcome(outcome: RecordOutcome) {
        if (outcome.isBaseline) {
            Log.d(LOG_TAG, "baseline: ${outcome.appCount} apps")
            return
        }
        Log.d(LOG_TAG, "check: ${outcome.appCount} apps, ${outcome.changes.size} changes")
        outcome.changes.forEach { change ->
            val detail = buildList {
                change.oldVersionName?.let { add("${it} -> ${change.versionName}") }
                if (change.isReinstall) add("reinstall")
                change.newStatus?.let { add("${change.oldStatus} -> $it (${change.reason})") }
            }.joinToString(" ")
            Log.d(LOG_TAG, "  ${change.type} ${change.packageName} $detail")
        }
    }

    private companion object {
        const val LOG_TAG = "AppWatch"
    }
}
