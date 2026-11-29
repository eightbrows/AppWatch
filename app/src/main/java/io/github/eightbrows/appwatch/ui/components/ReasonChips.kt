package io.github.eightbrows.appwatch.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.eightbrows.appwatch.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.eightbrows.appwatch.model.ReviewReason
import io.github.eightbrows.appwatch.ui.theme.AppWatchTheme

/**
 * 確認が必要になった理由の札を並べる（幅が足りなければ次の行へ）。
 * 色だけに頼らず、札の文字で理由が分かるようにしている。[reasons] が空なら何も出さない。
 * [onClick] があれば、札のどこを押しても注意の説明を開く。
 */
@Composable
fun ReasonChips(reasons: List<ReviewReason>, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    if (reasons.isEmpty()) return
    val clickLabel = stringResource(R.string.reason_open_explanation)
    FlowRow(
        modifier = modifier.then(
            if (onClick != null) {
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = clickLabel, role = Role.Button, onClick = onClick)
            } else {
                Modifier
            },
        ),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        reasons.forEach { ReasonChip(it) }
    }
}

/** 理由の札1つ。警告はオレンジ系、要注意は赤系の背景に、読める濃さの文字。要注意は先頭に「!」の印。 */
@Composable
fun ReasonChip(reason: ReviewReason, modifier: Modifier = Modifier) {
    val colors = AppWatchTheme.colors
    val (container, content) = if (reason.isCaution) {
        colors.dangerChip to colors.onDangerChip
    } else {
        colors.warningChip to colors.onWarningChip
    }
    LabelChip(
        text = stringResource(reason.labelRes()),
        container = container,
        content = content,
        modifier = modifier,
        icon = if (reason.isCaution) R.drawable.ic_mark_exclamation else null,
    )
}

/** 要注意（対応済み）の「対応済み」の札（薄い緑の地・濃い緑の字、先頭にチェックの印）。確認状態の画面の行とトップの「すべて」で使う。 */
@Composable
fun HandledChip(modifier: Modifier = Modifier) {
    LabelChip(
        text = stringResource(R.string.caution_handled_short),
        container = AppWatchTheme.colors.okChip,
        content = AppWatchTheme.colors.onOkChip,
        modifier = modifier,
        icon = R.drawable.ic_mark_check,
    )
}

/**
 * アプリの状態の「無効化」の札（安全側の形：濃い灰色の地・白い字、先頭に緑の「✓」）。
 * トップ・確認状態の画面・アプリの詳細で同じ。履歴と比較の「削除」「無効化」の札も同じ色。
 */
@Composable
fun DisabledChip(modifier: Modifier = Modifier) {
    val colors = AppWatchTheme.colors
    LabelChip(
        text = stringResource(R.string.app_disabled_label),
        container = colors.safeChip,
        content = colors.onSafeChip,
        modifier = modifier,
        icon = R.drawable.ic_mark_check,
        iconTint = colors.safeMark,
    )
}

/**
 * 札（理由の札と同じ形）。確認状態の画面の「すぐ消された」（オレンジ）・「事前登録」（青）にも使う。
 * [icon] があれば、字の前に印の絵（ic_mark_*。色は [iconTint]、ふつうは字と同じ色）を置く。印は字と上下の中心をそろえ、読み上げには出さない。
 */
@Composable
fun LabelChip(
    text: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    iconTint: Color = content,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(container)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, tint = iconTint, modifier = Modifier.size(CHIP_ICON_SIZE))
            Spacer(Modifier.width(CHIP_ICON_GAP))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = content,
        )
    }
}

/** 札の印の大きさと、印と字の間（印の絵は枠の中に余白があるので、見た目の間は 3〜4dp になる）。 */
private val CHIP_ICON_SIZE = 16.dp
private val CHIP_ICON_GAP = 2.dp
