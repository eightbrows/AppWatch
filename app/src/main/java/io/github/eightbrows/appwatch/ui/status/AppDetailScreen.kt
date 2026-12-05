package io.github.eightbrows.appwatch.ui.status

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.eightbrows.appwatch.R
import io.github.eightbrows.appwatch.data.record.AppChange
import io.github.eightbrows.appwatch.data.record.ChangeType
import io.github.eightbrows.appwatch.data.record.StatusChangeReason
import io.github.eightbrows.appwatch.data.status.AppStatusEntry
import io.github.eightbrows.appwatch.model.AppKind
import io.github.eightbrows.appwatch.model.AppWarning
import io.github.eightbrows.appwatch.model.ReviewStatus
import io.github.eightbrows.appwatch.ui.components.DisabledChip
import io.github.eightbrows.appwatch.ui.components.ScreenTopBar
import io.github.eightbrows.appwatch.ui.top.LongPressSettingsButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import io.github.eightbrows.appwatch.ui.components.StatusMark
import io.github.eightbrows.appwatch.ui.components.ViewingBand
import io.github.eightbrows.appwatch.ui.components.ViewingFooter
import io.github.eightbrows.appwatch.ui.components.AppIcon
import io.github.eightbrows.appwatch.ui.components.AbsentMark
import io.github.eightbrows.appwatch.ui.components.ReasonChips
import io.github.eightbrows.appwatch.ui.components.ReasonExplanationSheet
import io.github.eightbrows.appwatch.ui.components.formatDate
import io.github.eightbrows.appwatch.ui.components.formatDateRange
import io.github.eightbrows.appwatch.ui.components.withDaysAgo
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.clickable
import io.github.eightbrows.appwatch.model.AppSearch
import io.github.eightbrows.appwatch.model.ReviewReason
import io.github.eightbrows.appwatch.ui.components.formatShortDate
import io.github.eightbrows.appwatch.ui.components.labelRes
import io.github.eightbrows.appwatch.ui.components.LabelChip
import io.github.eightbrows.appwatch.ui.components.shownAppName
import io.github.eightbrows.appwatch.ui.components.toLocalDateTime
import io.github.eightbrows.appwatch.ui.theme.AppWatchTheme

/** アプリの詳細を見る人。 */
enum class DetailViewer {
    /** 管理者（設定メニューから）。確認状態・管理者メモを編集できる。選択中のデータを見る */
    HELPER,

    /** 本人（トップから）。見るだけ。いつもこの端末のデータを見る */
    PERSON,
}

/**
 * アプリの詳細。画面サンプル 07_app_detail_admin.png。本人用と管理者用で同じ部品・同じ並びを使う。
 * - 管理者用：確認状態と管理者メモを編集できる。「保存」で前の画面に戻り、そこで「元に戻す」付きのお知らせを出す。
 *   保存しないで戻るときは確認を出す。取り込んだデータを見ているときは見るだけ。
 * - 本人用：確認状態・管理者メモは見るだけ（「（管理者が設定）」を添える）。下部は「Android のアプリ情報」と「削除する」だけ。
 *   「管理者用」の印は出さない。削除して戻ってきたら、チェックで端末から消えたのが分かった時点でトップへ戻る。
 * 「削除する」は、削除の確認を出してから Android の削除の確認に進む。
 */
