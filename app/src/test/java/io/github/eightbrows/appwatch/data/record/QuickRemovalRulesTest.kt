package io.github.eightbrows.appwatch.data.record

import io.github.eightbrows.appwatch.data.db.EventTypeSql
import io.github.eightbrows.appwatch.data.history.HistoryKind
import io.github.eightbrows.appwatch.data.history.HistoryRules
import io.github.eightbrows.appwatch.model.AppKind
import io.github.eightbrows.appwatch.model.InstallSource
import io.github.eightbrows.appwatch.model.InstalledApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 入れてすぐ消したアプリ（A・B）の決まり。 */
class QuickRemovalRulesTest {

    private val self = "io.github.eightbrows.appwatch"
    private val trichrome = StaticLibrary("com.google.android.trichromelibrary", 567263637)

    private fun tracked(pkg: String, present: Boolean, quick: Boolean = false, removedAt: Long? = null) = TrackedApp(
        packageName = pkg, name = "名前 $pkg", versionName = "1.0", versionCode = 1, kind = AppKind.USER_INSTALLED,
        source = InstallSource.GOOGLE_PLAY, installerPackage = null, initiatingPackage = null, isEnabled = true,
        staticWarnings = emptySet(), signerSha256 = listOf("aa"), firstInstallTime = 100, lastUpdateTime = 100,
        isPresent = present, firstSeenAt = 10, addedAt = null, removedAt = removedAt, reinstalledAt = null,
        signatureChangedAt = null, updatedAt = 10, quickRemoved = quick,
    )

    private fun changed(
        vararg names: String,
        onDevice: Set<String> = emptySet(),
        sinceBoot: Boolean = false,
        bootAt: Long = 0,
    ) = ChangedPackages(names.toSet(), onDevice, listOf(trichrome), sinceBoot, bootAt)

    // ---- 共有ライブラリ ----

    @Test
    fun 静的な共有ライブラリは今の版も入れ替わった古い版も除く() {
        val libs = listOf(trichrome)
        assertTrue(QuickRemovalRules.isLibraryPackage("com.google.android.trichromelibrary_567263637", libs))
        assertTrue(QuickRemovalRules.isLibraryPackage("com.google.android.trichromelibrary_550000000", libs))
        assertFalse(QuickRemovalRules.isLibraryPackage("com.google.android.trichromelibrary_beta", libs))
        assertFalse(QuickRemovalRules.isLibraryPackage("com.google.android.trichromelibrary_", libs))
        assertFalse(QuickRemovalRules.isLibraryPackage("com.example.app_123", libs))
        assertFalse(QuickRemovalRules.isLibraryPackage("com.google.android.trichromelibrary_1", emptyList()))
    }

    // ---- A ----

    @Test
    fun A_今はなく前回の記録にもないものだけを拾う() {
        val previous = mapOf(
            "was.present" to tracked("was.present", present = true),
            "removed.before" to tracked("removed.before", present = false, removedAt = 50),
        )
        val result = QuickRemovalRules.candidatesFromChanged(
            changed = changed(
                "quick.app", // 入れて消した → 拾う
                "still.here", // 今もある（一覧にある）
                "hidden.apex", // 今もある（一覧には出ないが、確かめると端末にある）
                "was.present", // 前回は端末にあった → 今回の見比べで「削除」
                "removed.before", // 以前に削除したアプリが、また入って消えた → 拾う
                self, // 本アプリ
                "com.google.android.trichromelibrary_567263637", // 共有ライブラリ
                onDevice = setOf("hidden.apex"),
            ),
            scannedNow = setOf("still.here"),
            previous = previous,
            selfPackageName = self,
            windowFrom = 100,
        )
        assertEquals(listOf("quick.app", "removed.before"), result)
    }

    @Test
    fun A_同じ幅の中でBが拾っていれば重ねない() {
        val previous = mapOf(
            "by.b" to tracked("by.b", present = false, quick = true, removedAt = 150), // 幅の中で B が記録済み
            "old.quick" to tracked("old.quick", present = false, quick = true, removedAt = 50), // 前の幅の記録
        )
        val result = QuickRemovalRules.candidatesFromChanged(changed("by.b", "old.quick"), emptySet(), previous, self, windowFrom = 100)
        assertEquals(listOf("old.quick"), result)
    }

    @Test
    fun A_幅は前回のチェックから_再起動の後は起動した時刻から() {
        assertEquals(1_000L, QuickRemovalRules.windowFrom(1_000, changed(sinceBoot = false, bootAt = 5_000)))
        assertEquals(5_000L, QuickRemovalRules.windowFrom(1_000, changed(sinceBoot = true, bootAt = 5_000)))
        // 起動した時刻が前回のチェックより前（読み違い）なら、前回のチェック
        assertEquals(1_000L, QuickRemovalRules.windowFrom(1_000, changed(sinceBoot = true, bootAt = 500)))
    }

    // ---- B ----

    @Test
    fun B_前回の記録で端末になかったものだけ記録する() {
        val libs = listOf(trichrome)
        assertTrue(QuickRemovalRules.shouldRecordRemoval("new.app", null, self, libs))
        assertTrue(QuickRemovalRules.shouldRecordRemoval("old.app", tracked("old.app", present = false), self, libs))
        // 前回の記録で端末にあった → 次のチェックで「削除」として残る
        assertFalse(QuickRemovalRules.shouldRecordRemoval("old.app", tracked("old.app", present = true), self, libs))
        assertFalse(QuickRemovalRules.shouldRecordRemoval(self, null, self, libs))
        assertFalse(QuickRemovalRules.shouldRecordRemoval("com.google.android.trichromelibrary_1", null, self, libs))
        assertFalse(QuickRemovalRules.shouldRecordRemoval("", null, self, libs))
    }

