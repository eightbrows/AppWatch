package io.github.eightbrows.appwatch.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 一覧に1行で出す管理者メモの1行目（仕様書 6章）。 */
class AdminMemoTest {

    @Test
    fun 一行のメモはそのまま() {
        assertEquals("学校で使うので残す", AdminMemo.firstLine("学校で使うので残す"))
    }

    @Test
    fun 改行のあるメモは1行目だけ() {
        assertEquals("学校で使う", AdminMemo.firstLine("学校で使う\n先生から指定\n11/28 確認"))
        assertEquals("Windows の改行", AdminMemo.firstLine("Windows の改行\r\n2行目"))
    }

    @Test
    fun 前後の空白と先頭の空の行は除く() {
        assertEquals("本文", AdminMemo.firstLine("  本文  "))
        assertEquals("本文", AdminMemo.firstLine("\n\n  本文\n次の行"))
        assertEquals("1行目", AdminMemo.firstLine("1行目   \n"))
    }

    @Test
    fun 空や空白だけのメモは出さない() {
        assertNull(AdminMemo.firstLine(null))
        assertNull(AdminMemo.firstLine(""))
        assertNull(AdminMemo.firstLine("   "))
        assertNull(AdminMemo.firstLine("\n \n\t"))
    }

    @Test
    fun 要注意のカードの全文は改行のまま_前後の空白は除く() {
        assertEquals("学校で使う\n先生から指定", AdminMemo.full("  学校で使う\n先生から指定\n "))
        assertNull(AdminMemo.full(" \n "))
        assertNull(AdminMemo.full(null))
    }

    @Test
    fun 長いメモは切らずに返す_切るのは画面() {
        val long = "あ".repeat(200)
        assertEquals(long, AdminMemo.firstLine(long))
    }
}
