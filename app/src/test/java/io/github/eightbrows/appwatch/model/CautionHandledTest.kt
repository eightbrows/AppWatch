package io.github.eightbrows.appwatch.model

import io.github.eightbrows.appwatch.data.db.AppEventEntity
import io.github.eightbrows.appwatch.data.db.AppPolicyEntity
import io.github.eightbrows.appwatch.data.record.ChangeDetector
import io.github.eightbrows.appwatch.data.record.ChangeType
import io.github.eightbrows.appwatch.data.record.PolicyState
import io.github.eightbrows.appwatch.data.record.StatusChangeReason
import io.github.eightbrows.appwatch.data.record.TrackedApp
import io.github.eightbrows.appwatch.data.status.AppStatusEntry
import io.github.eightbrows.appwatch.data.status.AppStatusRules
import io.github.eightbrows.appwatch.data.status.FilterItem
import io.github.eightbrows.appwatch.data.status.StatusFilter
import io.github.eightbrows.appwatch.data.transfer.FileRows
import io.github.eightbrows.appwatch.ui.top.TopLists
import io.github.eightbrows.appwatch.widget.WidgetStatusDecider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/**
 * 4つ目の確認状態「要注意（対応済み）」の決まり（仕様書 4章・6章）。
 * 確認状態の画面・絞り込み・トップの「すべて」では要注意として扱い、トップの「確認が必要」・ウィジェット・件数には数えない。
 */
class CautionHandledTest {

    private val pending = ReviewStatus.CAUTION
    private val handled = ReviewStatus.CAUTION_HANDLED

    // ---- 件数（ウィジェットの赤・設定メニュー・取り込みの確認） ----

    @Test
    fun 対応済みは要注意の件数に数えない() {
        assertTrue(CautionRule.counts(pending, isEnabled = true))
        assertFalse(CautionRule.counts(handled, isEnabled = true))
        assertFalse(CautionRule.counts(handled, isEnabled = false))
        // 対応済みは「要注意で無効」と同じく、対応が済んだもの
        assertTrue(CautionRule.isHandled(handled, isEnabled = true))
        assertTrue(CautionRule.isHandled(pending, isEnabled = false))
        assertFalse(CautionRule.isHandled(pending, isEnabled = true))
        assertTrue(handled.isCaution)
        assertEquals(ReviewStatus.CAUTION, handled.group)
    }

    // ---- トップ・ウィジェット ----

    private fun summary(pkg: String, status: ReviewStatus, enabled: Boolean = true, isNew: Boolean = false, warnings: Set<AppWarning> = emptySet()) =
        AppSummary(
            packageName = pkg,
            name = pkg,
            versionName = "1.0",
            kind = AppKind.USER_INSTALLED,
            source = InstallSource.GOOGLE_PLAY,
            warnings = warnings,
            reviewStatus = status,
            adminMemo = null,
            installedAt = LocalDateTime.of(2026, 11, 1, 0, 0),
            isNew = isNew,
            isEnabled = enabled,
        )

    @Test
    fun 対応済みはトップの確認が必要に出ず_すべての要注意の組に出る() {
        val apps = listOf(
            summary("b_handled", handled, isNew = true, warnings = setOf(AppWarning.DEBUG_SIGNATURE)),
            summary("c_pending", pending),
            summary("a_off", pending, enabled = false),
            summary("a_handled", handled),
            summary("z_pending", pending),
            summary("u", ReviewStatus.UNCONFIRMED),
        )
        val lists = TopLists.from(apps)
        // 「確認が必要」：要注意（対応待ち）で有効の2件と、未確認の1件だけ
        assertEquals(setOf("c_pending", "z_pending"), lists.cautionCards.map { it.packageName }.toSet())
        assertTrue(lists.changedCards.isEmpty())
        assertEquals(listOf("u"), lists.unconfirmed.map { it.packageName })
        assertEquals(3, lists.needsReviewCount)
        // 「すべて」：要注意の組に、対応待ち（有効）→ 対応済み（有効）→ 無効の順
        val caution = lists.allSections.first { it.first == ReviewStatus.CAUTION }.second.map { it.packageName }
        assertEquals(listOf("c_pending", "z_pending", "a_handled", "b_handled", "a_off"), caution)
        // ウィジェット：赤は対応待ちで有効の2件だけ、「確認が必要」は未確認の1件
        assertEquals(2 to 1, WidgetStatusDecider.countApps(apps))
        // 対応済みしかなければ、ウィジェットは赤にもオレンジにもならない
        assertEquals(0 to 0, WidgetStatusDecider.countApps(listOf(summary("h", handled, isNew = true))))
    }

    // ---- 確認状態の画面（組・並び） ----

    private fun entry(pkg: String, status: ReviewStatus, present: Boolean = true, enabled: Boolean = true) = AppStatusEntry(
        packageName = pkg,
        name = pkg,
        versionName = "1.0",
        kind = AppKind.USER_INSTALLED,
        source = InstallSource.GOOGLE_PLAY,
        installerPackage = null,
        initiatingPackage = null,
        warnings = emptySet(),
        status = status,
        statusReason = null,
        adminMemo = null,
        isPresent = present,
        isPreRegistered = false,
        isEnabled = enabled,
        isSelf = false,
        firstInstallTime = 0,
        lastUpdateTime = 0,
        removedAt = if (present) null else 1,
        reinstalledAt = null,
        signatureChangedAt = null,
    )

