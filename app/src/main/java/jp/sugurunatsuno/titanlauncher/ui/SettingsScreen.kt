package jp.sugurunatsuno.titanlauncher.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import jp.sugurunatsuno.titanlauncher.data.AppEntry
import jp.sugurunatsuno.titanlauncher.data.AppSearch
import jp.sugurunatsuno.titanlauncher.data.LauncherSettings
import jp.sugurunatsuno.titanlauncher.data.TextColorMode
import jp.sugurunatsuno.titanlauncher.data.WidgetPosition
import kotlinx.coroutines.delay
import java.time.LocalDateTime

/** Widget placements in the order the settings screen offers them. */
private val WidgetPositions = listOf(
    WidgetPosition.TOP_START,
    WidgetPosition.TOP_CENTER,
    WidgetPosition.BOTTOM_START,
)

/** Text-colour choices in the order the settings screen offers them. */
private val TextColorModes = listOf(TextColorMode.WHITE, TextColorMode.BLACK)

/**
 * Settings screen (SPEC Phase 2). Opened by long-pressing empty space on the
 * top screen, or from the app list. Every change is written to DataStore
 * immediately — there is no save button, and the widget block at the top of the
 * 内蔵ウィジェット section re-renders as the controls move, so size, padding,
 * placement and colour can be judged without leaving the screen.
 *
 * Slider drags update the preview on every tick but only persist on release
 * ([SliderRow]), so a drag does not rewrite DataStore dozens of times.
 */
