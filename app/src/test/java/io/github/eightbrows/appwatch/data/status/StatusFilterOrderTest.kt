package io.github.eightbrows.appwatch.data.status

import org.junit.Assert.assertEquals
import org.junit.Test

class StatusFilterOrderTest {

    private fun itemsOf(group: FilterGroup) = FilterItem.entries.filter { it.group == group }

    @Test
    fun statusOrder_isSafeSideFirst() {
        // 問題なし・要注意（対応済み・対応待ち）・未確認（確認状態を選ぶボタンと同じ並び）
        assertEquals(listOf(FilterItem.STATUS_OK, FilterItem.STATUS_CAUTION, FilterItem.STATUS_UNCONFIRMED), itemsOf(FilterGroup.STATUS))
        assertEquals(listOf(FilterItem.CAUTION_HANDLED, FilterItem.CAUTION_PENDING), itemsOf(FilterGroup.CAUTION))
    }

    @Test
    fun savedNames_fromBeforeTheOrderChange_areReadAsIs() {
        // 並びを変える前の版で保存した、オフの項目の名前
        val saved = setOf("STATUS_UNCONFIRMED", "CAUTION_PENDING", "KIND_SYSTEM")
        assertEquals(
            setOf(FilterItem.STATUS_UNCONFIRMED, FilterItem.CAUTION_PENDING, FilterItem.KIND_SYSTEM),
            StatusFilter.offFromSaved(saved),
        )
        val enabled = StatusFilter.enabledFrom(StatusFilter.offFromSaved(saved))
        assertEquals(saved, StatusFilter.savedNames(enabled))
    }
}
