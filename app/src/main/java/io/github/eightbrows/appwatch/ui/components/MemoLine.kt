package io.github.eightbrows.appwatch.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.eightbrows.appwatch.R
import io.github.eightbrows.appwatch.model.AdminMemo
import io.github.eightbrows.appwatch.ui.theme.AppWatchTheme

/**
 * 一覧の行・カードの一番下（札より下）に出す、管理者メモの1行目（仕様書 6章）。
 * 先頭に「✎」、薄い黄色の地、12.5sp。入りきらない分は「…」で切る。無効の行の中（[onDisabledRow]）は地の色を合わせる。
 * [full] が true（トップの要注意のカード）なら、1行目だけでなく全文を改行のまま出し、4行を超える分を「…」で切る。
 * メモがない・空白だけなら何も出さない（行の高さは増えない）。読み上げは「管理者メモ：（出している文）」。
 */
@Composable
fun MemoLine(memo: String?, modifier: Modifier = Modifier, onDisabledRow: Boolean = false, full: Boolean = false) {
    val line = (if (full) AdminMemo.full(memo) else AdminMemo.firstLine(memo)) ?: return
    val colors = AppWatchTheme.colors
    val spoken = stringResource(R.string.row_memo_spoken, line)
    Text(
        text = stringResource(R.string.mark_memo) + " " + line,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (onDisabledRow) colors.memoOnDisabled else colors.memo)
            .padding(horizontal = 7.dp, vertical = 3.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        color = colors.onMemo,
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
        maxLines = if (full) AdminMemo.FULL_MAX_LINES else 1,
        overflow = TextOverflow.Ellipsis,
    )
}