@Composable
fun SettingsScreen(
    viewModel: LauncherViewModel,
    settings: LauncherSettings,
    allApps: List<AppEntry>,
    now: LocalDateTime,
    batteryPercent: Int,
    onClose: () -> Unit,
    onOpenAppList: () -> Unit,
) {
    val context = LocalContext.current
    val foreground = settings.foregroundColor()
    val focusRequester = remember { FocusRequester() }
    var confirmReset by remember { mutableStateOf(false) }
    var showAllApps by remember { mutableStateOf(false) }
    var showAddPinned by remember { mutableStateOf(false) }

    // Transient drag values for the built-in widget sliders. They keep the
    // preview live while the thumb moves; the values clear once DataStore
    // reports the persisted setting, so the preview never snaps back.
    var previewClockSize by remember { mutableStateOf<Float?>(null) }
    var previewPadding by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(settings.widgetClockTextSizeSp) { previewClockSize = null }
    LaunchedEffect(settings.widgetVerticalPaddingDp) { previewPadding = null }

    val previewSettings = settings.copy(
        widgetClockTextSizeSp = previewClockSize ?: settings.widgetClockTextSizeSp,
        widgetVerticalPaddingDp = previewPadding ?: settings.widgetVerticalPaddingDp,
    )

    val pinnedEntries = remember(allApps, settings.pinnedApps) {
        AppSearch.resolvePinned(allApps, settings.pinnedApps)
    }
    val pinnedKeys = remember(settings.pinnedApps) { settings.pinnedApps.toSet() }
    val addCandidates = remember(allApps, pinnedKeys) {
        allApps.filter { it.key !in pinnedKeys }
    }
    val hiddenEntries = remember(allApps, settings.hiddenApps) {
        AppSearch.resolveKeys(allApps, settings.hiddenApps.toList()).sortedBy { it.label }
    }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(settings.panelColor())
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                    onClose()
                    true
                } else {
                    false
                }
            }
            .focusRequester(focusRequester)
            .focusable(),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 20.dp),
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "設定",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = foreground,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "戻る",
                        fontSize = 15.sp,
                        color = foreground,
                        modifier = Modifier
                            .clickable { onClose() }
                            .padding(8.dp),
                    )
                }
            }

            // ---- Built-in widgets ----
            item { SectionTitle("内蔵ウィジェット", foreground) }
            item {
                Text(
                    text = "プレビュー（ドラッグ中も即時反映、離すと保存）",
                    fontSize = 12.sp,
                    color = foreground.copy(alpha = 0.6f),
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            item {
                WidgetPreview(
                    settings = previewSettings,
                    now = now,
                    batteryPercent = batteryPercent,
                )
            }
            item {
                SwitchRow("時計を表示", settings.showClock, foreground) { checked ->
                    viewModel.updateSettings { it.copy(showClock = checked) }
                }
            }
            item {
                SwitchRow("日付を表示", settings.showDate, foreground) { checked ->
                    viewModel.updateSettings { it.copy(showDate = checked) }
                }
            }
            item {
                SwitchRow("バッテリーを表示", settings.showBattery, foreground) { checked ->
                    viewModel.updateSettings { it.copy(showBattery = checked) }
                }
            }
            item {
                Column(Modifier.padding(vertical = 4.dp)) {
                    Text("配置", fontSize = 16.sp, color = foreground)
                    ChoiceRow(
                        options = WidgetPositions.map { position ->
                            widgetPositionLabel(position) to
                                (settings.widgetPosition == position)
                        },
                        foreground = foreground,
                        onSelect = { index ->
                            val position = WidgetPositions[index]
                            viewModel.updateSettings { it.copy(widgetPosition = position) }
                        },
                    )
                }
            }
            item {
                SliderRow(
                    label = "時計の文字サイズ",
                    value = settings.widgetClockTextSizeSp,
                    valueRange = 24f..72f,
                    valueText = { "${it.toInt()}sp" },
                    foreground = foreground,
                    onValueChange = { previewClockSize = it },
                ) { value ->
                    viewModel.updateSettings { it.copy(widgetClockTextSizeSp = value) }
                }
            }
            item {
                SliderRow(
                    label = "上下の余白",
                    value = settings.widgetVerticalPaddingDp.toFloat(),
                    valueRange = 0f..96f,
                    valueText = { "${it.toInt()}dp" },
                    foreground = foreground,
                    onValueChange = { previewPadding = it.toInt() },
                ) { value ->
                    viewModel.updateSettings { it.copy(widgetVerticalPaddingDp = value.toInt()) }
                }
            }

            // ---- Pinned apps ----
            item { SectionTitle("固定アプリ", foreground) }
            item {
                Text(
                    text = "アプリ一覧で長押ししても固定／解除できます。",
                    fontSize = 13.sp,
                    color = foreground.copy(alpha = 0.75f),
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            if (pinnedEntries.isEmpty()) {
                item {
                    Text(
                        text = "固定されたアプリはありません",
                        fontSize = 15.sp,
                        color = foreground.copy(alpha = 0.6f),
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            } else {
                items(pinnedEntries, key = { "pin:${it.key}" }) { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = entry.label,
                            fontSize = 16.sp,
                            color = foreground,
                            modifier = Modifier.weight(1f),
                        )
                        SmallAction("↑", foreground) { viewModel.movePinned(entry, -1) }
                        SmallAction("↓", foreground) { viewModel.movePinned(entry, +1) }
                        SmallAction("解除", foreground) { viewModel.removePinned(entry) }
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "固定アプリを追加",
                        fontSize = 16.sp,
                        color = foreground,
                        modifier = Modifier.weight(1f),
                    )
                    SmallAction(if (showAddPinned) "閉じる" else "選ぶ", foreground) {
                        showAddPinned = !showAddPinned
                    }
                }
            }
            if (showAddPinned) {
                if (addCandidates.isEmpty()) {
                    item {
                        Text(
                            text = "すべてのアプリが固定済みです",
                            fontSize = 14.sp,
                            color = foreground.copy(alpha = 0.6f),
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                } else {
                    items(addCandidates, key = { "add:${it.key}" }) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.togglePinned(entry) }
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = entry.label,
                                fontSize = 15.sp,
                                color = foreground,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "＋ 固定",
                                fontSize = 13.sp,
                                color = foreground.copy(alpha = 0.75f),
                            )
                        }
                    }
                }
            }
            item {
                SliderRow(
                    label = "固定アプリの文字サイズ",
                    value = settings.pinnedTextSizeSp,
                    valueRange = 12f..28f,
                    valueText = { "${it.toInt()}sp" },
                    foreground = foreground,
                ) { value ->
                    viewModel.updateSettings { it.copy(pinnedTextSizeSp = value) }
                }
            }
            item {
                SliderRow(
                    label = "固定アプリの行間",
                    value = settings.pinnedRowSpacingDp.toFloat(),
                    valueRange = 0f..16f,
                    valueText = { "${it.toInt()}dp" },
                    foreground = foreground,
                ) { value ->
                    viewModel.updateSettings { it.copy(pinnedRowSpacingDp = value.toInt()) }
                }
            }
            item {
                Text(
                    text = "アプリ一覧画面を開く",
                    fontSize = 16.sp,
                    color = foreground,
                    modifier = Modifier
                        .clickable { onOpenAppList() }
                        .padding(vertical = 8.dp),
                )
            }

            // ---- App list ----
            item { SectionTitle("アプリ一覧", foreground) }
            item {
                SwitchRow("アイコンを表示", settings.showAppIcons, foreground) { checked ->
                    viewModel.updateSettings { it.copy(showAppIcons = checked) }
                }
            }
            item {
                SliderRow(
                    label = "一覧の文字サイズ",
                    value = settings.appListTextSizeSp,
                    valueRange = 14f..28f,
                    valueText = { "${it.toInt()}sp" },
                    foreground = foreground,
                ) { value ->
                    viewModel.updateSettings { it.copy(appListTextSizeSp = value) }
                }
            }
            item {
                SliderRow(
                    label = "一覧の行の上下余白",
                    value = settings.appListRowPaddingDp.toFloat(),
                    valueRange = 4f..24f,
                    valueText = { "${it.toInt()}dp" },
                    foreground = foreground,
                ) { value ->
                    viewModel.updateSettings { it.copy(appListRowPaddingDp = value.toInt()) }
                }
            }
            item {
                SliderRow(
                    label = "暗幕の不透明度",
                    value = settings.scrimAlpha,
                    valueRange = 0f..1f,
                    valueText = { "${(it * 100).toInt()}%" },
                    foreground = foreground,
                ) { value ->
                    viewModel.updateSettings { it.copy(scrimAlpha = value) }
                }
            }
            item {
                Text(
                    text = "非表示アプリ（${hiddenEntries.size}件）",
                    fontSize = 16.sp,
                    color = foreground,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                )
            }
            if (hiddenEntries.isEmpty()) {
                item {
                    Text(
                        text = "非表示にしたアプリはありません",
                        fontSize = 14.sp,
                        color = foreground.copy(alpha = 0.6f),
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            } else {
                items(hiddenEntries, key = { "hidden:${it.key}" }) { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = entry.label,
                            fontSize = 15.sp,
                            color = foreground.copy(alpha = 0.55f),
                            modifier = Modifier.weight(1f),
                        )
                        SmallAction("再表示", foreground) { viewModel.toggleHidden(entry) }
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "全アプリから非表示を選ぶ",
                        fontSize = 16.sp,
                        color = foreground,
                        modifier = Modifier.weight(1f),
                    )
                    SmallAction(if (showAllApps) "閉じる" else "選ぶ", foreground) {
                        showAllApps = !showAllApps
                    }
                }
            }
            if (showAllApps) {
                item {
                    Text(
                        text = "タップすると表示／非表示が切り替わります。" +
                            "非表示のアプリは一覧に出ません（固定アプリは除く）。",
                        fontSize = 13.sp,
                        color = foreground.copy(alpha = 0.75f),
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                items(allApps, key = { "all:${it.key}" }) { entry ->
                    val hidden = entry.key in settings.hiddenApps
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.toggleHidden(entry) }
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = entry.label,
                            fontSize = 15.sp,
                            color = if (hidden) {
                                foreground.copy(alpha = 0.45f)
                            } else {
                                foreground
                            },
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (hidden) "非表示中" else "表示中",
                            fontSize = 13.sp,
                            color = foreground.copy(alpha = 0.75f),
                        )
                    }
                }
            }

            // ---- Appearance ----
            item { SectionTitle("見た目", foreground) }
            item {
                Column(Modifier.padding(vertical = 4.dp)) {
                    Text("テキスト色", fontSize = 16.sp, color = foreground)
                    ChoiceRow(
                        options = TextColorModes.map { mode ->
                            textColorModeLabel(mode) to (settings.textColorMode == mode)
                        },
                        foreground = foreground,
                        onSelect = { index ->
                            val mode = TextColorModes[index]
                            viewModel.updateSettings { it.copy(textColorMode = mode) }
                        },
                    )
                }
            }
            item {
                SliderRow(
                    label = "ドロップシャドウの強さ",
                    value = settings.shadowStrength,
                    valueRange = 0f..1f,
                    valueText = { "${(it * 100).toInt()}%" },
                    foreground = foreground,
                ) { value ->
                    viewModel.updateSettings { it.copy(shadowStrength = value) }
                }
            }
            item {
                SwitchRow("ステータスバーを隠す", settings.hideStatusBar, foreground) { checked ->
                    viewModel.updateSettings { it.copy(hideStatusBar = checked) }
                }
            }

            // ---- Behaviour ----
            item { SectionTitle("操作", foreground) }
            item {
                SwitchRow("タイプ・トゥ・サーチ", settings.typeToSearch, foreground) { checked ->
                    viewModel.updateSettings { it.copy(typeToSearch = checked) }
                }
            }
            item {
                SwitchRow(
                    "一致が1件だけなら自動で起動",
                    settings.autoLaunchSingleMatch,
                    foreground,
                ) { checked ->
                    viewModel.updateSettings { it.copy(autoLaunchSingleMatch = checked) }
                }
            }
            item {
                SwitchRow("Appsボタンを表示", settings.showAppsButton, foreground) { checked ->
                    viewModel.updateSettings { it.copy(showAppsButton = checked) }
                }
            }

            // ---- Other ----
            item { SectionTitle("その他", foreground) }
            item {
                Text(
                    text = "ホームアプリの設定を開く",
                    fontSize = 16.sp,
                    color = foreground,
                    modifier = Modifier
                        .clickable {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_HOME_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        }
                        .padding(vertical = 8.dp),
                )
            }
            item {
                Text(
                    text = if (confirmReset) {
                        "本当に初期化しますか？（もう一度タップ）"
                    } else {
                        "設定を初期状態に戻す"
                    },
                    fontSize = 16.sp,
                    color = foreground,
                    modifier = Modifier
                        .clickable {
                            if (confirmReset) {
                                previewClockSize = null
                                previewPadding = null
                                viewModel.resetSettings()
                                confirmReset = false
                            } else {
                                confirmReset = true
                            }
                        }
                        .padding(vertical = 8.dp),
                )
            }
            item {
                Text(
                    text = "Escキーまたは戻るキーでトップ画面に戻ります。",
                    fontSize = 12.sp,
                    color = foreground.copy(alpha = 0.55f),
                    modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
                )
            }
        }
    }
}

