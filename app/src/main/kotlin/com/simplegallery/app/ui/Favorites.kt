package com.simplegallery.app.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import com.simplegallery.app.data.Media

/**
 * Returns a function that marks items as favorites (or unmarks them) in MediaStore.
 *
 * Android shows a confirmation for each change unless the app has "Media management" access
 * (see [canSkipMediaConfirmations]); either way the gallery refreshes itself through its
 * MediaStore change observer once the flag is written.
 */
@Composable
fun rememberFavoriteSetter(): (items: List<Media>, favorite: Boolean) -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { }
    return { items, favorite ->
        val targets = items.filter { it.isFavorite != favorite }
        if (targets.isNotEmpty()) {
            val request = MediaStore.createFavoriteRequest(context.contentResolver, targets.map { it.uri }, favorite)
            launcher.launch(IntentSenderRequest.Builder(request.intentSender).build())
        }
    }
}

/**
 * True when Android will apply favorite and trash changes without asking each time.
 * Before Android 12 there is no such setting, so this is always false there.
 */
fun canSkipMediaConfirmations(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && MediaStore.canManageMedia(context)

/** Opens the "Media management apps" setting for this app (Android 12+ only). */
fun openMediaManagementSettings(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    context.startActivity(
        Intent(Settings.ACTION_REQUEST_MANAGE_MEDIA, "package:${context.packageName}".toUri()),
    )
}