    private val entries = listOf(
        entry("a_gone", pending, present = false),
        entry("b_handled", handled),
        entry("c_off", handled, enabled = false),
        entry("d_pending", pending),
        entry("a_handled", handled),
        entry("e_gone_handled", handled, present = false),
        entry("u", ReviewStatus.UNCONFIRMED),
        entry("ok", ReviewStatus.OK),
    )

    @Test
    fun 確認状態の画面では要注意の組に入り_対応待ち_対応済み_無効_未導入の順() {
        val visible = AppStatusRules.visible(entries, StatusFilter.ALL, "")
        val sections = AppStatusRules.sections(visible)
        assertEquals(listOf(ReviewStatus.CAUTION, ReviewStatus.UNCONFIRMED, ReviewStatus.OK), sections.map { it.first })
        assertEquals(
            listOf("d_pending", "a_handled", "b_handled", "c_off", "a_gone", "e_gone_handled"),
            sections[0].second.map { it.packageName },
        )
        // 見出しの「要注意 n件」は対応待ちと対応済みの合計
        assertEquals(6, sections[0].second.size)
    }

    // ---- 絞り込み ----

    @Test
    fun 絞り込みの要注意は対応待ちと対応済みの合計で_内訳は片方だけ切り替えられる() {
        val counts = StatusFilter.counts(entries)
        assertEquals(2, counts[FilterItem.CAUTION_PENDING]) // a_gone, d_pending
        assertEquals(4, counts[FilterItem.CAUTION_HANDLED])
        assertEquals(counts[FilterItem.STATUS_CAUTION], counts[FilterItem.CAUTION_PENDING]!! + counts[FilterItem.CAUTION_HANDLED]!!)

        fun shown(enabled: Set<FilterItem>) = AppStatusRules.visible(entries, enabled, "").map { it.packageName }.toSet()
        // 対応済みだけ外す
        assertEquals(setOf("a_gone", "d_pending", "u", "ok"), shown(StatusFilter.ALL - FilterItem.CAUTION_HANDLED))
        // 対応待ちだけ外す
        assertEquals(setOf("b_handled", "c_off", "a_handled", "e_gone_handled", "u", "ok"), shown(StatusFilter.ALL - FilterItem.CAUTION_PENDING))
        // 「要注意」を外すと2つまとめて出ない（内訳のオン・オフは覚えたまま、効かない）
        assertEquals(setOf("u", "ok"), shown(StatusFilter.ALL - FilterItem.STATUS_CAUTION))
        assertFalse(StatusFilter.isActive(FilterItem.CAUTION_HANDLED, StatusFilter.ALL - FilterItem.STATUS_CAUTION))
        assertTrue(StatusFilter.isActive(FilterItem.CAUTION_HANDLED, StatusFilter.ALL))
        // 「絞り込み」の数：内訳を1つ外すと1。親を外した時は、効かない内訳は数えない
        assertEquals(1, StatusFilter.changedCount(StatusFilter.DEFAULT_ENABLED - FilterItem.CAUTION_HANDLED))
        assertEquals(1, StatusFilter.changedCount(StatusFilter.DEFAULT_ENABLED - FilterItem.STATUS_CAUTION - FilterItem.CAUTION_HANDLED))
        // 初期値では内訳もオン。前の版で保存した値（内訳の名前がない）を読んでも、内訳はオン
        assertTrue(FilterItem.CAUTION_PENDING in StatusFilter.DEFAULT_ENABLED && FilterItem.CAUTION_HANDLED in StatusFilter.DEFAULT_ENABLED)
        assertTrue(FilterItem.CAUTION_HANDLED in StatusFilter.enabledFrom(StatusFilter.offFromSaved(setOf("KIND_SYSTEM"))))
    }

    // ---- まとめて変える操作 ----

    @Test
    fun まとめて問題なしは警告のあるアプリを除くまま_対応済みも対象になる() {
        val withWarning = entry("w", handled).copy(warnings = setOf(AppWarning.REINSTALLED))
        val plan = AppStatusRules.bulkOkPlan(listOf(entry("h", handled), withWarning, entry("p", pending)))
        assertEquals(listOf("h", "p"), plan.targets)
        assertEquals(1, plan.skippedWithWarnings)
    }

    // ---- 入れ直し・署名の変化で対応待ちに戻る ----

    private val t0 = 1_000L
    private val t1 = 2_000L
    private val t2 = 3_000L

    private fun installed(pkg: String, signer: String = "aaaa", firstInstall: Long = 100) = InstalledApp(
        packageName = pkg,
        name = pkg,
        versionName = "1.0",
        versionCode = 1,
        kind = AppKind.USER_INSTALLED,
        source = InstallSource.GOOGLE_PLAY,
        installerPackage = "com.android.vending",
        initiatingPackage = null,
        warnings = emptySet(),
        signerSha256 = listOf(signer),
        firstInstallTime = firstInstall,
        lastUpdateTime = firstInstall,
        isEnabled = true,
        isSelf = false,
    )

