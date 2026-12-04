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
import androidx.compose.ui.draw.drawBehind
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
 * 要注意（対応済み）：白い丸に赤い「!」、外側に太い緑の縁）。
 * 記号は文字ではなくベクターの絵（ic_mark_*）で描き、丸の上下・左右の中心に置く（文字は行の高さの中で下にずれるため）。
 * 対応済みの印の外側の大きさは、印の大きさ + 両側 [HANDLED_OUTSET]（前の緑の輪と同じ）。はみ出す分は場所を取らない。
 * 緑の縁の太さは外側の半径の [HANDLED_BORDER_RATIO]。並べる所では、印を丸く切り抜かないこと。
 */
@Composable
fun StatusMark(status: ReviewStatus, modifier: Modifier = Modifier, size: Dp = 28.dp) {
    val colors = AppWatchTheme.colors
    val description = stringResource(status.labelRes())
    if (status == ReviewStatus.CAUTION_HANDLED) {
        val border = colors.handledRing
        val inside = colors.handledInside
        // 外側の半径と、白い丸の半径（＝外側から緑の縁の太さを引いたもの）
        val outer = size / 2 + HANDLED_OUTSET
        val inner = outer * (1f - HANDLED_BORDER_RATIO)
        Box(
            modifier
                .size(size)
                .drawBehind {
                    drawCircle(border, outer.toPx())
                    drawCircle(inside, inner.toPx())
                }
                .clearAndSetSemantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_mark_exclamation),
                contentDescription = null,
                tint = colors.danger,
                modifier = Modifier.size(inner * 2 * HANDLED_SYMBOL_RATIO),
            )
        }
        return
    }
    StatusCircle(status, modifier.clearAndSetSemantics { contentDescription = description }, size)
}

/** 要注意（対応済み）の印が、印の大きさより外にはみ出す幅（片側。前の緑の輪と同じ外側の大きさ）。 */
private val HANDLED_OUTSET = 4.5.dp

/** 要注意（対応済み）の緑の縁の太さ（外側の半径に対する割合。3割ほど）。 */
private const val HANDLED_BORDER_RATIO = 0.3f

/** 要注意（対応済み）の白い丸の大きさに対する、中の「!」の絵の大きさ（白い丸が小さいので、ほかの印より大きめ）。 */
private const val HANDLED_SYMBOL_RATIO = 0.82f

/** 確認状態の丸（[StatusMark] の本体。対応済みの小さなチェックは除く）。 */
@Composable
private fun StatusCircle(status: ReviewStatus, modifier: Modifier, size: Dp) {
    val colors = AppWatchTheme.colors
    val (background, foreground, mark) = when (status) {
        ReviewStatus.UNCONFIRMED -> Triple(Color.Transparent, colors.unconfirmed, R.drawable.ic_mark_question)
        ReviewStatus.OK -> Triple(colors.ok, colors.onOk, R.drawable.ic_mark_check)
        ReviewStatus.CAUTION, ReviewStatus.CAUTION_HANDLED -> Triple(colors.danger, colors.onDanger, R.drawable.ic_mark_exclamation)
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
        Icon(
            painter = painterResource(mark),
            contentDescription = null,
            tint = foreground,
            modifier = Modifier.size(size * MARK_SYMBOL_RATIO),
        )
    }
}

/** 丸の大きさに対する、中の記号の絵の大きさ。 */
internal const val MARK_SYMBOL_RATIO = 0.72f
