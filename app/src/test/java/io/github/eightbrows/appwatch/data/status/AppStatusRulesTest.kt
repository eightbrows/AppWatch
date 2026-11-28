package io.github.eightbrows.appwatch.data.status

import io.github.eightbrows.appwatch.data.record.PolicyState
import io.github.eightbrows.appwatch.data.record.TrackedApp
import io.github.eightbrows.appwatch.model.AppKind
import io.github.eightbrows.appwatch.model.AppWarning
import io.github.eightbrows.appwatch.model.InstallSource
import io.github.eightbrows.appwatch.model.ReviewStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStatusRulesTest {

    private fun entry(
        pkg: String,
        name: String = pkg,
        status: ReviewStatus = ReviewStatus.UNCONFIRMED,
        kind: AppKind? = AppKind.USER_INSTALLED,
        source: InstallSource? = InstallSource.GOOGLE_PLAY,
        warnings: Set<AppWarning> = emptySet(),
        present: Boolean = true,
        enabled: Boolean = true,
        preRegistered: Boolean = false,
    ) = AppStatusEntry(
        packageName = pkg,
        name = name,
        versionName = "1.0",
        kind = kind,
        source = source,
        installerPackage = null,
        initiatingPackage = null,
        warnings = warnings,
        status = status,
        statusReason = null,
        adminMemo = null,
        isPresent = present,
        isPreRegistered = preRegistered,
        isEnabled = enabled,
        isSelf = false,
        firstInstallTime = 0,
        lastUpdateTime = 0,
        removedAt = null,
        reinstalledAt = null,
        signatureChangedAt = null,
    )

    private val all = FilterItem.entries.toSet()

    // ---- 絞り込み ----

    @Test
    fun 初期値はシステムだけオフ() {
        val enabled = StatusFilter.enabledFrom(StatusFilter.DEFAULT_OFF)
        assertEquals(all - FilterItem.KIND_SYSTEM, enabled)
        assertFalse(AppStatusRules.matchesFilter(entry("sys", kind = AppKind.SYSTEM), enabled))
        assertTrue(AppStatusRules.matchesFilter(entry("user"), enabled))
        assertTrue(AppStatusRules.matchesFilter(entry("pre", kind = AppKind.PREINSTALLED), enabled))
    }

    @Test
    fun 同じ行の中はどれかに当たればよい() {
        val enabled = all - FilterItem.STATUS_OK
        assertTrue(AppStatusRules.matchesFilter(entry("a", status = ReviewStatus.UNCONFIRMED), enabled))
        assertTrue(AppStatusRules.matchesFilter(entry("b", status = ReviewStatus.CAUTION), enabled))
        assertFalse(AppStatusRules.matchesFilter(entry("c", status = ReviewStatus.OK), enabled))
    }

    @Test
    fun 行どうしはすべてに当たる必要がある() {
        // 確認：要注意だけ、入手：Play外だけ
        val enabled = all - FilterItem.STATUS_UNCONFIRMED - FilterItem.STATUS_OK -
            FilterItem.SOURCE_PLAY - FilterItem.SOURCE_UNKNOWN
        assertTrue(AppStatusRules.matchesFilter(entry("a", status = ReviewStatus.CAUTION, source = InstallSource.OTHER), enabled))
        assertFalse(AppStatusRules.matchesFilter(entry("b", status = ReviewStatus.CAUTION, source = InstallSource.GOOGLE_PLAY), enabled))
        assertFalse(AppStatusRules.matchesFilter(entry("c", status = ReviewStatus.UNCONFIRMED, source = InstallSource.OTHER), enabled))
    }

    @Test
    fun 一つの行がすべてオフなら何も出ない() {
        val enabled = all - FilterItem.DEVICE_PRESENT - FilterItem.DEVICE_ABSENT
        assertFalse(AppStatusRules.matchesFilter(entry("a"), enabled))
        assertFalse(AppStatusRules.matchesFilter(entry("b", present = false), enabled))
        // 種類の組がすべてオフなら端末にあるアプリは出ない。端末にないアプリ（事前登録だけ）には種類は効かない
        val noKind = all - FilterItem.KIND_USER - FilterItem.KIND_PREINSTALLED - FilterItem.KIND_SYSTEM
        assertFalse(AppStatusRules.matchesFilter(entry("c"), noKind))
        assertTrue(AppStatusRules.matchesFilter(entry("d", kind = null, source = null, present = false, preRegistered = true), noKind))
    }

    @Test
    fun 警告の行は署名と再導入の警告で見る() {
        val onlyNone = all - FilterItem.WARNING_DEBUG - FilterItem.WARNING_SIGNATURE - FilterItem.WARNING_REINSTALL
        val onlyReinstall = all - FilterItem.WARNING_NONE - FilterItem.WARNING_DEBUG - FilterItem.WARNING_SIGNATURE
        val reinstalled = entry("r", warnings = setOf(AppWarning.REINSTALLED, AppWarning.NOT_FROM_PLAY))
        val notFromPlay = entry("n", warnings = setOf(AppWarning.NOT_FROM_PLAY))
        assertFalse(AppStatusRules.matchesFilter(reinstalled, onlyNone))
        assertTrue(AppStatusRules.matchesFilter(reinstalled, onlyReinstall))
        // 「Google Play 以外」は警告の行では「警告なし」扱い（入手：の行で絞る）
        assertTrue(AppStatusRules.matchesFilter(notFromPlay, onlyNone))
        assertFalse(AppStatusRules.matchesFilter(notFromPlay, onlyReinstall))
    }

    @Test
    fun 状態は端末にあるアプリだけに効く() {
        // 状態：無効だけ（有効をオフ）
        val onlyDisabled = all - FilterItem.ENABLED
        assertTrue(AppStatusRules.matchesFilter(entry("d", enabled = false), onlyDisabled))
        assertFalse(AppStatusRules.matchesFilter(entry("e"), onlyDisabled))
        // 端末にないアプリには状態は効かない
        assertTrue(AppStatusRules.matchesFilter(entry("e2", present = false), onlyDisabled))
        // 端末にないだけ
        val onlyAbsent = all - FilterItem.DEVICE_PRESENT
        assertTrue(AppStatusRules.matchesFilter(entry("f", present = false), onlyAbsent))
        assertFalse(AppStatusRules.matchesFilter(entry("g"), onlyAbsent))
        // 「無効」をオフにすると無効のアプリが消える（今までは「端末：あり」に当たって消えなかった）
        assertFalse(AppStatusRules.matchesFilter(entry("h", enabled = false), all - FilterItem.DISABLED))
    }

    // ---- 検索 ----

    @Test
    fun 検索はアプリ名とパッケージ名の部分一致で大文字小文字を区別しない() {
        val qr = entry("com.example.qrreader", name = "QRリーダー")
        assertTrue(AppStatusRules.matchesQuery(qr, "qr"))
        assertTrue(AppStatusRules.matchesQuery(qr, "EXAMPLE"))
        assertTrue(AppStatusRules.matchesQuery(qr, "リーダー"))
        assertTrue(AppStatusRules.matchesQuery(qr, "  "))
        assertFalse(AppStatusRules.matchesQuery(qr, "weather"))
    }

    @Test
    fun 検索と絞り込みは両方に当たるものだけ出す() {
        val entries = listOf(
            entry("com.example.qrreader", name = "QRリーダー", status = ReviewStatus.CAUTION),
            entry("com.example.qrscan", name = "QRスキャン", status = ReviewStatus.OK),
            entry("com.example.weather", name = "天気ナビ", status = ReviewStatus.CAUTION),
        )
        val noOk = all - FilterItem.STATUS_OK
        assertEquals(listOf("com.example.qrreader"), AppStatusRules.visible(entries, noOk, "qr").map { it.packageName })
    }

    // ---- 並び ----

    @Test
    fun 並びは要注意_未確認_問題なしで同じ中は名前の順() {
        val entries = listOf(
            entry("1", name = "b", status = ReviewStatus.OK),
            entry("2", name = "B", status = ReviewStatus.UNCONFIRMED),
            entry("3", name = "a", status = ReviewStatus.UNCONFIRMED),
            entry("4", name = "z", status = ReviewStatus.CAUTION),
            entry("5", name = "c", status = ReviewStatus.CAUTION),
        )
        assertEquals(listOf("5", "4", "3", "2", "1"), AppStatusRules.visible(entries, all, "").map { it.packageName })
    }

    @Test
    fun 組の中は有効_無効_未導入の順でそれぞれの中は名前の順() {
        val entries = listOf(
            entry("gone_b", name = "b", present = false),
            entry("off_c", name = "C", enabled = false),
            entry("on_d", name = "d"),
            entry("pre_a", name = "a", kind = null, source = null, present = false, preRegistered = true),
            entry("off_a", name = "a", enabled = false),
            entry("quick_c", name = "c", present = false).copy(quickRemoved = true),
            entry("on_b", name = "B"),
            entry("gone_off_a0", name = "a0", present = false, enabled = false), // 未導入は有効・無効に関係なく未導入の段
            entry("ok_gone", name = "a", status = ReviewStatus.OK, present = false),
            entry("ok_on", name = "z", status = ReviewStatus.OK),
            entry("caution_gone", name = "a", status = ReviewStatus.CAUTION, present = false),
            entry("caution_off", name = "b", status = ReviewStatus.CAUTION, enabled = false),
            entry("caution_on", name = "c", status = ReviewStatus.CAUTION),
        )
        val visible = AppStatusRules.visible(entries, all, "")
        val sections = AppStatusRules.sections(visible).associate { it.first to it.second.map { e -> e.packageName } }
        assertEquals(listOf("caution_on", "caution_off", "caution_gone"), sections[ReviewStatus.CAUTION])
        assertEquals(
            listOf("on_b", "on_d", "off_a", "off_c", "pre_a", "gone_off_a0", "gone_b", "quick_c"),
            sections[ReviewStatus.UNCONFIRMED],
        )
        assertEquals(listOf("ok_on", "ok_gone"), sections[ReviewStatus.OK])
        // 件数（見出し）は並びで変わらない
        assertEquals(entries.size, visible.size)
        // 検索・絞り込みの後も同じ順（未導入だけ外すと、有効 → 無効のまま）
        assertEquals(
            listOf("on_b", "on_d", "off_a", "off_c"),
            AppStatusRules.sections(AppStatusRules.visible(entries, all - FilterItem.DEVICE_ABSENT, ""))
                .first { it.first == ReviewStatus.UNCONFIRMED }.second.map { it.packageName },
        )
        assertEquals(listOf("caution_gone"), AppStatusRules.visible(entries, all, "caution_g").map { it.packageName })
    }

    // ---- まとめて「問題なし」 ----

    @Test
    fun まとめて問題なしは警告のあるアプリを除く() {
        val plan = AppStatusRules.bulkOkPlan(
            listOf(
                entry("a"),
                entry("b", status = ReviewStatus.CAUTION),
                entry("c", warnings = setOf(AppWarning.REINSTALLED)),
                entry("d", warnings = setOf(AppWarning.NOT_FROM_PLAY)),
                entry("e", status = ReviewStatus.OK), // すでに問題なし
            ),
        )
        assertEquals(listOf("a", "b"), plan.targets)
        assertEquals(2, plan.skippedWithWarnings)
    }

    @Test
    fun すべて警告ありなら対象はない() {
        val plan = AppStatusRules.bulkOkPlan(listOf(entry("a", warnings = setOf(AppWarning.DEBUG_SIGNATURE))))
        assertTrue(plan.targets.isEmpty())
        assertEquals(1, plan.skippedWithWarnings)
    }

    // ---- 一覧の行 ----

    @Test
    fun 削除したアプリは確認状態に関係なく全部出し_事前登録だけは設定のあるものだけ出す() {
        fun tracked(pkg: String, present: Boolean) = TrackedApp(
            packageName = pkg, name = pkg, versionName = "1", versionCode = 1, kind = AppKind.USER_INSTALLED,
            source = InstallSource.GOOGLE_PLAY, installerPackage = null, initiatingPackage = null, isEnabled = true,
            staticWarnings = emptySet(), signerSha256 = emptyList(), firstInstallTime = 1, lastUpdateTime = 1,
            isPresent = present, firstSeenAt = 1, addedAt = null, removedAt = if (present) null else 5,
            reinstalledAt = null, signatureChangedAt = null, updatedAt = 1,
        )
        fun policy(pkg: String, status: ReviewStatus = ReviewStatus.UNCONFIRMED, memo: String? = null, pre: Boolean = false) =
            PolicyState(pkg, status, memo, pre, provisionalName = if (pre) "仮の名前" else null, statusReason = null, updatedAt = 1)

        val entries = AppStatusRules.buildEntries(
            tracked = listOf(
                tracked("present", present = true),
                tracked("gone_plain", present = false),
                tracked("gone_caution", present = false),
                tracked("gone_memo", present = false),
                tracked("gone_unconfirmed_policy", present = false),
            ),
            policies = listOf(
                policy("gone_caution", ReviewStatus.CAUTION),
                policy("gone_memo", memo = "メモ"),
                policy("gone_unconfirmed_policy"),
                policy("pre_only", ReviewStatus.CAUTION, pre = true),
                // 一度も入っていないアプリで、設定が何も残っていないもの（事前登録を解除した後など）は出さない
                policy("never_installed_plain"),
            ).associateBy { it.packageName },
            selfPackageName = "self",
        )
        // 未確認のまま削除したアプリ（gone_plain・gone_unconfirmed_policy）も「削除した」に出す
        assertEquals(
            setOf("present", "gone_plain", "gone_caution", "gone_memo", "gone_unconfirmed_policy", "pre_only"),
            entries.map { it.packageName }.toSet(),
        )
        // 絞り込みの画面の「削除した」の件数と、初期値の絞り込みで一覧に出る削除したアプリの数が同じ
        val counts = StatusFilter.counts(entries)
        val shownRemoved = AppStatusRules.visible(entries, StatusFilter.DEFAULT_ENABLED, "")
            .count { !it.isPresent && !StatusFilter.isPreRegisteredOnly(it) }
        assertEquals(4, counts.getValue(FilterItem.ABSENT_REMOVED))
        assertEquals(counts.getValue(FilterItem.ABSENT_REMOVED), shownRemoved)
        assertEquals(counts.getValue(FilterItem.ABSENT_REMOVED) + counts.getValue(FilterItem.ABSENT_PRE_REGISTERED), counts.getValue(FilterItem.DEVICE_ABSENT))
        val preOnly = entries.first { it.packageName == "pre_only" }
        assertEquals("仮の名前", preOnly.name)
        assertFalse(preOnly.isPresent)
        assertTrue(preOnly.isPreRegistered)
    }

    @Test
    fun sections_areCautionThenUnconfirmedThenOk_andKeepTheOrderInside() {
        val entries = listOf(
            entry("b_ok", name = "B", status = ReviewStatus.OK),
            entry("a_un", name = "A", status = ReviewStatus.UNCONFIRMED),
            entry("c_caution", name = "C", status = ReviewStatus.CAUTION),
            entry("a_ok", name = "A", status = ReviewStatus.OK),
            entry("a_caution", name = "A", status = ReviewStatus.CAUTION, present = false),
        )
        val visible = AppStatusRules.visible(entries, all, "")
        val sections = AppStatusRules.sections(visible)
        assertEquals(listOf(ReviewStatus.CAUTION, ReviewStatus.UNCONFIRMED, ReviewStatus.OK), sections.map { it.first })
        // 未導入（a_caution）は、名前が前でも導入済の後
        assertEquals(listOf("c_caution", "a_caution"), sections[0].second.map { it.packageName })
        assertEquals(listOf("a_ok", "b_ok"), sections[2].second.map { it.packageName })
        // 3つの合計は「表示 n件」と同じ
        assertEquals(visible.size, sections.sumOf { it.second.size })
        // 並べた順は、組を順につないだものと同じ
        assertEquals(visible, sections.flatMap { it.second })
        // 0件の組は入れない（絞り込みで問題なしを外した時）
        val noOk = AppStatusRules.sections(AppStatusRules.visible(entries, all - FilterItem.STATUS_OK, ""))
        assertEquals(listOf(ReviewStatus.CAUTION, ReviewStatus.UNCONFIRMED), noOk.map { it.first })
        assertTrue(AppStatusRules.sections(emptyList()).isEmpty())
    }
}
