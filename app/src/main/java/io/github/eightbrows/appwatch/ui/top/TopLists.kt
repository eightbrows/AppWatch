package io.github.eightbrows.appwatch.ui.top

import io.github.eightbrows.appwatch.model.AppKind
import io.github.eightbrows.appwatch.model.AppSearch
import io.github.eightbrows.appwatch.model.AppSummary
import io.github.eightbrows.appwatch.model.CautionRule
import io.github.eightbrows.appwatch.model.AppWarning
import io.github.eightbrows.appwatch.model.ReviewStatus

/** トップ画面に出す一覧。画面の部品から切り離して、並び順を単体テストできるようにしている。 */
data class TopLists(
    /** 大きなカードで出すアプリ。要注意 → 警告あり → その他、の順。 */
    val cards: List<AppSummary>,
    /** 「まだ確認していないアプリ」の一覧。 */
    val unconfirmed: List<AppSummary>,
    /** 「すべて」で出す一覧。 */
    val all: List<AppSummary>,
) {
    /**
     * 検索で絞った一覧（アプリ名・パッケージ名の部分一致、大文字・小文字を区別しない）。
     * どの一覧にも同じように効かせ、並び順は変えない。空の検索なら、そのまま返す。
     */
    fun filtered(query: String, selfName: String? = null): TopLists {
        if (query.isBlank()) return this
        // 本アプリは、今の言語の名前（selfName）でも当たる
        val match = { app: AppSummary ->
            AppSearch.matches(app.name, app.packageName, query, extraName = selfName.takeIf { app.isSelf })
        }
        return TopLists(cards = cards.filter(match), unconfirmed = unconfirmed.filter(match), all = all.filter(match))
    }

    /** カードのうち要注意のもの（「要注意のアプリ」の見出しの下）。要注意（対応済み）はカードに出ない。 */
    val cautionCards: List<AppSummary> get() = cards.filter { it.reviewStatus == ReviewStatus.CAUTION }

    /** カードのうち要注意以外のもの（新しく入った・署名が変わった・再導入など。「新しく入った・変わったアプリ」の見出しの下）。 */
    val changedCards: List<AppSummary> get() = cards.filter { it.reviewStatus != ReviewStatus.CAUTION }

    /**
     * 「すべて」のタブの組：要注意（対応待ち・対応済み）→ 未確認 → 問題なし（確認状態の画面と同じ分け方）。
     * 組の中は [all] の順のまま。0件の組は入れない。
     */
    val allSections: List<Pair<ReviewStatus, List<AppSummary>>>
        get() = listOf(ReviewStatus.CAUTION, ReviewStatus.UNCONFIRMED, ReviewStatus.OK)
            .map { status -> status to all.filter { it.reviewStatus.group == status } }
            .filter { (_, apps) -> apps.isNotEmpty() }

    /** 「確認が必要」のタブの件数（3つの組の合計）。 */
    val needsReviewCount: Int get() = cards.size + unconfirmed.size

    companion object {
        /**
         * トップの振り分け（仕様書 6章）。[apps] には端末にあるアプリだけを渡す。
         * - カード：新しく入ったアプリ（最初のチェックより後に追加され、問題なしでない）、要注意のアプリ、
         *   署名が変わったアプリ（「問題なし」になるまで。オレンジ枠）
         * - まだ確認していないアプリ：確認状態が「未確認」のアプリのうち、カードに出ていないもの。
         *   種類（後から導入・プリインストール・システム）と有効・無効では区別しない（ステップ31までは「後から導入」だけだった）
         */
        fun from(apps: List<AppSummary>): TopLists {
            val cards = apps.filter { isCard(it) }.sortedWith(CardOrder)
            val cardPackages = cards.mapTo(HashSet()) { it.packageName }
            val unconfirmed = apps
                .filter {
                    it.reviewStatus == ReviewStatus.UNCONFIRMED && it.packageName !in cardPackages
                }
                .sortedByDescending { it.installedAt }
            return TopLists(cards = cards, unconfirmed = unconfirmed, all = apps.sortedWith(AllOrder))
        }

        /**
         * カードで出すか。署名が変わった警告は「問題なし」にした時点で消える（仕様書 4章）ので、
         * 警告が付いている間は「問題なし」になっていない。
         * 要注意（対応済み）と要注意で無効のアプリは対応が済んだものとして、カードに出さない（「すべて」には出る）。
         */
        private fun isCard(app: AppSummary): Boolean =
            !CautionRule.isHandled(app.reviewStatus, app.isEnabled) && (
                app.isNew ||
                    app.reviewStatus == ReviewStatus.CAUTION ||
                    (AppWarning.SIGNATURE_CHANGED in app.warnings && app.reviewStatus != ReviewStatus.OK)
                )

        /** カードの並び：要注意 → 警告あり → その他。同じ中では新しく入った順。 */
        internal val CardOrder: Comparator<AppSummary> =
            compareBy<AppSummary> { cardRank(it) }.thenByDescending { it.installedAt }

        /**
         * 「すべて」の並び：確認状態の組（要注意 → 未確認 → 問題なし）→ 組の中は、有効（要注意は対応待ち → 対応済み）
         * → 無効 → 名前。
         */
        internal val AllOrder: Comparator<AppSummary> =
            compareBy<AppSummary> { statusRank(it.reviewStatus) }
                .thenBy { inGroupRank(it) }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }

        /** 組の中の段：0 有効（対応待ち）、1 有効・対応済み、2 無効。 */
        private fun inGroupRank(app: AppSummary): Int = when {
            !app.isEnabled -> 2
            app.reviewStatus == ReviewStatus.CAUTION_HANDLED -> 1
            else -> 0
        }

        private fun cardRank(app: AppSummary): Int = when {
            app.reviewStatus == ReviewStatus.CAUTION -> 0
            app.warnings.isNotEmpty() -> 1
            else -> 2
        }

        private fun statusRank(status: ReviewStatus): Int = when (status.group) {
            ReviewStatus.CAUTION -> 0
            ReviewStatus.UNCONFIRMED -> 1
            else -> 2
        }
    }
}
