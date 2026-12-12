package jp.sugurunatsuno.titanlauncher.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.LauncherApps
import android.os.UserManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import jp.sugurunatsuno.titanlauncher.data.AppEntry
import jp.sugurunatsuno.titanlauncher.data.AppIconCache
import jp.sugurunatsuno.titanlauncher.data.AppSearch
import jp.sugurunatsuno.titanlauncher.data.LauncherSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Vertical app list over a translucent scrim (SPEC Phase 1).
 *
 * Physical-keyboard first: type-to-search (the focused query field, or the
 * root only while the field is unfocused), ↑/↓ (with wrap-around) and
 * PgUp/PgDn/Home/End move the selection, Enter launches, Esc returns to the
 * home screen. Screen switches are instant — no animations anywhere.
 *
 * The query and the selection index live in [LauncherViewModel]; this screen
 * only renders them and forwards edits. Long-pressing a row opens the
 * pin/unpin, hide and app-info menu (SPEC Phase 2).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppListScreen(
    settings: LauncherSettings,
    allApps: List<AppEntry>,
    query: String,
    selectedIndex: Int,
    onQueryChange: (String) -> Unit,
    onSelectIndex: (index: Int, itemCount: Int) -> Unit,
    onMoveSelection: (delta: Int, itemCount: Int) -> Unit,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onTogglePin: (AppEntry) -> Unit,
    onHideApp: (AppEntry) -> Unit,
    onShowAppInfo: (AppEntry) -> Unit,
) {
    val foreground = settings.foregroundColor()
    val shadow = settings.textShadow()

    val visible = remember(allApps, settings.hiddenApps) {
        AppSearch.visibleApps(allApps, settings.hiddenApps)
    }
    val filtered = remember(visible, query) { AppSearch.filter(visible, query) }
    val pinnedKeys = remember(settings.pinnedApps) { settings.pinnedApps.toSet() }

    // Hiding an app (or narrowing the query) shrinks the list under the cursor.
    LaunchedEffect(filtered.size) {
        onSelectIndex(selectedIndex, filtered.size)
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
        // Dropping out of "exactly one match" clears the guard so narrowing
        // back to one app launches again.
        lastAutoLaunchedQuery =
            KeyboardNavigation.nextAutoLaunchedQuery(lastAutoLaunchedQuery, filtered.size)
        if (KeyboardNavigation.shouldAutoLaunch(
                autoLaunchSingleMatch = settings.autoLaunchSingleMatch,
                typeToSearch = settings.typeToSearch,
                query = query,
                matchCount = filtered.size,
                lastAutoLaunchedQuery = lastAutoLaunchedQuery,
            )
        ) {
            lastAutoLaunchedQuery = query
            onLaunchApp(filtered[0])
        }
    }

    val rootFocusRequester = remember { FocusRequester() }
    val fieldFocusRequester = remember { FocusRequester() }
    var textFieldFocused by remember { mutableStateOf(false) }

    // Row whose long-press menu is open; the popup then owns the keyboard.
    var menuEntryKey by remember { mutableStateOf<String?>(null) }
    // Keys whose key-down this screen consumed. Their key-up is consumed too,
    // otherwise a lone key-up reaches the IME / system and repeats the action.
    val consumedKeyDowns = remember { mutableSetOf<Key>() }

    // Keep cursor at the end when entering via type-to-search from Home so the
    // second keystroke appends rather than prepending before the initial char.
    var textFieldValue by remember {
        mutableStateOf(TextFieldValue(text = query, selection = TextRange(query.length)))
    }
    if (textFieldValue.text != query) {
        textFieldValue = TextFieldValue(text = query, selection = TextRange(query.length))
    }

    // The search bar takes the keyboard as soon as the screen is shown.
    val windowInfo = LocalWindowInfo.current
    LaunchedEffect(windowInfo.isWindowFocused, settings.typeToSearch) {
        if (!windowInfo.isWindowFocused) return@LaunchedEffect
        if (settings.typeToSearch) fieldFocusRequester.requestFocus()
        else rootFocusRequester.requestFocus()
    }

    val swipeDownThresholdPx = with(LocalDensity.current) { 48.dp.toPx() }
    val swipeDownToCloseConnection = remember(swipeDownThresholdPx, onClose) {
        var overscrollDown = 0f
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    overscrollDown += available.y
                    if (overscrollDown >= swipeDownThresholdPx) {
                        overscrollDown = 0f
                        onClose()
                    }
                } else if (consumed.y != 0f || available.y < 0f) {
                    overscrollDown = 0f
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                overscrollDown = 0f
                return Velocity.Zero
            }
        }
    }

    fun onNavigationKey(key: Key, imeComposing: Boolean): Boolean {
        when (key) {
            Key.DirectionDown -> onMoveSelection(1, filtered.size)
            Key.DirectionUp -> onMoveSelection(-1, filtered.size)
            Key.PageDown -> onSelectIndex(selectedIndex + 10, filtered.size)
            Key.PageUp -> onSelectIndex(selectedIndex - 10, filtered.size)
            Key.MoveHome -> onSelectIndex(0, filtered.size)
            Key.MoveEnd -> onSelectIndex(filtered.size - 1, filtered.size)
            Key.Enter, Key.NumPadEnter -> {
                if (!KeyboardNavigation.enterLaunchesApp(imeComposing)) return false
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
            .background(Color.Black.copy(alpha = settings.scrimAlpha))
            .nestedScroll(swipeDownToCloseConnection)
            .pointerInput(swipeDownThresholdPx, onClose) {
                var dragged = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragCancel = { dragged = 0f },
                    onDragEnd = {
                        if (dragged >= swipeDownThresholdPx) onClose()
                        dragged = 0f
                    },
                ) { change, dragAmount ->
                    if (dragAmount > 0f) {
                        dragged += dragAmount
                        if (dragged >= swipeDownThresholdPx) {
                            change.consume()
                            dragged = 0f
                            onClose()
                        }
                    } else {
                        dragged = 0f
                    }
                }
            }
            .onPreviewKeyEvent { event ->
                // While a row's menu popup is open it owns the keyboard: letting
                // Esc through here would close the screen instead of the menu.
                if (menuEntryKey != null) return@onPreviewKeyEvent false
                when (event.type) {
                    KeyEventType.KeyDown -> {
                        // An in-progress IME conversion owns Enter: it confirms
                        // the conversion instead of launching the selection.
                        val imeComposing = textFieldValue.composition != null
                        if (onNavigationKey(event.key, imeComposing)) {
                            consumedKeyDowns += event.key
                            true
                        } else if (textFieldFocused) {
                            // When the query field has focus it owns character/
                            // backspace editing itself; the path below is for the
                            // unfocused case (type-to-search off, or focus moved
                            // away from the field).
                            false
                        } else {
                            when (event.key) {
                                Key.Backspace -> {
                                    if (query.isNotEmpty()) onQueryChange(query.dropLast(1))
                                    true
                                }
                                else -> {
                                    if (!settings.typeToSearch) return@onPreviewKeyEvent false
                                    val ch = event.utf16CodePoint
                                    if (KeyboardNavigation.isQueryChar(
                                            codePoint = ch,
                                            ctrlPressed = event.isCtrlPressed,
                                            altPressed = event.isAltPressed,
                                            metaPressed = event.isMetaPressed,
                                        )
                                    ) {
                                        onQueryChange(query + ch.toChar())
                                        true
                                    } else {
                                        false
                                    }
                                }
                            }
                        }
                    }
                    KeyEventType.KeyUp -> consumedKeyDowns.remove(event.key)
                    else -> false
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .displayCutoutPadding()
                .imePadding()
                .padding(horizontal = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 10.dp),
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
                        value = textFieldValue,
                        onValueChange = { updated ->
                            textFieldValue = updated
                            if (updated.text != query) onQueryChange(updated.text)
                        },
                        singleLine = true,
                        readOnly = !settings.typeToSearch,
                        // Keep the hardware keyboard literal: no auto-correction
                        // substitutions, and the IME "Go" key launches directly.
                        keyboardOptions = KeyboardOptions(
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Go,
                        ),
                        keyboardActions = KeyboardActions(
                            onGo = {
                                filtered.getOrNull(selectedIndex)?.let(onLaunchApp)
                            },
                        ),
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
                                if (menuEntryKey != null) return@onPreviewKeyEvent false
                                when (event.type) {
                                    KeyEventType.KeyDown ->
                                        if (onNavigationKey(
                                                event.key,
                                                imeComposing = textFieldValue.composition != null,
                                            )
                                        ) {
                                            consumedKeyDowns += event.key
                                            true
                                        } else {
                                            false
                                        }
                                    KeyEventType.KeyUp -> consumedKeyDowns.remove(event.key)
                                    else -> false
                                }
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
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "戻る",
                    color = foreground,
                    fontSize = 15.sp,
                    style = TextStyle(shadow = shadow),
                    modifier = Modifier
                        .clickable { onClose() }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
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
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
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
                            textSizeSp = settings.appListTextSizeSp,
                            rowPaddingDp = settings.appListRowPaddingDp,
                            foreground = foreground,
                            shadow = shadow,
                            menuExpanded = menuEntryKey == entry.key,
                            onMenuExpandedChange = { expanded ->
                                menuEntryKey = if (expanded) entry.key else null
                            },
                            onClick = { onLaunchApp(entry) },
                            onTogglePin = { onTogglePin(entry) },
                            onHide = { onHideApp(entry) },
                            onShowAppInfo = { onShowAppInfo(entry) },
                        )
                    }
                }
            }

            Text(
                text = "↑↓ 選択 ・ Enter 起動 ・ 下スワイプ/戻るでホームへ ・ 長押しでメニュー",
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
    textSizeSp: Float,
    rowPaddingDp: Int,
    foreground: Color,
    shadow: Shadow,
    menuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onHide: () -> Unit,
    onShowAppInfo: () -> Unit,
) {
    val iconSize = (textSizeSp * 1.65f).coerceIn(28f, 44f).dp
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (isSelected) foreground.copy(alpha = 0.22f) else Color.Transparent,
                )
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                    onLongClick = { onMenuExpandedChange(true) },
                )
                .padding(horizontal = 10.dp, vertical = rowPaddingDp.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showIcon) {
                val icon = rememberAppIcon(entry)
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = null,
                        modifier = Modifier.size(iconSize),
                    )
                    Spacer(Modifier.width(12.dp))
                }
            }
            Text(
                text = if (isPinned) "★ ${entry.label}" else entry.label,
                color = foreground,
                fontSize = textSizeSp.sp,
                style = TextStyle(shadow = shadow),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { onMenuExpandedChange(false) },
            // Esc inside the popup closes the menu only; the screen's Esc
            // handling is reachable from the main window, not from here.
            modifier = Modifier.onPreviewKeyEvent { event ->
                when {
                    event.key != Key.Escape -> false
                    event.type == KeyEventType.KeyDown -> {
                        onMenuExpandedChange(false)
                        true
                    }
                    event.type == KeyEventType.KeyUp -> true
                    else -> false
                }
            },
        ) {
            DropdownMenuItem(
                text = { Text(if (isPinned) "ピン留め解除" else "ピン留め") },
                onClick = {
                    onMenuExpandedChange(false)
                    onTogglePin()
                },
            )
            DropdownMenuItem(
                text = { Text("非表示") },
                onClick = {
                    onMenuExpandedChange(false)
                    onHide()
                },
            )
            DropdownMenuItem(
                text = { Text("アプリ情報") },
                onClick = {
                    onMenuExpandedChange(false)
                    onShowAppInfo()
                },
            )
        }
    }
}