    private fun policy(pkg: String, status: ReviewStatus) =
        PolicyState(pkg, status, adminMemo = "学校で使う", isPreRegistered = false, provisionalName = null, statusReason = null, updatedAt = 0)

    private fun apply(previous: List<TrackedApp>, changed: List<TrackedApp>): List<TrackedApp> {
        val byPackage = previous.associateBy { it.packageName }.toMutableMap()
        changed.forEach { byPackage[it.packageName] = it }
        return byPackage.values.toList()
    }

    @Test
    fun 削除したアプリがまた入ると対応待ちに戻り_経緯に残る() {
        val base = ChangeDetector.baseline(listOf(installed("a"), installed("b")), t0)
        val policies = mapOf("a" to policy("a", handled), "b" to policy("b", pending))
        val removed = apply(base, ChangeDetector.diff(base, emptyList(), policies, t1).changedApps)
        val back = ChangeDetector.diff(removed, listOf(installed("a"), installed("b")), policies, t2)
        val reopened = back.changedPolicies.single()
        assertEquals("a", reopened.packageName)
        assertEquals(ReviewStatus.CAUTION, reopened.status)
        assertEquals(StatusChangeReason.REINSTALLED, reopened.statusReason)
        assertEquals("学校で使う", reopened.adminMemo)
        val change = back.changes.single { it.type == ChangeType.STATUS_CHANGED }
        assertEquals(handled, change.oldStatus)
        assertEquals(ReviewStatus.CAUTION, change.newStatus)
        assertEquals(StatusChangeReason.REINSTALLED, change.reason)
    }

    @Test
    fun チェックの間に入れ直されても対応待ちに戻る() {
        val base = ChangeDetector.baseline(listOf(installed("a", firstInstall = 100)), t0)
        val result = ChangeDetector.diff(base, listOf(installed("a", firstInstall = 500)), mapOf("a" to policy("a", handled)), t1)
        assertEquals(ReviewStatus.CAUTION, result.changedPolicies.single().status)
        assertEquals(StatusChangeReason.REINSTALLED, result.changes.single { it.type == ChangeType.STATUS_CHANGED }.reason)
    }

    @Test
    fun 署名が変わると対応待ちに戻る_ほかの確認状態は今の決まりのまま() {
        val base = ChangeDetector.baseline(listOf(installed("h"), installed("p"), installed("o")), t0)
        val policies = mapOf("h" to policy("h", handled), "p" to policy("p", pending), "o" to policy("o", ReviewStatus.OK))
        val result = ChangeDetector.diff(base, listOf(installed("h", "bbbb"), installed("p", "bbbb"), installed("o", "bbbb")), policies, t1)
        val byPackage = result.changedPolicies.associateBy { it.packageName }
        assertEquals(ReviewStatus.CAUTION, byPackage.getValue("h").status)
        assertEquals(StatusChangeReason.SIGNATURE_CHANGED, byPackage.getValue("h").statusReason)
        assertEquals(ReviewStatus.UNCONFIRMED, byPackage.getValue("o").status) // 問題なし → 未確認（今までどおり）
        assertNull(byPackage["p"]) // 対応待ちはそのまま
        // 戻すのは1回だけ（署名の変化と入れ直しで2回記録しない）
        assertEquals(1, result.changes.count { it.type == ChangeType.STATUS_CHANGED && it.packageName == "h" })
    }

    @Test
    fun 入れ直しも署名の変化もなければ対応済みのまま() {
        val base = ChangeDetector.baseline(listOf(installed("a")), t0)
        val result = ChangeDetector.diff(base, listOf(installed("a")), mapOf("a" to policy("a", handled)), t1)
        assertTrue(result.changedPolicies.isEmpty())
    }

    // ---- 書き出し ----

    @Test
    fun 書き出しの行は対応済みも往復できる() {
        val policy = AppPolicyEntity("", "a.b", handled, "残す", isPreRegistered = false, provisionalName = null, statusReason = StatusChangeReason.REINSTALLED, updatedAt = 7)
        assertEquals(policy, FileRows.policyOf(FileRows.policy(policy).toMap()))
        assertEquals("CAUTION_HANDLED", FileRows.policy(policy).toMap()["review_status"])
        val event = AppEventEntity(
            datasetId = "", occurredAt = 2_500, type = ChangeType.STATUS_CHANGED, packageName = "a.b", name = "A",
            versionName = null, versionCode = null, oldVersionName = null, oldVersionCode = null, source = null,
            isReinstall = false, oldStatus = pending, newStatus = handled, reason = StatusChangeReason.ADMIN,
            oldAdminMemo = null, newAdminMemo = null, oldReinstalledAt = null, oldSignatureChangedAt = null,
            oldPreRegistered = null, oldProvisionalName = null, newProvisionalName = null, operationId = "op-1",
        )
        assertEquals(event, FileRows.eventOf(FileRows.event(event).toMap()))
    }
}
