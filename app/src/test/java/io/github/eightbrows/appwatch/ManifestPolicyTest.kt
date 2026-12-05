package io.github.eightbrows.appwatch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 仕様書の「方針」と『ファイルとデータの決まり』のうち、マニフェストとバックアップの設定で決まるもの。
 * 単体テストはモジュール（app）のフォルダで動くので、ソースのファイルをそのまま読む。
 */
class ManifestPolicyTest {

    private fun read(path: String): String {
        val file = File(path)
        assertTrue("${file.absolutePath} が見つからない", file.isFile)
        return file.readText()
    }

    @Test
    fun インターネットと通知の権限を書いていない() {
        val manifest = read("src/main/AndroidManifest.xml")
        assertFalse(manifest.contains("android.permission.INTERNET"))
        assertFalse(manifest.contains("android.permission.POST_NOTIFICATIONS"))
        // 使う権限は3つ（一覧の取得・削除の依頼・電池の最適化から外す依頼）
        val permissions = Regex("""<uses-permission\s+android:name="([^"]+)"""")
            .findAll(manifest).map { it.groupValues[1] }.toSet()
        assertEquals(
            setOf(
                "android.permission.QUERY_ALL_PACKAGES",
                "android.permission.REQUEST_DELETE_PACKAGES",
                "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",
            ),
            permissions,
        )
    }

    @Test
    fun 自動バックアップはデータベースと設定値を対象にする() {
        val manifest = read("src/main/AndroidManifest.xml")
        assertTrue(manifest.contains("android:allowBackup=\"true\""))
        // Android 11 以下（backup_rules）と 12 以上（data_extraction_rules）の両方
        listOf("src/main/res/xml/backup_rules.xml", "src/main/res/xml/data_extraction_rules.xml").forEach { path ->
            val rules = read(path)
            assertTrue(path, rules.contains("""<include domain="database" path="." />"""))
            assertTrue(path, rules.contains("""<include domain="file" path="datastore/" />"""))
        }
    }
}