@Composable
fun AppDetailRoute(
    controller: AppStatusController,
    packageName: String,
    viewer: DetailViewer,
    onBack: () -> Unit,
    /** 削除の確認を出す */
    onDelete: (AppStatusEntry) -> Unit,
    onOpenAppInfo: (AppStatusEntry) -> Unit,
    /**
     * 管理者用で、いつもこの端末のデータを見るか（本人用の詳細の歯車から開いたとき）。
     * 確認状態の画面で取り込んだデータを選んでいても、本人の端末のアプリの詳細を開く。
     */
    localOnly: Boolean = false,
    /** 本人用：右上の歯車を長押ししたとき、このアプリの管理者用の詳細を開く */
    onOpenHelperDetail: () -> Unit = {},
) {
    val forHelper = viewer == DetailViewer.HELPER
    val useLocal = !forHelper || localOnly
    val detail by remember(packageName, viewer, useLocal) {
        if (useLocal) controller.localDetail(packageName) else controller.detail(packageName)
    }.collectAsState(initial = null)
    val selection by remember { controller.selection }.collectAsState(initial = null)
    // 取り込んだデータを見ているときは、見るだけ（保存・アプリ情報・削除・登録の解除を出さない）
    val viewing = forHelper && !useLocal && selection?.isViewingImported == true
    // 確認状態・管理者メモを編集できるか（管理者が、この端末のデータを見ているとき）
    val editable = forHelper && !viewing
    val entry = detail?.entry

    // 編集中の値（画面の回転でも消えないように保存する）。読み込んだ最初の1回だけ、保存されている値を入れる
    var initialized by rememberSaveable { mutableStateOf(false) }
    var status by rememberSaveable { mutableStateOf(ReviewStatus.UNCONFIRMED) }
    var memo by rememberSaveable { mutableStateOf("") }
    // 「問題なし」のボタンを押したか（すでに問題なしでも、後から付いた再導入の警告を消せるように）
    var pressedOk by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var confirmUnregister by rememberSaveable { mutableStateOf(false) }
    // 注意の説明（下から出る画面）を出しているか
    var showExplanation by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(entry) {
        if (!initialized && entry != null) {
            status = entry.status
            memo = entry.adminMemo.orEmpty()
            initialized = true
        }
    }
    // 本人用：「削除する」を押したか。戻ってきてチェックで端末から消えたのが分かったら、トップへ戻る
    var deleteRequested by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(detail, deleteRequested) {
        if (!forHelper && deleteRequested && detail != null && entry?.isPresent != true) onBack()
    }

    val isDirty = editable && entry != null && initialized && (
        status != entry.status ||
            memo.trim() != entry.adminMemo.orEmpty() ||
            (pressedOk && status == ReviewStatus.OK && entry.hasRecordedWarnings)
        )
    val tryBack: () -> Unit = { if (isDirty) confirmDiscard = true else onBack() }
    BackHandler(enabled = isDirty) { confirmDiscard = true }

    // 本人用：管理者用の詳細で保存・解除して戻ってきたら、この画面で「元に戻す」付きのお知らせを出す
    val snackbarHostState = remember { SnackbarHostState() }
    if (!forHelper) rememberNoticePresenter(controller, snackbarHostState)

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
    ) {
        ScreenTopBar(
            title = stringResource(R.string.detail_title),
            onBack = tryBack,
            showAdminBadge = forHelper,
            actions = {
                // 本人用：トップと同じ歯車。長押しで、このアプリの管理者用の詳細を開く
                if (!forHelper) LongPressSettingsButton(onLongPress = onOpenHelperDetail)
            },
        )
        val current = detail
        if (current == null || entry == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (current == null) CircularProgressIndicator()
            }
            return@Column
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (forHelper && !useLocal) selection?.let { ViewingBand(it) }
            Header(entry, loadIcon = !viewing)
            WarningBox(entry, current.events, onExplain = { showExplanation = true })
            SectionLabel(stringResource(R.string.detail_status))
            if (editable) {
                StatusButtons(
                    selected = status,
                    onSelect = {
                        status = it
                        if (it == ReviewStatus.OK) pressedOk = true
                    },
                )
            } else {
                // 見るだけ：本人には「（管理者が設定）」を添える。取り込んだデータは選ばれた確認状態だけを示す
                StatusView(entry.status, showsByAdmin = !forHelper)
            }
            SectionLabel(stringResource(R.string.app_admin_memo))
            if (editable) {
                OutlinedTextField(
                    value = memo,
                    onValueChange = { memo = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    placeholder = { Text(stringResource(R.string.detail_memo_hint)) },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            } else {
                MemoView(entry.adminMemo?.takeIf { it.isNotBlank() } ?: stringResource(R.string.detail_memo_none))
            }
            SectionLabel(stringResource(R.string.detail_history))
            History(current.events)
        }
        if (viewing) {
            ViewingFooter()
            return@Column
        }
        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.padding(horizontal = 8.dp))
        BottomButtons(
            entry = entry,
            viewer = viewer,
            canSave = isDirty,
            onSave = {
                controller.saveDetail(entry, status, memo)
                onBack()
            },
            onOpenAppInfo = { onOpenAppInfo(entry) },
            onDelete = {
                deleteRequested = true
                onDelete(entry)
            },
            onUnregister = { confirmUnregister = true },
        )
    }

    if (showExplanation && entry != null) {
        ReasonExplanationSheet(
            appName = shownAppName(entry.name, entry.isSelf),
            applying = ReviewReason.of(entry.warnings, entry.status, isSelf = entry.isSelf),
            onDismiss = { showExplanation = false },
        )
    }

    if (confirmUnregister && entry != null) {
        AlertDialog(
            onDismissRequest = { confirmUnregister = false },
            title = { Text(stringResource(R.string.detail_unregister_title)) },
            text = { Text(stringResource(R.string.detail_unregister_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmUnregister = false
                    controller.unregister(entry)
                    onBack()
                }) { Text(stringResource(R.string.detail_unregister_confirm), color = AppWatchTheme.colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmUnregister = false }) { Text(stringResource(R.string.detail_unregister_cancel)) }
            },
        )
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.detail_discard_title)) },
            text = { Text(stringResource(R.string.detail_discard_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscard = false
                    onBack()
                }) { Text(stringResource(R.string.detail_discard_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) { Text(stringResource(R.string.detail_discard_cancel)) }
            },
        )
    }
}

