package jp.sugurunatsuno.titanlauncher.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import jp.sugurunatsuno.titanlauncher.data.AppEntry
import jp.sugurunatsuno.titanlauncher.data.AppSearch
import jp.sugurunatsuno.titanlauncher.data.LauncherSettings

/**
 * Vertical app list over a translucent scrim (SPEC Phase 1).
 *
 * Physical-keyboard first: type-to-search (the focused query field, or the
 * root only while the field is unfocused), ↑/↓ (with wrap-around) and
 * PgUp/PgDn/Home/End move the selection, Enter launches, Esc returns to the
 * top screen. Screen switches are instant — no animations anywhere.
 *
 * Long-pressing a row toggles its pinned state (SPEC Phase 2).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppListScreen(
    settings: LauncherSettings,
    allApps: List<AppEntry>,
    initialQuery: String,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onTogglePin: (AppEntry) -> Unit,
) {
    val foreground = settings.foregroundColor()
    val shadow = settings.textShadow()

    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var selectedIndex by remember { mutableIntStateOf(0) }

    val visible = remember(allApps, settings.hiddenApps) {
        AppSearch.visibleApps(allApps, settings.hiddenApps)
    }
    val filtered = remember(visible, query) { AppSearch.filter(visible, query) }
    val pinnedKeys = remember(settings.pinnedApps) { settings.pinnedApps.toSet() }

    LaunchedEffect(filtered.size) {
        selectedIndex = selectedIndex.coerceIn(0, (filtered.size - 1).coerceAtLeast(0))
    }

    // Keep the keyboard selection on screen (instant jump, no animation).
    val listState = rememberLazyListState()
    LaunchedEffect(selectedIndex, filtered.size) {
        if (filtered.isNotEmpty() &&
            listState.layoutInfo.visibleItemsInfo.none { it.index == selectedIndex }
        ) {
            listState.scrollToItem(selectedIndex)
        }
    }

    // Optional: launch immediately when the search narrows to exactly one app.
    var lastAutoLaunchedQuery by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(filtered, query) {
        if (settings.autoLaunchSingleMatch &&
            settings.typeToSearch &&
            query.isNotBlank() &&
            filtered.size == 1 &&
            lastAutoLaunchedQuery != query
        ) {
            lastAutoLaunchedQuery = query
            onLaunchApp(filtered[0])
        }
    }

    val rootFocusRequester = remember { FocusRequester() }
    val fieldFocusRequester = remember { FocusRequester() }
    var textFieldFocused by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (settings.typeToSearch) fieldFocusRequester.requestFocus()
        else rootFocusRequester.requestFocus()
    }

    fun onNavigationKey(key: Key): Boolean {
        when (key) {
            Key.DirectionDown -> {
                if (filtered.isNotEmpty()) {
                    selectedIndex = (selectedIndex + 1) % filtered.size
                }
            }
            Key.DirectionUp -> {
                if (filtered.isNotEmpty()) {
                    selectedIndex = (selectedIndex - 1 + filtered.size) % filtered.size
                }
            }
            Key.PageDown -> {
                selectedIndex = (selectedIndex + 10)
                    .coerceAtMost((filtered.size - 1).coerceAtLeast(0))
            }
            Key.PageUp -> {
                selectedIndex = (selectedIndex - 10).coerceAtLeast(0)
            }
            Key.MoveHome -> selectedIndex = 0
            Key.MoveEnd -> {
                selectedIndex = (filtered.size - 1).coerceAtLeast(0)
            }
            Key.Enter, Key.NumPadEnter -> {
                filtered.getOrNull(selectedIndex)?.let(onLaunchApp)
            }
            Key.Escape -> onClose()
            else -> return false
        }
        return true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = settings.scrimOpacityPercent / 100f))
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (onNavigationKey(event.key)) return@onPreviewKeyEvent true
                // When the query field has focus it owns character/backspace
                // editing itself; the root path below is for the unfocused case
                // (type-to-search off, or focus moved away from the field).
                if (textFieldFocused) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Backspace -> {
                        if (query.isNotEmpty()) {
                            query = query.dropLast(1)
                            selectedIndex = 0
                        }
                        true
                    }
                    else -> {
                        if (!settings.typeToSearch) return@onPreviewKeyEvent true
                        val ch = event.utf16CodePoint
                        if (ch > 0 && !Character.isISOControl(ch)) {
                            query += ch.toChar()
                            selectedIndex = 0
                            true
                        } else {
                            false
                        }
                    }
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Focusable root for the typeToSearch=off path: navigation
                // keys work even though the field never takes input.
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(rootFocusRequester)
                        .focusable(),
                ) {
                    BasicTextField(
                        value = query,
                        onValueChange = { newValue ->
                            query = newValue
                            selectedIndex = 0
                        },
                        singleLine = true,
                        readOnly = !settings.typeToSearch,
                        textStyle = TextStyle(
                            color = foreground,
                            fontSize = 22.sp,
                            shadow = shadow,
                        ),
                        cursorBrush = SolidColor(foreground),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(fieldFocusRequester)
                            .onFocusChanged { textFieldFocused = it.isFocused }
                            .onPreviewKeyEvent { event ->
                                event.type == KeyEventType.KeyDown &&
                                    onNavigationKey(event.key)
                            },
                        decorationBox = { inner ->
                            Box(Modifier.fillMaxWidth()) {
                                if (query.isEmpty()) {
                                    Text(
                                        text = if (settings.typeToSearch) "検索…" else "アプリ一覧",
                                        color = foreground.copy(alpha = 0.55f),
                                        fontSize = 20.sp,
                                        style = TextStyle(shadow = shadow),
                                    )
                                }
                                inner()
                            }
                        },
                    )
                }
                Text(
                    text = "${filtered.size}件",
                    color = foreground.copy(alpha = 0.7f),
                    fontSize = 13.sp,
                    style = TextStyle(shadow = shadow),
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
                Text(
                    text = "設定",
                    color = foreground,
                    fontSize = 15.sp,
                    style = TextStyle(shadow = shadow),
                    modifier = Modifier
                        .clickable { onOpenSettings() }
                        .padding(8.dp),
                )
            }

            if (filtered.isEmpty()) {
                Text(
                    text = when {
                        allApps.isEmpty() -> "アプリを読み込んでいます…"
                        query.isBlank() -> "表示するアプリがありません"
                        else -> "「$query」に一致するアプリはありません"
                    },
                    color = foreground.copy(alpha = 0.75f),
                    fontSize = 15.sp,
                    style = TextStyle(shadow = shadow),
                    modifier = Modifier.padding(top = 16.dp),
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    itemsIndexed(filtered, key = { _, entry -> entry.key }) { index, entry ->
                        AppListRow(
                            entry = entry,
                            isSelected = index == selectedIndex,
                            isPinned = entry.key in pinnedKeys,
                            showIcon = settings.showAppIcons,
                            foreground = foreground,
                            shadow = shadow,
                            onClick = { onLaunchApp(entry) },
                            onLongClick = { onTogglePin(entry) },
                        )
                    }
                }
            }

            Text(
                text = if (settings.typeToSearch) {
                    "↑↓ 選択 ・ Enter 起動 ・ Esc トップへ ・ 長押しでピン留め"
                } else {
                    "↑↓ 選択 ・ Enter 起動 ・ Esc トップへ ・ 長押しでピン留め"
                },
                color = foreground.copy(alpha = 0.55f),
                fontSize = 11.sp,
                style = TextStyle(shadow = shadow),
                modifier = Modifier.padding(vertical = 6.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppListRow(
    entry: AppEntry,
    isSelected: Boolean,
    isPinned: Boolean,
    showIcon: Boolean,
    foreground: Color,
    shadow: androidx.compose.ui.graphics.Shadow,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isSelected) foreground.copy(alpha = 0.18f) else Color.Transparent,
            )
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showIcon) {
            val icon = rememberAppIcon(entry)
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.width(10.dp))
            }
        }
        Text(
            text = if (isPinned) "★ ${entry.label}" else entry.label,
            color = foreground,
            fontSize = 17.sp,
            style = TextStyle(shadow = shadow),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
private fun rememberAppIcon(entry: AppEntry): androidx.compose.ui.graphics.ImageBitmap? {
    val context = LocalContext.current
    return remember(entry.key) {
        try {
            context.packageManager
                .getActivityIcon(entry.componentName)
                .toBitmap(96, 96)
                .asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
}
