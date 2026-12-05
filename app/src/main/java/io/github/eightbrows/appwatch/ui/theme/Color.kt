package io.github.eightbrows.appwatch.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// 画面サンプル（docs/mockups）に合わせた色。ダークは同じ意味の色を暗い背景向けに調整したもの。

// ---- ライト ----
internal val LightBackground = Color(0xFFF5F4F0)
internal val LightSurface = Color(0xFFFFFFFF)
internal val LightOnSurface = Color(0xFF1C1B1A)
internal val LightOnSurfaceVariant = Color(0xFF66625C)
internal val LightOutline = Color(0xFFCFCBC4)
internal val LightOutlineVariant = Color(0xFFE6E3DD)
internal val LightPrimary = Color(0xFF1F4E9C)

// ---- ダーク ----
internal val DarkBackground = Color(0xFF141414)
internal val DarkSurface = Color(0xFF222120)
internal val DarkOnSurface = Color(0xFFEDEAE5)
internal val DarkOnSurfaceVariant = Color(0xFFB4AFA8)
internal val DarkOutline = Color(0xFF5A5650)
internal val DarkOutlineVariant = Color(0xFF34322F)
internal val DarkPrimary = Color(0xFFA9C4F5)

// 「管理者用」の印。ダークでも同じ黄色にして目立たせる
private val AdminBadgeYellow = Color(0xFFFFD54F)
private val OnAdminBadge = Color(0xFF1C1B1A)

/** Material 3 の色の組にない、このアプリ用の色。 */
@Immutable
data class AppWatchColors(
    /** 要注意・削除ボタン */
    val danger: Color,
    val onDanger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    /** 警告あり */
    val warning: Color,
    val warningBorder: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    /** 強い警告の色 */
    val warningStrong: Color,
    /**
     * オレンジの塗りの札・丸い印の地（履歴と比較の「署名が変わった」「入れてすぐ消した」「再インストール」）。白い字。
     * 白い字との濃さの比が 4.5:1 以上になる色（ダークは [warningStrong] より少し暗い）。
     */
    val orangeChip: Color,
    /** 確認が必要になった理由の札（警告：オレンジ系、要注意：赤系） */
    val warningChip: Color,
    val onWarningChip: Color,
    val dangerChip: Color,
    val onDangerChip: Color,
    /** 「対応済み」の札（緑系）。 */
    val okChip: Color,
    val onOkChip: Color,
    /**
     * 要注意（対応済み）の薄い赤（「対応待ち」の [danger] より薄い赤）。印の角丸の四角と、
     * 対応済みのボタン（まとめて変えるボタン・アプリの詳細で選ばれた時）の地。字・記号は白。
     */
    val handledButton: Color,
    /** アプリの詳細の確認の状態で「未確認」が選ばれた時のボタンの地（灰色）。字・記号は白（4.5:1 以上）。 */
    val unconfirmedFill: Color,
    val onUnconfirmedFill: Color,
    /** 無効のアプリの行・カードの地（一段濃い灰色）。 */
    val disabledRow: Color,
    /**
     * 安全側（消えた・止まった）の札と丸い印：濃い灰色の地に白い字、先頭に緑の印。
     * アプリの状態の「無効化」の札と、履歴と比較の「削除」「無効化」で使う。
     */
    val safeChip: Color,
    val onSafeChip: Color,
    val safeMark: Color,
    /**
     * 履歴と比較の件数ボタンの「削除」「無効化」の数の色（安全側の灰色）。ライトは [safeChip] と同じ。
     * ダークは暗い地の上で読めるように、同じ灰色の系統の明るい色にする。
     */
    val safeCount: Color,
    /**
     * 履歴と比較の件数ボタンの「署名」の数の色（オレンジ）。ライトは [warningStrong] と同じ。
     * ダークは暗い地の上で読めるように、明るいオレンジ（警告の字の色と同じ）にする。
     */
    val orangeCount: Color,
    /** 一覧の管理者メモの1行（薄い黄色の地）。無効の行の中は地の色を合わせる。 */
    val memo: Color,
    val memoOnDisabled: Color,
    val onMemo: Color,
    /** 安全な方の操作（本アプリの削除警告の「やめる」） */
    val safeAction: Color,
    val onSafeAction: Color,
    /** 問題なし・許可済み */
    val ok: Color,
    val onOk: Color,
    /** 未確認の印 */
    val unconfirmed: Color,
    /** 切り替えボタンの背景と、選ばれているもの */
    val segmentTrack: Color,
    val segmentSelected: Color,
    /** 「管理者用」の印（ライト・ダークとも黄色の背景に濃い文字） */
    val adminBadge: Color,
    val onAdminBadge: Color,
    /** トップ右上の歯車（薄い色） */
    val subtleIcon: Color,
)

