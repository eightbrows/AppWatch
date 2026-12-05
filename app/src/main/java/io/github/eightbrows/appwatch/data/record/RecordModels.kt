package io.github.eightbrows.appwatch.data.record

import io.github.eightbrows.appwatch.model.AppKind
import io.github.eightbrows.appwatch.model.AppWarning
import io.github.eightbrows.appwatch.model.InstallSource
import io.github.eightbrows.appwatch.model.ReviewStatus

// 記録で使う形。Room や Android の型を含まないので、比較の処理（ChangeDetector）を単体テストできる。
// 時刻はすべてエポックミリ秒。

/**
 * 記録している1件のアプリの状態（app_current の1行に相当）。
 * 端末から消えたアプリも [isPresent] = false で残す（再インストールを見分けるため）。
 */
data class TrackedApp(
    val packageName: String,
    val name: String,
    val versionName: String?,
    val versionCode: Long,
    val kind: AppKind,
    val source: InstallSource,
    val installerPackage: String?,
    val initiatingPackage: String?,
    val isEnabled: Boolean,
    /** 端末の情報だけで決まる警告（Google Play 以外・入手元が分からない・開発用の署名） */
    val staticWarnings: Set<AppWarning>,
    /** 今の署名の証明書（SHA-256）。作り手が変わっていないかを比べる */
    val signerSha256: List<String>,
    val firstInstallTime: Long,
    val lastUpdateTime: Long,
    val isPresent: Boolean,
    /** 記録で初めて見つけた時刻（基準なら最初のチェックの時刻） */
    val firstSeenAt: Long,
    /** 最初のチェックより後に追加された時刻（再インストールでは入れ直した時刻）。基準のアプリは null */
    val addedAt: Long?,
    /** 端末から消えたのを見つけた時刻。端末にあれば null */
    val removedAt: Long?,
    /** 以前に削除したアプリが再び入ったのを見つけた時刻 */
    val reinstalledAt: Long?,
    /** 署名が変わったのを見つけた時刻 */
    val signatureChangedAt: Long?,
    /** この行の内容が最後に変わった時刻 */
    val updatedAt: Long,
    /**
     * チェックとチェックの間に入って消えた（「入れてすぐ消した」）のを見つけた行か。
     * チェックで一度も見ていないアプリは、名前の代わりにパッケージ名を持ち、版・署名・入手元などは分からない
     */
    val quickRemoved: Boolean = false,
    /** 消えた時刻が幅でしか分からない時の、幅の始まり（終わりは [removedAt]）。時刻が分かれば null */
    val removedFrom: Long? = null,
) {
    /**
     * 画面に出す警告。開発用の署名・署名が変わった・再インストールは種類で区別しない。
     * 入手元の警告は「後から導入」のアプリだけ（記録に残っていても、ほかの種類では出さない）。
     */
    val warnings: Set<AppWarning>
        get() = buildSet {
            staticWarnings.filterTo(this) { kind == AppKind.USER_INSTALLED || !it.isSource }
            if (reinstalledAt != null) add(AppWarning.REINSTALLED)
            if (signatureChangedAt != null) add(AppWarning.SIGNATURE_CHANGED)
        }

    /** 最初のチェックより後に入ったアプリか（「新しく入ったアプリ」の判定に使う） */
    val isAddedAfterBaseline: Boolean get() = addedAt != null
}

/**
 * 変化の種類。データベースと書き出しファイルに名前で書くので、今ある名前は変えない。確認状態・管理者メモの変更と事前登録も「元に戻す」のために変化として記録する。
 */
enum class ChangeType {
    ADDED, REMOVED, UPDATED, ENABLED, DISABLED, SIGNATURE_CHANGED, RESET, STATUS_CHANGED, MEMO_CHANGED,

    /** 注意アプリの事前登録（確認状態・管理者メモ・仮のアプリ名をまとめて変える） */
    PRE_REGISTERED,

    /** 事前登録の解除（事前登録の印・確認状態・管理者メモ・仮のアプリ名を外す） */
    UNREGISTERED,

