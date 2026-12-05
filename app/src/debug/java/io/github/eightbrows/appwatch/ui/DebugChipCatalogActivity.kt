package io.github.eightbrows.appwatch.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.eightbrows.appwatch.R
import io.github.eightbrows.appwatch.data.record.ChangeType
import io.github.eightbrows.appwatch.model.ReviewReason
import io.github.eightbrows.appwatch.model.ReviewStatus
import io.github.eightbrows.appwatch.ui.components.AdminBadge
import io.github.eightbrows.appwatch.ui.components.DisabledChip
import io.github.eightbrows.appwatch.ui.components.HandledChip
import io.github.eightbrows.appwatch.ui.components.LabelChip
import io.github.eightbrows.appwatch.ui.components.MemoLine
import io.github.eightbrows.appwatch.ui.components.ReasonChip
import io.github.eightbrows.appwatch.ui.components.StatusMark
import io.github.eightbrows.appwatch.ui.history.ReinstallBadge
import io.github.eightbrows.appwatch.ui.history.TypeBadge
import io.github.eightbrows.appwatch.ui.history.TypeLabel
import io.github.eightbrows.appwatch.ui.settings.CautionCountBadge
import io.github.eightbrows.appwatch.ui.status.STATUS_BUTTON_ORDER
import io.github.eightbrows.appwatch.ui.status.SmallLabel
import io.github.eightbrows.appwatch.ui.theme.AppWatchTheme
import io.github.eightbrows.appwatch.ui.top.NameLabel

/**
 * 【開発版だけ】アプリの中の札・小さな印を、本物の部品で1枚に並べる確かめ用の画面。正式版には入らない。
 *
 * 使い方（adb から。DUMP の権限が要るので、端末上の他のアプリからは開けない）：
 *   adb shell am start -n io.github.eightbrows.appwatch/.ui.DebugChipCatalogActivity
 * テーマは端末のダークモード、言語はアプリの言語に従う。
 */
class DebugChipCatalogActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            AppWatchTheme(darkTheme = isSystemInDarkTheme()) { ChipCatalog() }
        }
    }
}

/** 履歴と比較の、端末の変化の種類（札・印を出すもの）。 */
private val DEVICE_CHANGES = listOf(
    ChangeType.ADDED, ChangeType.REMOVED, ChangeType.UPDATED, ChangeType.ENABLED, ChangeType.DISABLED,
    ChangeType.SIGNATURE_CHANGED, ChangeType.QUICK_REMOVED, ChangeType.RESET,
)

@Composable
private fun ChipCatalog() {
    val colors = AppWatchTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(stringResource(R.string.debug_chips_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Group(R.string.debug_chips_reasons) {
            ReviewReason.entries.forEach { ReasonChip(it) }
        }
        Group(R.string.debug_chips_status) {
            HandledChip()
        }
        Group(R.string.debug_chips_app_state) {
            LabelChip(stringResource(R.string.status_badge_quick_removed), colors.warningChip, colors.onWarningChip)
            LabelChip(
                stringResource(R.string.status_badge_pre_registered),
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        // 無効の行：名前の横は「本アプリ」だけ。札の行のいちばん先頭に「無効化」、次に「対応済み」と理由の札（どれも薄くしない）
        Group(R.string.debug_chips_on_disabled, background = colors.disabledRow) {
            Text(stringResource(R.string.debug_chips_sample_name), style = MaterialTheme.typography.titleMedium)
            NameLabel(stringResource(R.string.app_self_label))
        }
        Group(R.string.debug_chips_on_disabled_chips, background = colors.disabledRow) {
            DisabledChip()
            HandledChip()
            ReasonChip(ReviewReason.CAUTION)
            ReasonChip(ReviewReason.DEBUG_SIGNATURE)
        }
        Group(R.string.debug_chips_name) {
            SmallLabel(stringResource(R.string.app_self_label))
            NameLabel(stringResource(R.string.app_self_label))
        }
        Group(R.string.debug_chips_screen) {
            AdminBadge()
            CautionCountBadge(1)
        }
        Group(R.string.debug_chips_memo) {
            MemoLine("Ask me before deleting")
            MemoLine("Not used, so it was disabled", onDisabledRow = true)
        }
        Group(R.string.debug_chips_history) {
            DEVICE_CHANGES.forEach { TypeLabel(it) }
            ReinstallBadge()
            DEVICE_CHANGES.forEach { TypeBadge(it) }
        }
        Group(R.string.debug_chips_marks) {
            STATUS_BUTTON_ORDER.forEach { StatusMark(it, size = 24.dp) }
        }
        Group(R.string.debug_chips_marks_on_fill) {
            STATUS_BUTTON_ORDER.forEach { status ->
                val fill = when (status) {
                    ReviewStatus.OK -> colors.ok
                    ReviewStatus.CAUTION_HANDLED -> colors.handledButton
                    ReviewStatus.CAUTION -> colors.danger
                    ReviewStatus.UNCONFIRMED -> colors.unconfirmedFill
                }
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(fill),
                    contentAlignment = Alignment.Center,
                ) { StatusMark(status, size = 24.dp, onFill = true) }
            }
        }
    }
}

/** 見出しと、札を折り返して並べる枠。 */
@Composable
private fun Group(title: Int, background: Color = MaterialTheme.colorScheme.surface, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(background)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) { content() }
    }
}