internal val LightAppWatchColors = AppWatchColors(
    danger = Color(0xFFB3261E),
    onDanger = Color(0xFFFFFFFF),
    dangerContainer = Color(0xFFFDECEA),
    onDangerContainer = Color(0xFF9C1F18),
    warning = Color(0xFF9A4A00),
    warningBorder = Color(0xFFEBA77A),
    warningContainer = Color(0xFFFFF3E5),
    onWarningContainer = Color(0xFF8A4300),
    warningStrong = Color(0xFFB8480F),
    orangeChip = Color(0xFFB8480F),
    warningChip = Color(0xFFFFDDB8),
    onWarningChip = Color(0xFF6B3300),
    dangerChip = Color(0xFFFAD4D0),
    onDangerChip = Color(0xFF8C1D18),
    okChip = Color(0xFFDDEFD9),
    onOkChip = Color(0xFF1E5A22),
    handledButton = Color(0xFFD9675E),
    unconfirmedFill = Color(0xFF6B6862),
    onUnconfirmedFill = Color(0xFFFFFFFF),
    disabledRow = Color(0xFFDEDCD5),
    safeChip = Color(0xFF4A4D52),
    onSafeChip = Color(0xFFFFFFFF),
    safeMark = Color(0xFF7BD88A),
    safeCount = Color(0xFF4A4D52),
    orangeCount = Color(0xFFB8480F),
    memo = Color(0xFFF6F3E6),
    memoOnDisabled = Color(0xFFEDEBE3),
    onMemo = Color(0xFF3A3F46),
    safeAction = Color(0xFF1F4FAE),
    onSafeAction = Color(0xFFFFFFFF),
    ok = Color(0xFF2E7D32),
    onOk = Color(0xFFFFFFFF),
    unconfirmed = Color(0xFF8A867F),
    segmentTrack = Color(0xFFE8E5DF),
    segmentSelected = Color(0xFFFFFFFF),
    adminBadge = AdminBadgeYellow,
    onAdminBadge = OnAdminBadge,
    subtleIcon = Color(0xFF9E9A94),
)

internal val DarkAppWatchColors = AppWatchColors(
    danger = Color(0xFFC6352C),
    onDanger = Color(0xFFFFFFFF),
    dangerContainer = Color(0xFF3D1E1B),
    onDangerContainer = Color(0xFFFFB4AB),
    warning = Color(0xFFF2B37E),
    warningBorder = Color(0xFFA8693F),
    warningContainer = Color(0xFF3A2A1A),
    onWarningContainer = Color(0xFFF6C38F),
    warningStrong = Color(0xFFC75A1E),
    orangeChip = Color(0xFFB5501A),
    warningChip = Color(0xFF5C3A12),
    onWarningChip = Color(0xFFFFD9AE),
    dangerChip = Color(0xFF6B1F1A),
    onDangerChip = Color(0xFFFFDAD5),
    okChip = Color(0xFF1F4A24),
    onOkChip = Color(0xFFC8EBC4),
    handledButton = Color(0xFFD46861),
    unconfirmedFill = Color(0xFF77736E),
    onUnconfirmedFill = Color(0xFFFFFFFF),
    disabledRow = Color(0xFF3B3936),
    safeChip = Color(0xFF6B6E73),
    onSafeChip = Color(0xFFFFFFFF),
    safeMark = Color(0xFFA5EFAE),
    safeCount = Color(0xFF9EA1A6),
    orangeCount = Color(0xFFF2B37E),
    memo = Color(0xFF3A3624),
    memoOnDisabled = Color(0xFF46433B),
    onMemo = Color(0xFFECE6CF),
    safeAction = Color(0xFF9DBBF2),
    onSafeAction = Color(0xFF0B1F44),
    ok = Color(0xFF81C784),
    onOk = Color(0xFF0D2B10),
    unconfirmed = Color(0xFF9A958E),
    segmentTrack = Color(0xFF2F2D2B),
    segmentSelected = Color(0xFF4A4744),
    adminBadge = AdminBadgeYellow,
    onAdminBadge = OnAdminBadge,
    subtleIcon = Color(0xFF77736D),
)
