package io.github.eightbrows.appwatch.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.eightbrows.appwatch.R
import io.github.eightbrows.appwatch.model.ReviewStatus
import io.github.eightbrows.appwatch.ui.theme.AppWatchTheme
import kotlin.math.absoluteValue

/** 管理者用の画面の右上に出す印。黄色の背景に濃い文字（ライト・ダークとも同じ）。 */
@Composable
fun AdminBadge(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.admin_badge),
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(AppWatchTheme.colors.adminBadge)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        color = AppWatchTheme.colors.onAdminBadge,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
    )
}

/** 管理者用の画面の上部（戻る・題名・「管理者用」の印）。すべての管理者用の画面でこれを使う。 */
@Composable
fun AdminTopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    ScreenTopBar(title = title, onBack = onBack, modifier = modifier, showAdminBadge = true)
}

/**
 * 画面の上部（戻る・題名）。[showAdminBadge] が true なら右上に「管理者用」の印を出す。
 * [actions] は右端に置くもの（本人用のアプリの詳細の、長押しで管理者用の詳細を開く歯車）。
 */
@Composable
fun ScreenTopBar(
    title: String,
    onBack: () -> Unit,
    showAdminBadge: Boolean,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_left),
                contentDescription = stringResource(R.string.common_back),
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
        Text(
            text = title,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (showAdminBadge) AdminBadge()
        actions()
    }
}

/** 横並びの切り替えボタン（トップの切り替え、テーマ、言語）。 */
@Composable
fun <T> SegmentedToggle(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    itemHeight: Dp = 44.dp,
    /** 文字の形。選択肢が3つ以上で幅が狭いときは小さめにする（「システムに従う」が切れないように） */
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
) {
    val colors = AppWatchTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.segmentTrack)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Surface(
                selected = isSelected,
                onClick = { onSelect(value) },
                modifier = Modifier
                    .weight(1f)
                    .height(itemHeight)
                    .semantics { role = Role.Tab },
                shape = RoundedCornerShape(9.dp),
                color = if (isSelected) colors.segmentSelected else Color.Transparent,
                shadowElevation = if (isSelected) 1.dp else 0.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        modifier = Modifier.padding(horizontal = 2.dp),
                        style = textStyle,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private val IconPalette = listOf(
    Color(0xFF6E5A9E), Color(0xFF5B6770), Color(0xFF2F7BC0),
    Color(0xFF2E8B6E), Color(0xFFB0653A), Color(0xFF8E4D6E),
)

/**
 * アプリのアイコン。端末から読んだ本物のアイコンを出す。
 * 読み込み中や、端末にないアプリ（プレビュー用のダミーデータ）は、名前の1文字目を色付きの四角に出す。
 */
@Composable
fun AppIcon(
    name: String,
    packageName: String,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    versionKey: String = "",
    /** false なら端末のアイコンを読まず、頭文字の印にする（取り込んだデータ：別の端末のアプリなので） */
    loadIcon: Boolean = true,
    /** true なら灰色で薄く出す（無効にしたアプリ） */
    dimmed: Boolean = false,
) {
    val dimModifier = if (dimmed) modifier.alpha(DIMMED_ALPHA) else modifier
    if (!loadIcon) {
        LetterIcon(name = name, packageName = packageName, modifier = dimModifier, size = size)
        return
    }
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    val icon by rememberAppIcon(packageName, versionKey, sizePx)
    val loaded = icon
    if (loaded != null) {
        Image(
            bitmap = remember(loaded) { loaded.asImageBitmap() },
            contentDescription = null,
            modifier = dimModifier.size(size),
            colorFilter = if (dimmed) GrayscaleFilter else null,
        )
    } else {
        LetterIcon(name = name, packageName = packageName, modifier = dimModifier, size = size)
    }
}

/** 無効にしたアプリのアイコンの薄さ。 */
private const val DIMMED_ALPHA = 0.45f

/** 無効にしたアプリのアイコンを灰色にする。 */
private val GrayscaleFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@Composable
private fun LetterIcon(name: String, packageName: String, modifier: Modifier, size: Dp) {
    val color = IconPalette[packageName.hashCode().absoluteValue % IconPalette.size]
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.22f))
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.take(1),
            color = Color.White,
            fontSize = (size.value * 0.45f).sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * 確認状態の印（未確認：灰色の点線の丸に「?」／問題なし：緑の丸に「✓」／要注意（対応待ち）：赤の丸に「!」／
 * 要注意（対応済み）：赤の丸に「!」と、右上に小さな緑の丸の「✓」）。
 */
@Composable
fun StatusMark(status: ReviewStatus, modifier: Modifier = Modifier, size: Dp = 28.dp) {
    val colors = AppWatchTheme.colors
    val description = stringResource(status.labelRes())
    if (status == ReviewStatus.CAUTION_HANDLED) {
        Box(modifier.size(size).clearAndSetSemantics { contentDescription = description }) {
            StatusCircle(ReviewStatus.CAUTION, Modifier.matchParentSize(), size)
            // 右上の小さな緑のチェック（地の色で縁取り、どの色の上でも見分けられるようにする）
            val badge = size * 0.62f
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = badge * 0.3f, y = -badge * 0.3f)
                    .size(badge)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(1.dp)
                    .clip(CircleShape)
                    .background(colors.ok),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.mark_ok),
                    color = colors.onOk,
                    fontSize = (badge.value * 0.62f).sp,
                    lineHeight = (badge.value * 0.62f).sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        return
    }
    StatusCircle(status, modifier.clearAndSetSemantics { contentDescription = description }, size)
}

/** 確認状態の丸（[StatusMark] の本体。対応済みの小さなチェックは除く）。 */
@Composable
private fun StatusCircle(status: ReviewStatus, modifier: Modifier, size: Dp) {
    val colors = AppWatchTheme.colors
    val textSize = (size.value * 0.55f).sp
    val (background, foreground, mark) = when (status) {
        ReviewStatus.UNCONFIRMED -> Triple(Color.Transparent, colors.unconfirmed, R.string.mark_unconfirmed)
        ReviewStatus.OK -> Triple(colors.ok, colors.onOk, R.string.mark_ok)
        ReviewStatus.CAUTION, ReviewStatus.CAUTION_HANDLED -> Triple(colors.danger, colors.onDanger, R.string.mark_caution)
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        if (status == ReviewStatus.UNCONFIRMED) {
            Canvas(Modifier.matchParentSize()) {
                val strokeWidth = 1.5.dp.toPx()
                drawCircle(
                    color = colors.unconfirmed,
                    radius = (this.size.minDimension - strokeWidth) / 2f,
                    style = Stroke(
                        width = strokeWidth,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.5.dp.toPx())),
                    ),
                )
            }
        }
        Text(
            text = stringResource(mark),
            color = foreground,
            fontSize = textSize,
            fontWeight = FontWeight.Bold,
        )
    }
}
