package io.github.eightbrows.appwatch.data

import io.github.eightbrows.appwatch.data.db.Converters
import io.github.eightbrows.appwatch.data.record.ChangeType
import io.github.eightbrows.appwatch.data.record.StatusChangeReason
import io.github.eightbrows.appwatch.data.transfer.AppWatchFile
import io.github.eightbrows.appwatch.model.AppWarning
import io.github.eightbrows.appwatch.model.ReviewStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/**
 * 仕様書『ファイルとデータの決まり』のうち、名前と版。データベースと書き出しファイルに名前で書くので、
 * 名前を変えると、前の版のデータ・ほかの端末のファイルが読めなくなる。
 */
class ExternalContractTest {

    @Test
    fun 確認状態は4つの名前で保存する() {
        assertEquals(
            listOf("UNCONFIRMED", "OK", "CAUTION", "CAUTION_HANDLED"),
            ReviewStatus.entries.map { it.name },
        )
    }

    @Test
    fun 警告と変化の種類の名前は変えない() {
        assertEquals(
            listOf("NOT_FROM_PLAY", "UNKNOWN_SOURCE", "DEBUG_SIGNATURE", "SIGNATURE_CHANGED", "REINSTALLED"),
            AppWarning.entries.map { it.name },
        )
        // 端末の変化の種類（記録・書き出しに名前で書く）。足すのはよいが、今ある名前は変えない
        val names = ChangeType.entries.map { it.name }
        listOf("ADDED", "REMOVED", "UPDATED", "ENABLED", "DISABLED", "SIGNATURE_CHANGED", "RESET", "QUICK_REMOVED")
            .forEach { assertTrue("$it がない", it in names) }
    }

    @Test
    fun 書き出しの形式の名前と版() {
        assertEquals("appwatch", AppWatchFile.FORMAT_NAME)
        assertEquals(2, AppWatchFile.CURRENT_VERSION)
        assertEquals("appwatch", AppWatchFile.EXTENSION)
        assertEquals("appwatch_20261205_0930.appwatch", AppWatchFile.fileName(LocalDateTime.of(2026, 12, 5, 9, 30)))
    }

    @Test
    fun 記録の知らない種類と理由と警告を読んでも落ちない() {
        val converters = Converters()
        // 新しい版のアプリが書いた、このアプリが知らない名前
        assertEquals(ChangeType.UNKNOWN, converters.stringToChangeType("SOMETHING_NEW"))
        assertNull(converters.stringToReason("SOMETHING_NEW"))
        assertEquals(setOf(AppWarning.DEBUG_SIGNATURE), converters.stringToWarnings("DEBUG_SIGNATURE,SOMETHING_NEW"))
        // 知っている名前は往復する
        ChangeType.entries.filter { it != ChangeType.UNKNOWN }.forEach {
            assertEquals(it, converters.stringToChangeType(converters.changeTypeToString(it)))
        }
        StatusChangeReason.entries.forEach { assertEquals(it, converters.stringToReason(converters.reasonToString(it))) }
        val warnings = AppWarning.entries.toSet()
        assertEquals(warnings, converters.stringToWarnings(converters.warningsToString(warnings)))
        assertEquals(emptySet<AppWarning>(), converters.stringToWarnings(""))
    }
}