/** Live rendering of the built-in widget block over a wallpaper-like backdrop. */
@Composable
private fun WidgetPreview(
    settings: LauncherSettings,
    now: LocalDateTime,
    batteryPercent: Int,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 128.dp)
            .background(settings.previewBackdropColor())
            .padding(horizontal = 8.dp),
        contentAlignment = when (settings.widgetPosition) {
            WidgetPosition.TOP_START -> Alignment.TopStart
            WidgetPosition.TOP_CENTER -> Alignment.TopCenter
            WidgetPosition.BOTTOM_START -> Alignment.BottomStart
        },
    ) {
        BuiltInWidget(
            settings = settings,
            now = now,
            batteryPercent = batteryPercent,
            foreground = settings.foregroundColor(),
            shadow = settings.textShadow(),
        )
    }
}

private fun widgetPositionLabel(position: WidgetPosition): String = when (position) {
    WidgetPosition.TOP_START -> "上左"
    WidgetPosition.TOP_CENTER -> "上中央"
    WidgetPosition.BOTTOM_START -> "下左"
}

private fun textColorModeLabel(mode: TextColorMode): String = when (mode) {
    TextColorMode.WHITE -> "白"
    TextColorMode.BLACK -> "黒"
}

@Composable
private fun SectionTitle(text: String, foreground: Color) {
    Text(
        text = text,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        color = foreground.copy(alpha = 0.75f),
        modifier = Modifier.padding(top = 18.dp, bottom = 8.dp),
    )
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    foreground: Color,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 16.sp,
            color = foreground,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * Slider that keeps the thumb local while dragging and persists only on release
 * ([onValueChangeFinished]), so a drag does not rewrite DataStore on every tick.
 * [onValueChange] receives the transient value for live previews (null-able
 * callers ignore it).
 */
@Composable
private fun SliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: (Float) -> String,
    foreground: Color,
    onValueChange: ((Float) -> Unit)? = null,
    onValueChangeFinished: (Float) -> Unit,
) {
    var local by remember(value) { mutableFloatStateOf(value) }
    // D-pad ←/→ on the focused slider only reports onValueChange, so persist
    // after the keys stop moving instead of waiting for onValueChangeFinished.
    LaunchedEffect(local) {
        if (local != value) {
            delay(200)
            onValueChangeFinished(local)
        }
    }
    Column(Modifier.padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                fontSize = 16.sp,
                color = foreground,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueText(local),
                fontSize = 14.sp,
                color = foreground.copy(alpha = 0.75f),
            )
        }
        Slider(
            value = local,
            onValueChange = {
                local = it
                onValueChange?.invoke(it)
            },
            onValueChangeFinished = { onValueChangeFinished(local) },
            valueRange = valueRange,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Horizontal radio-style choices (● = selected). */
@Composable
private fun ChoiceRow(
    options: List<Pair<String, Boolean>>,
    foreground: Color,
    onSelect: (Int) -> Unit,
) {
    Row(Modifier.padding(top = 6.dp)) {
        options.forEachIndexed { index, (label, selected) ->
            Text(
                text = "${if (selected) "●" else "○"} $label",
                fontSize = 15.sp,
                color = foreground,
                modifier = Modifier
                    .clickable { onSelect(index) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun SmallAction(text: String, foreground: Color, onClick: () -> Unit) {
    Text(
        text = text,
        fontSize = 14.sp,
        color = foreground,
        modifier = Modifier
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 6.dp),
    )
}