@Composable
internal fun SectionLabel(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .padding(top = 4.dp)
            .semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
    )
}

/** アイコン、アプリ名、バージョン、入手元・インストール日、パッケージ名。端末にないアプリは灰色の印。 */
@Composable
internal fun Header(entry: AppStatusEntry, loadIcon: Boolean = true) {
    Row(verticalAlignment = Alignment.Top) {
        if (entry.isPresent) {
            AppIcon(name = shownAppName(entry.name, entry.isSelf), packageName = entry.packageName, size = 56.dp, versionKey = entry.versionName.orEmpty(), loadIcon = loadIcon)
        } else {
            AbsentMark(shownAppName(entry.name, entry.isSelf))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    // チェックで一度も見ていない（入れてすぐ消した）アプリは、名前の代わりにパッケージ名
                    text = if (entry.isInfoUnknown) AppSearch.breakablePackageName(entry.packageName) else shownAppName(entry.name, entry.isSelf),
                    style = MaterialTheme.typography.titleLarge,
                    color = if (entry.isPresent) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (entry.isSelf) SmallLabel(stringResource(R.string.app_self_label))
                // 入れてすぐ消したアプリの札（確認状態の画面と同じ、オレンジ）
                if (entry.quickRemoved) {
                    LabelChip(
                        text = stringResource(R.string.status_badge_quick_removed),
                        container = AppWatchTheme.colors.warningChip,
                        content = AppWatchTheme.colors.onWarningChip,
                    )
                }
                // 「無効化」の札は、トップ・確認状態の画面と同じ（濃い灰色に白い字、緑の✓）
                if (entry.isPresent && !entry.isEnabled) {
                    DisabledChip()
                }
            }
            entry.versionName?.takeIf { it.isNotBlank() }?.let {
                DetailText(stringResource(R.string.format_version, it))
            }
            val removedAt = entry.removedAt
            val removedFrom = entry.removedFrom
            when {
                // 消えた時刻が幅でしか分からない時は「11/27(金) 10:00〜22:00 の間に削除」
                !entry.isPresent && removedAt != null && removedFrom != null -> DetailText(
                    withDaysAgo(stringResource(R.string.status_row_quick_removed_range, formatDateRange(removedFrom, removedAt)), removedAt),
                )
                !entry.isPresent && removedAt != null ->
                    DetailText(withDaysAgo(stringResource(R.string.status_row_removed, formatShortDate(removedAt.toLocalDateTime())), removedAt))
                !entry.isPresent && entry.kind == null -> DetailText(stringResource(R.string.status_row_not_installed))
            }
            val kind = entry.kind
            val source = entry.source
            val installed = entry.firstInstallTime?.takeIf { it > 0 }
            when {
                // 入れてすぐ消したアプリは、版・入手元・署名が分からない
                entry.isInfoUnknown -> DetailText(stringResource(R.string.detail_info_unknown))
                kind == AppKind.USER_INSTALLED && source != null && installed != null -> DetailText(
                    withDaysAgo(stringResource(R.string.detail_installed, stringResource(source.labelRes()), formatDate(installed)), installed),
                )
                kind != null -> DetailText(stringResource(kind.labelRes()))
            }
            if (!entry.isInfoUnknown) {
                Text(
                    text = AppSearch.breakablePackageName(entry.packageName),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun DetailText(text: AnnotatedString) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun DetailText(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * 警告の欄。理由はトップ・確認状態の画面と同じ札で出し、再インストール・署名の変更は日付の説明を添える。
 * 要注意は赤、それ以外で警告があれば橙の枠。本アプリ自身には警告の札を出さないので、要注意でなければ欄ごと出さない。
 * 見出しの右に「説明 ›」を出し、欄のどこを押しても注意の説明（[onExplain]）を開く。
 */
@Composable
internal fun WarningBox(entry: AppStatusEntry, events: List<AppChange>, onExplain: () -> Unit) {
    val colors = AppWatchTheme.colors
    val isCaution = entry.status == ReviewStatus.CAUTION
    val reasons = ReviewReason.of(entry.warnings, entry.status, isSelf = entry.isSelf)
    if (reasons.isEmpty()) return
    val accent = if (isCaution) colors.danger else colors.warning
    val clickLabel = stringResource(R.string.reason_open_explanation)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, if (isCaution) colors.danger else colors.warningBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClickLabel = clickLabel, role = Role.Button, onClick = onExplain),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_warning), contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(if (isCaution) R.string.detail_caution_title else R.string.detail_warning_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.reason_more),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
                Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            ReasonChips(reasons)
            // 札と同じ順（以前に削除 → 署名の変更）。札を出していない警告の説明は出さない
            listOf(AppWarning.REINSTALLED, AppWarning.SIGNATURE_CHANGED).filter { it in entry.warnings && !entry.isSelf }.forEach { warning ->
                val text = datedWarningText(warning, entry, events) ?: return@forEach
                Text(
                    text = stringResource(R.string.detail_warning_item, text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/** 日付の分かる警告の説明。再インストールは削除した日と入れ直した日、署名の変更は見つけた日。それ以外は null（札だけ）。 */
@Composable
private fun datedWarningText(warning: AppWarning, entry: AppStatusEntry, events: List<AppChange>): String? {
    val reinstalledAt = entry.reinstalledAt
    val signatureAt = entry.signatureChangedAt
    return when {
        warning == AppWarning.REINSTALLED && reinstalledAt != null -> {
            val removed = events.lastOrNull { it.type == ChangeType.REMOVED && it.occurredAt <= reinstalledAt }
            val reinstalled = formatShortDate(reinstalledAt.toLocalDateTime())
            if (removed != null) {
                stringResource(R.string.detail_reinstalled_dates, formatShortDate(removed.occurredAt.toLocalDateTime()), reinstalled)
            } else {
                stringResource(R.string.detail_reinstalled_date, reinstalled)
            }
        }
        warning == AppWarning.SIGNATURE_CHANGED && signatureAt != null ->
            stringResource(R.string.detail_signature_changed_date, formatShortDate(signatureAt.toLocalDateTime()))
        else -> null
    }
}

/**
 * 確認の状態の4つのボタン。左が安全側・右が要確認側（問題なし／要注意 対応済み／要注意 対応待ち／未確認）。
 * 1列に4つ並べ、要注意の2つは2行。上にその状態の小さな印（一覧と同じ）を付ける。
 * 選ばれたボタンは枠なしで、その状態の色で塗り、字を太くする（印は塗ったボタンの上の形）。
 * 選ばれていないボタンは白地に細い灰色の枠。色の付いた太い枠は使わない（どこでも「選ばれている」を枠で示さない）。
 * 読み上げは略さない名前（「要注意（対応待ち）」など）。
 */
@Composable
private fun StatusButtons(selected: ReviewStatus, onSelect: (ReviewStatus) -> Unit) {
    val colors = AppWatchTheme.colors
    Row(
        modifier = Modifier.height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        STATUS_BUTTON_ORDER.forEach { status ->
            val isSelected = status == selected
            // 選ばれた時の地と字の色
            val (fill, onFill) = when (status) {
                ReviewStatus.OK -> colors.ok to colors.onOk
                ReviewStatus.CAUTION_HANDLED -> colors.handledButton to colors.onDanger
                ReviewStatus.CAUTION -> colors.danger to colors.onDanger
                ReviewStatus.UNCONFIRMED -> colors.unconfirmedFill to colors.onUnconfirmedFill
            }
            val fullName = stringResource(status.labelRes())
            val detail = when (status) {
                ReviewStatus.CAUTION -> R.string.caution_pending_short
                ReviewStatus.CAUTION_HANDLED -> R.string.caution_handled_short
                else -> null
            }
            Surface(
                onClick = { onSelect(status) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 64.dp)
                    .fillMaxHeight()
                    .semantics {
                        role = Role.RadioButton
                        this.selected = isSelected
                    },
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) fill else MaterialTheme.colorScheme.surface,
                border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .padding(horizontal = 2.dp, vertical = 6.dp)
                        // 押せる部分（Surface）に、略さない名前を読ませる
                        .clearAndSetSemantics { contentDescription = fullName },
                ) {
                    StatusMark(status = status, size = 18.dp, onFill = isSelected, decorative = true)
                    Spacer(Modifier.height(3.dp))
                    val textColor = if (isSelected) onFill else MaterialTheme.colorScheme.onSurface
                    Text(
                        text = stringResource(if (detail != null) R.string.status_group_caution else status.labelRes()),
                        style = MaterialTheme.typography.bodyMedium.copy(lineBreak = LineBreak.Heading),
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = textColor,
                        textAlign = TextAlign.Center,
                    )
                    if (detail != null) {
                        Text(
                            text = stringResource(detail),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = textColor,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

/** 確認の状態のボタンの並び（左が安全側、右が要確認側）。まとめて変えるボタンと同じ並び。 */
internal val STATUS_BUTTON_ORDER = listOf(ReviewStatus.OK, ReviewStatus.CAUTION_HANDLED, ReviewStatus.CAUTION, ReviewStatus.UNCONFIRMED)

/** これまでの経緯（古い順）。 */
@Composable
internal fun History(events: List<AppChange>) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (events.isEmpty()) {
                Text(
                    text = stringResource(R.string.detail_history_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            events.forEach { event ->
                Column(Modifier.semantics(mergeDescendants = true) {}) {
                    Text(
                        text = historyText(event, events),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    // 時刻が幅でしか分からない変化（入れてすぐ消した）は「11/27(金) 10:00〜22:00」
                    val from = event.occurredFrom
                    Text(
                        text = withDaysAgo(if (from != null) formatDateRange(from, event.occurredAt) else formatDate(event.occurredAt), event.occurredAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** これまでの経緯の1行の文。 */
@Composable
private fun historyText(event: AppChange, all: List<AppChange>): String = when (event.type) {
    ChangeType.ADDED -> if (event.isReinstall) {
        val signatureChanged = all.any {
            it.type == ChangeType.SIGNATURE_CHANGED && it.occurredAt == event.occurredAt && it.packageName == event.packageName
        }
        stringResource(if (signatureChanged) R.string.history_reinstalled_changed else R.string.history_reinstalled_same)
    } else {
        stringResource(R.string.history_added)
    }
    ChangeType.REMOVED -> stringResource(R.string.history_removed)
    ChangeType.UPDATED -> stringResource(
        R.string.history_updated,
        event.oldVersionName ?: event.oldVersionCode?.toString().orEmpty(),
        event.versionName ?: event.versionCode?.toString().orEmpty(),
    )
    ChangeType.ENABLED -> stringResource(R.string.history_enabled)
    ChangeType.DISABLED -> stringResource(R.string.history_disabled)
    ChangeType.SIGNATURE_CHANGED -> stringResource(R.string.history_signature_changed)
    ChangeType.RESET -> stringResource(R.string.history_reset)
    ChangeType.STATUS_CHANGED -> {
        val newLabel = stringResource((event.newStatus ?: ReviewStatus.UNCONFIRMED).labelRes())
        when (event.reason) {
            StatusChangeReason.UNDO ->
                stringResource(R.string.history_status_undo, stringResource((event.oldStatus ?: ReviewStatus.UNCONFIRMED).labelRes()), newLabel)
            StatusChangeReason.SIGNATURE_CHANGED -> stringResource(R.string.history_status_signature, newLabel)
            StatusChangeReason.REINSTALLED -> stringResource(R.string.history_status_reinstalled, newLabel)
            else -> stringResource(R.string.history_status_set, newLabel)
        }
    }
    ChangeType.MEMO_CHANGED -> when {
        event.reason == StatusChangeReason.UNDO -> stringResource(R.string.history_memo_undo)
        event.newAdminMemo == null -> stringResource(R.string.history_memo_removed)
        else -> stringResource(R.string.history_memo_changed)
    }
    ChangeType.PRE_REGISTERED -> stringResource(
        if (event.reason == StatusChangeReason.UNDO) R.string.history_pre_registered_undo else R.string.history_pre_registered,
    )
    ChangeType.UNREGISTERED -> stringResource(
        if (event.reason == StatusChangeReason.UNDO) R.string.history_unregistered_undo else R.string.history_unregistered,
    )
    ChangeType.QUICK_REMOVED -> stringResource(R.string.history_quick_removed)
    // 知らない種類（新しい版のアプリが書いたもの）
    ChangeType.UNKNOWN -> stringResource(R.string.history_other_change)
}

/**
 * 下部のボタン。
 * - 管理者用：「保存」「Android のアプリ情報」「削除する」。端末にないアプリは、アプリ情報と削除を押せない。
 *   端末にない登録済みのアプリは、アプリ情報と削除の代わりに「登録を解除」。
 * - 本人用：「Android のアプリ情報」と「削除する」だけ。「削除する」は後から導入のアプリだけに出す。
 */
@Composable
private fun BottomButtons(
    entry: AppStatusEntry,
    viewer: DetailViewer,
    canSave: Boolean,
    onSave: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onDelete: () -> Unit,
    onUnregister: () -> Unit,
) {
    val colors = AppWatchTheme.colors
    val forHelper = viewer == DetailViewer.HELPER
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (forHelper) {
                Button(
                    onClick = onSave,
                    enabled = canSave,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(stringResource(R.string.detail_save), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
            if (forHelper && entry.isPreRegistered && !entry.isPresent) {
                OutlinedButton(
                    onClick = onUnregister,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.danger),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger),
                ) {
                    Text(stringResource(R.string.detail_unregister), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                return@Column
            }
            // 削除できるのは後から導入したアプリだけ（プリインストール・システムは Android のアプリ情報から）
            val canDelete = entry.isPresent && entry.kind == AppKind.USER_INSTALLED
            // 本人用は、削除できないアプリでは「削除する」を出さない（管理者用は押せない形で出す）
            val showDelete = forHelper || canDelete
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpenAppInfo,
                    enabled = entry.isPresent,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                ) {
                    Text(
                        stringResource(R.string.action_app_info),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (entry.isPresent) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                }
                if (showDelete) {
                    OutlinedButton(
                        onClick = onDelete,
                        enabled = canDelete,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            if (canDelete) 1.5.dp else 1.dp,
                            if (canDelete) colors.danger else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                    ) {
                        Text(
                            stringResource(R.string.action_delete_app),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

/** 確認の状態（見るだけ）。「未確認」以外は「（管理者が設定）」を添える。 */
@Composable
internal fun StatusView(status: ReviewStatus, showsByAdmin: Boolean = true) {
    val colors = AppWatchTheme.colors
    val color = when (status) {
        ReviewStatus.CAUTION, ReviewStatus.CAUTION_HANDLED -> colors.danger
        ReviewStatus.OK -> colors.ok
        ReviewStatus.UNCONFIRMED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusMark(status = status, size = 28.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(status.labelRes()),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = color,
            )
            if (showsByAdmin && status != ReviewStatus.UNCONFIRMED) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.detail_status_by_admin),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** 管理者メモ（見るだけ）。本人用と、取り込んだデータを見ているときの管理者用で使う。 */
@Composable
internal fun MemoView(memo: String) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = memo,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
