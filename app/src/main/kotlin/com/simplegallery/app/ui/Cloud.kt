package com.simplegallery.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddToDrive
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.net.toUri
import com.simplegallery.app.data.Media

/**
 * Cloud services the gallery hands media to. Uploads go through each service's own app
 * (its "Upload to Photos" / "Save to Drive" / "Upload to OneDrive" share screen), so the
 * gallery never sees account credentials and needs no API keys.
 */
enum class CloudService(val label: String, val packageName: String, val icon: ImageVector) {
    GOOGLE_PHOTOS("Google Photos", "com.google.android.apps.photos", Icons.Outlined.Photo),
    GOOGLE_DRIVE("Google Drive", "com.google.android.apps.docs", Icons.Outlined.AddToDrive),
    ONEDRIVE("OneDrive", "com.microsoft.skydrive", Icons.Outlined.Cloud),
}

/** Sends [items] to [service]'s app; if it is not installed, opens its Play Store page instead. */
fun uploadTo(context: Context, service: CloudService, items: List<Media>) {
    if (items.isEmpty()) return
    val intent = buildShareIntent(items).setPackage(service.packageName)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "Install ${service.label} to upload there", Toast.LENGTH_LONG).show()
        val store = Intent(Intent.ACTION_VIEW, "market://details?id=${service.packageName}".toUri())
        try {
            context.startActivity(store)
        } catch (_: ActivityNotFoundException) {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=${service.packageName}".toUri()),
            )
        }
    }
}

/** Dropdown listing the cloud services; anchor it next to an "Upload" button. */
@Composable
fun CloudUploadMenu(expanded: Boolean, onDismiss: () -> Unit, onPick: (CloudService) -> Unit) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        CloudService.entries.forEach { service ->
            DropdownMenuItem(
                text = { Text("Upload to ${service.label}") },
                leadingIcon = { Icon(service.icon, contentDescription = null) },
                onClick = {
                    onDismiss()
                    onPick(service)
                },
            )
        }
    }
}