    /**
     * チェックとチェックの間に入って消えたアプリ（入れてすぐ消した）。分かるのはパッケージ名と時刻（または幅）だけ。
     * 時刻が幅の時は、[AppChange.occurredFrom]〜[AppChange.occurredAt]。
     */
    QUICK_REMOVED,

    /**
     * 記録やファイルにあった、このアプリが知らない種類（新しい版のアプリが書いたもの）。読んでも落ちないように使う。
     * 画面の一覧（履歴と比較）には出さず、アプリの詳細の「これまでの経緯」では「その他の変化」として出す
     */
    UNKNOWN,
    ;

    companion object {
        /** 名前から種類を読む。知らない名前は [UNKNOWN]。 */
        fun fromName(name: String): ChangeType = entries.firstOrNull { it.name == name } ?: UNKNOWN
    }
}

/** 確認状態が変わった理由。 */
enum class StatusChangeReason {
    /** 署名が変わったため「問題なし」を「未確認」に、「要注意（対応済み）」を「要注意（対応待ち）」に戻した */
    SIGNATURE_CHANGED,

    /** 削除したアプリがまた入ったため「要注意（対応済み）」を「要注意（対応待ち）」に戻した */
    REINSTALLED,

    /** 管理者が変更した */
    ADMIN,

    /** 「元に戻す」で取り消した */
    UNDO,
}

/** 変化1件（app_event の1行に相当）。 */
data class AppChange(
    val type: ChangeType,
    val packageName: String,
    val name: String,
    val occurredAt: Long,
    /** 追加・削除ではそのときのバージョン、更新では新しいバージョン */
    val versionName: String? = null,
    val versionCode: Long? = null,
    /** 更新の前のバージョン */
    val oldVersionName: String? = null,
    val oldVersionCode: Long? = null,
    /** そのときの入手元 */
    val source: InstallSource? = null,
    /** 追加のうち、以前に削除したアプリが再び入ったもの */
    val isReinstall: Boolean = false,
    /** 確認状態の変更（STATUS_CHANGED）の前後と理由 */
    val oldStatus: ReviewStatus? = null,
    val newStatus: ReviewStatus? = null,
    val reason: StatusChangeReason? = null,
    /** 管理者メモの変更（MEMO_CHANGED）の前後 */
    val oldAdminMemo: String? = null,
    val newAdminMemo: String? = null,
    /**
     * 「問題なし」にしたときに消した「以前に削除したアプリ」「署名が変わった」の警告の時刻（STATUS_CHANGED）。
     * 「元に戻す」で警告を戻すのに使う。消していなければ null
     */
    val oldReinstalledAt: Long? = null,
    val oldSignatureChangedAt: Long? = null,
    /** 事前登録・解除（PRE_REGISTERED・UNREGISTERED）の前の事前登録の印と、前後の仮のアプリ名 */
    val oldPreRegistered: Boolean? = null,
    val oldProvisionalName: String? = null,
    val newProvisionalName: String? = null,
    /** まとめて行った操作の番号（「元に戻す」で一括操作を1回として扱うため）。なければ null */
    val operationId: String? = null,
    /** 時刻が幅でしか分からない変化（入れてすぐ消した）の、幅の始まり。終わりは [occurredAt]。それ以外は null */
    val occurredFrom: Long? = null,
)

/** 管理者の設定（app_policy の1行に相当）。アンインストール後も残す。 */
data class PolicyState(
    val packageName: String,
    val status: ReviewStatus,
    val adminMemo: String?,
    val isPreRegistered: Boolean,
    /** 事前登録のときの仮のアプリ名（実際に入ったら端末上の名前を使う） */
    val provisionalName: String?,
    /** 確認状態が最後に変わった理由（署名が変わって「未確認」に戻した、など） */
    val statusReason: StatusChangeReason?,
    val updatedAt: Long,
)

/** 前回の記録と今回の取得を比べた結果。 */
data class DiffResult(
    /** 内容が変わった行だけ（追加・削除を含む） */
    val changedApps: List<TrackedApp>,
    val changes: List<AppChange>,
    /** 内容が変わった管理者の設定だけ */
    val changedPolicies: List<PolicyState>,
)
