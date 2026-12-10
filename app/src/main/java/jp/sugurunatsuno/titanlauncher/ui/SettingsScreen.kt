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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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

/**
 * Settings screen (SPEC Phase 2). Opened by long-pressing empty space on the
 * top screen, or from the app list. Every change is written to DataStore
 * immediately — there is no save button.
 */
@Composable
fun SettingsScreen(
    viewModel: LauncherViewModel,
    settings: LauncherSettings,
    allApps: List<AppEntry>,
    onClose: () -> Unit,
    onOpenAppList: () -> Unit,
) {
    val context = LocalContext.current
    val foreground = settings.foregroundColor()
    val focusRequester = remember { FocusRequester() }
    var confirmReset by remember { mutableStateOf(false) }
    var manageVisibility by remember { mutableStateOf(false) }

    val pinnedEntries = remember(allApps, settings.pinnedApps) {
        AppSearch.resolvePinned(allApps, settings.pinnedApps)
    }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(settings.panelColor())
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                    onClose()
                    true
                } else {
                    false
                }
            },
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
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
                        options = listOf(
                            "上左" to (settings.widgetPosition == WidgetPosition.TOP_LEFT),
                            "上中央" to (settings.widgetPosition == WidgetPosition.TOP_CENTER),
                            "下" to (settings.widgetPosition == WidgetPosition.BOTTOM),
                        ),
                        foreground = foreground,
                        onSelect = { index ->
                            val position = WidgetPosition.entries[index]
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
                ) { value ->
                    viewModel.updateSettings { it.copy(widgetClockTextSizeSp = value) }
                }
            }
            item {
                SliderRow(
                    label = "上下の余白",
                    value = settings.widgetVerticalPaddingDp.toFloat(),
                    valueRange = 0f..32f,
                    valueText = { "${it.toInt()}dp" },
                    foreground = foreground,
                ) { value ->
                    viewModel.updateSettings { it.copy(widgetVerticalPaddingDp = value.toInt()) }
                }
            }

            // ---- Pinned apps ----
            item { SectionTitle("固定アプリ", foreground) }
            item {
                Text(
                    text = "アプリ一覧で長押しすると固定／解除できます。" +
                        "並び替えはここで行えます。",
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
                Text(
                    text = "アプリ一覧から選ぶ",
                    fontSize = 16.sp,
                    color = foreground,
                    modifier = Modifier
                        .clickable { onOpenAppList() }
                        .padding(vertical = 8.dp),
                )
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

            // ---- App list ----
            item { SectionTitle("アプリ一覧", foreground) }
            item {
                SwitchRow("アイコンを表示", settings.showAppIcons, foreground) { checked ->
                    viewModel.updateSettings { it.copy(showAppIcons = checked) }
                }
            }
            item {
                SliderRow(
                    label = "暗幕の不透明度",
                    value = settings.scrimOpacityPercent.toFloat(),
                    valueRange = 0f..100f,
                    valueText = { "${it.toInt()}%" },
                    foreground = foreground,
                ) { value ->
                    viewModel.updateSettings { it.copy(scrimOpacityPercent = value.toInt()) }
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
                        text = "非表示アプリの管理",
                        fontSize = 16.sp,
                        color = foreground,
                        modifier = Modifier.weight(1f),
                    )
                    SmallAction(if (manageVisibility) "閉じる" else "管理する", foreground) {
                        manageVisibility = !manageVisibility
                    }
                }
            }
            if (manageVisibility) {
                item {
                    Text(
                        text = "タップすると表示／非表示が切り替わります。" +
                            "非表示のアプリは一覧に出ません（固定アプリは除く）。",
                        fontSize = 13.sp,
                        color = foreground.copy(alpha = 0.75f),
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                items(allApps, key = { "hidden:${it.key}" }) { entry ->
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
                        options = listOf(
                            "白" to (settings.textColorMode == TextColorMode.WHITE),
                            "黒" to (settings.textColorMode == TextColorMode.BLACK),
                        ),
                        foreground = foreground,
                        onSelect = { index ->
                            val mode = TextColorMode.entries[index]
                            viewModel.updateSettings { it.copy(textColorMode = mode) }
                        },
                    )
                }
            }
            item {
                SliderRow(
                    label = "ドロップシャドウの強さ",
                    value = settings.shadowStrengthPercent.toFloat(),
                    valueRange = 0f..100f,
                    valueText = { "${it.toInt()}%" },
                    foreground = foreground,
                ) { value ->
                    viewModel.updateSettings { it.copy(shadowStrengthPercent = value.toInt()) }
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
 * Slider that only persists on release ([SliderRow] drags update local
 * state), so a drag does not rewrite DataStore on every tick.
 */
@Composable
private fun SliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: (Float) -> String,
    foreground: Color,
    onValueChangeFinished: (Float) -> Unit,
) {
    var local by remember(value) { mutableFloatStateOf(value) }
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
            onValueChange = { local = it },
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