/**
 * Icon of [entry], decoded off the main thread the first time the row is shown.
 *
 * The Compose check cannot resolve `value`'s setter in this toolchain and
 * reports ProduceStateDoesNotAssignValue even though every branch assigns it,
 * hence the suppression.
 */
@SuppressLint("ProduceStateDoesNotAssignValue")
@Composable
private fun rememberAppIcon(entry: AppEntry): ImageBitmap? {
    val context = LocalContext.current
    val state by produceState(initialValue = AppIconCache.get(entry.key), entry.key) {
        val cached = AppIconCache.get(entry.key)
        if (cached != null) {
            value = cached
        } else {
            val decoded = withContext(Dispatchers.IO) { decodeAppIcon(context, entry) }
            if (decoded != null) {
                AppIconCache.put(entry.key, decoded)
                value = decoded
            }
        }
    }
    return state
}

private const val ICON_SIZE_PX = 96

/**
 * Decodes [entry]'s icon; call from a background dispatcher.
 *
 * [LauncherApps.getActivityList] resolves the activity inside the app's own
 * profile and `getBadgedIcon` applies the work-profile badge, which
 * [android.content.pm.PackageManager] (current profile only) cannot do — it
 * stays as the fallback for user handles that no longer resolve.
 */
private fun decodeAppIcon(context: Context, entry: AppEntry): ImageBitmap? {
    val user = context.getSystemService(UserManager::class.java)
        ?.getUserForSerialNumber(entry.userSerial.toLong())
    val activityInfo = if (user == null) {
        null
    } else {
        try {
            context.getSystemService(LauncherApps::class.java)
                ?.getActivityList(entry.packageName, user)
                ?.firstOrNull { it.componentName == entry.componentName }
        } catch (e: Exception) {
            null
        }
    }
    val drawable = activityInfo?.getBadgedIcon(0)
        ?: try {
            context.packageManager.getActivityIcon(entry.componentName)
        } catch (e: Exception) {
            null
        }
    return try {
        drawable?.toBitmap(ICON_SIZE_PX, ICON_SIZE_PX)?.asImageBitmap()
    } catch (e: Exception) {
        null
    }
}
