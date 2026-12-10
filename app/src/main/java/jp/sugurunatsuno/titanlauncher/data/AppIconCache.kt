package jp.sugurunatsuno.titanlauncher.data

import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap

/**
 * Decoded launcher icons by [AppEntry.key], kept for the process lifetime so
 * scrolling and searching never decode the same icon twice.
 *
 * [AppRepository] evicts everything when a package change callback fires: an
 * updated or reinstalled app must not keep showing its old icon.
 */
object AppIconCache : LruCache<String, ImageBitmap>(64)