    // ---- 記録の形 ----

    @Test
    fun 初めてのアプリは名前の代わりにパッケージ名で_分からない形にする() {
        val row = QuickRemovalRules.quickRemovedRow("quick.app", null, removedAt = 2_000, removedFrom = 1_000, now = 2_000)
        assertEquals("quick.app", row.name)
        assertFalse(row.isPresent)
        assertTrue(row.quickRemoved)
        assertEquals(2_000L, row.removedAt)
        assertEquals(1_000L, row.removedFrom)
        assertTrue(QuickRemovalRules.isUnknownApp(row))
        val change = QuickRemovalRules.quickRemovedChange(row, removedAt = 2_000, removedFrom = 1_000)
        assertEquals(ChangeType.QUICK_REMOVED, change.type)
        assertEquals(1_000L, change.occurredFrom)
        assertEquals(2_000L, change.occurredAt)
    }

    @Test
    fun 以前に削除したアプリは分かっている名前などを残す() {
        val before = tracked("old.app", present = false, removedAt = 50)
        val row = QuickRemovalRules.quickRemovedRow("old.app", before, removedAt = 2_000, removedFrom = null, now = 2_000)
        assertEquals("名前 old.app", row.name)
        assertEquals("1.0", row.versionName)
        assertTrue(row.quickRemoved)
        assertNull(row.removedFrom)
        assertFalse(QuickRemovalRules.isUnknownApp(row))
    }

    @Test
    fun また入ったら今の再導入と同じに_同じ行につながる() {
        val quick = QuickRemovalRules.quickRemovedRow("quick.app", null, removedAt = 2_000, removedFrom = 1_000, now = 2_000)
        val installed = InstalledApp(
            packageName = "quick.app", name = "クイック", versionName = "2.0", versionCode = 2, kind = AppKind.USER_INSTALLED,
            source = InstallSource.OTHER, installerPackage = null, initiatingPackage = null,
            warnings = emptySet(), signerSha256 = listOf("bb"), firstInstallTime = 3_000, lastUpdateTime = 3_000,
            isEnabled = true, isSelf = false,
        )
        val diff = ChangeDetector.diff(listOf(quick), listOf(installed), emptyMap(), now = 4_000)
        val after = diff.changedApps.single()
        assertTrue(after.isPresent)
        assertEquals("クイック", after.name)
        assertFalse(after.quickRemoved)
        assertNull(after.removedFrom)
        assertEquals(4_000L, after.reinstalledAt)
        // 署名が分からなかった行からは「署名が変わった」にしない
        assertEquals(listOf(ChangeType.ADDED), diff.changes.map { it.type })
        assertTrue(diff.changes.single().isReinstall)
    }

    // ---- 変化の種類 ----

    @Test
    fun 知らない種類の名前はその他として読む() {
        assertEquals(ChangeType.QUICK_REMOVED, ChangeType.fromName("QUICK_REMOVED"))
        assertEquals(ChangeType.UNKNOWN, ChangeType.fromName("FUTURE_TYPE"))
    }

    @Test
    fun 履歴と比較では削除の1つとして数え_知らない種類は出さない() {
        assertEquals(HistoryKind.REMOVED, HistoryRules.kindOf(ChangeType.QUICK_REMOVED))
        assertNull(HistoryRules.kindOf(ChangeType.UNKNOWN))
        assertFalse(HistoryRules.isDeviceChange(ChangeType.UNKNOWN))
    }

    @Test
    fun 履歴と比較で読む種類の一覧は_データベースの問い合わせと同じ() {
        val inSql = Regex("'([A-Z_]+)'").findAll(EventTypeSql.DEVICE_CHANGES).map { it.groupValues[1] }.toSet()
        assertEquals(HistoryRules.deviceChangeTypes.map { it.name }.toSet(), inSql)
    }

    @Test
    fun 開発版だけ本アプリのテスト用パッケージを除く() {
        val testPackage = "$self.test"
        assertEquals(setOf(testPackage), QuickRemovalRules.ignoredPackages(self, isDebug = true))
        assertTrue(QuickRemovalRules.ignoredPackages(self, isDebug = false).isEmpty())
        val ignored = QuickRemovalRules.ignoredPackages(self, isDebug = true)
        // A：開発版では拾わない。正式版（除くものなし）では拾う
        assertEquals(listOf("quick.app"), QuickRemovalRules.candidatesFromChanged(changed(testPackage, "quick.app"), emptySet(), emptyMap(), self, 0, ignored))
        assertEquals(listOf(testPackage, "quick.app"), QuickRemovalRules.candidatesFromChanged(changed(testPackage, "quick.app"), emptySet(), emptyMap(), self, 0))
        // B：同じ
        assertFalse(QuickRemovalRules.shouldRecordRemoval(testPackage, null, self, emptyList(), ignored))
        assertTrue(QuickRemovalRules.shouldRecordRemoval(testPackage, null, self, emptyList()))
    }
}
