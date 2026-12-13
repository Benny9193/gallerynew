package com.simplegallery.app

import android.app.Activity
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import android.net.Uri
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.simplegallery.app.ui.AlbumScreen
import com.simplegallery.app.ui.GalleryViewModel
import com.simplegallery.app.ui.HomeScreen
import com.simplegallery.app.ui.HomeTab
import com.simplegallery.app.data.Media
import com.simplegallery.app.data.inAlbum
import com.simplegallery.app.ui.SelectionActions
import com.simplegallery.app.ui.TrashScreen
import com.simplegallery.app.ui.canSkipMediaConfirmations
import com.simplegallery.app.ui.openMediaManagementSettings
import com.simplegallery.app.ui.rememberFavoriteSetter
import com.simplegallery.app.ui.uploadTo
import com.simplegallery.app.ui.shareMedia
import com.simplegallery.app.ui.MediaAccess
import com.simplegallery.app.ui.PermissionScreen
import com.simplegallery.app.ui.Screen
import com.simplegallery.app.ui.ViewerScreen
import com.simplegallery.app.ui.currentMediaAccess
import com.simplegallery.app.ui.mediaPermissions
import com.simplegallery.app.ui.theme.GalleryTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GalleryTheme {
                GalleryRoot()
            }
        }
    }
}

@Composable
private fun GalleryRoot(vm: GalleryViewModel = viewModel()) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(currentMediaAccess(context)) }
    var canSkipConfirmations by remember { mutableStateOf(canSkipMediaConfirmations(context)) }

    fun recheckAccess() {
        access = currentMediaAccess(context)
        canSkipConfirmations = canSkipMediaConfirmations(context)
        // Re-query even when access was already granted: with "selected photos" the
        // selection may have changed while we were away, and no change event is sent for that.
        if (access != MediaAccess.NONE) vm.onAccessAvailable()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { recheckAccess() }

    LifecycleResumeEffect(Unit) {
        recheckAccess()
        onPauseOrDispose { }
    }

    if (access == MediaAccess.NONE) {
        PermissionScreen(onRequest = { permissionLauncher.launch(mediaPermissions()) })
        return
    }

    val media by vm.media.collectAsStateWithLifecycle()
    val albums by vm.albums.collectAsStateWithLifecycle()

    // Grid scroll positions outlive the screens so going back lands where you were.
    val photosGridState = rememberLazyGridState()
    val albumsGridState = rememberLazyGridState()
    val albumGridStates = remember { mutableMapOf<Long, LazyGridState>() }

    BackHandler(enabled = vm.selection.isNotEmpty() || vm.backStack.size > 1 || vm.homeTab != HomeTab.PHOTOS) {
        vm.back()
    }

    val trashLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val n = vm.selection.size
            Toast.makeText(context, if (n == 1) "Moved to trash" else "Moved $n items to trash", Toast.LENGTH_SHORT).show()
            vm.clearSelection()
        }
    }

    fun startImport(uris: List<Uri>) {
        if (uris.isEmpty()) return
        Toast.makeText(context, "Importing ${uris.size} item${if (uris.size == 1) "" else "s"}…", Toast.LENGTH_SHORT).show()
        vm.import(uris) { ok, total ->
            val text = when {
                ok == total -> "Imported $ok to the \"Imported\" album"
                ok == 0 -> "Import failed"
                else -> "Imported $ok of $total; the rest could not be read"
            }
            Toast.makeText(context, text, Toast.LENGTH_LONG).show()
        }
    }

    // The system photo picker includes Google Photos cloud items when the Photos app is set
    // up as the phone's cloud media provider; the document picker lists Drive and OneDrive
    // (and any other storage app) once those apps are installed and signed in.
    val photosPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(),
    ) { startImport(it) }
    val filesPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { startImport(it) }

    val setFavorite = rememberFavoriteSetter()

    /** Selection callbacks for a grid showing [visible] (the whole library, or one album). */
    fun selectionFor(visible: List<Media>) = SelectionActions(
        selection = vm.selection,
        onChange = vm::setSelected,
        onClear = vm::clearSelection,
        onSelectAll = { vm.setSelected(visible.map { it.id }, true) },
        onShare = { shareMedia(context, visible.filter { it.id in vm.selection }) },
        onUpload = { service -> uploadTo(context, service, visible.filter { it.id in vm.selection }) },
        allFavorite = visible.filter { it.id in vm.selection }.let { s -> s.isNotEmpty() && s.all { it.isFavorite } },
        onFavorite = {
            val chosen = visible.filter { it.id in vm.selection }
            setFavorite(chosen, !chosen.all { it.isFavorite })
        },
        onDelete = {
            val uris = visible.filter { it.id in vm.selection }.map { it.uri }
            if (uris.isNotEmpty()) {
                val request = MediaStore.createTrashRequest(context.contentResolver, uris, true)
                trashLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
            }
        },
    )

    when (val screen = vm.backStack.last()) {
        Screen.Home -> HomeScreen(
            tab = vm.homeTab,
            onTabChange = vm::selectTab,
            media = media,
            albums = albums,
            columns = vm.columns,
            onCycleColumns = vm::cycleColumns,
            partialAccess = access == MediaAccess.PARTIAL,
            onManageAccess = { permissionLauncher.launch(mediaPermissions()) },
            photosGridState = photosGridState,
            albumsGridState = albumsGridState,
            onOpenMedia = { vm.open(Screen.Viewer(bucketId = null, startId = it.id)) },
            onOpenAlbum = { vm.open(Screen.AlbumDetail(it.bucketId, it.name)) },
            selection = selectionFor(media.orEmpty()),
            onOpenTrash = { vm.open(Screen.Trash) },
            onImportFromPhotos = {
                photosPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            },
            onImportFromFiles = { filesPicker.launch(arrayOf("image/*", "video/*")) },
            onSkipConfirmations = if (canSkipConfirmations || android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) {
                null
            } else {
                { openMediaManagementSettings(context) }
            },
        )

        is Screen.AlbumDetail -> {
            val items = remember(media, screen.bucketId) {
                media.orEmpty().inAlbum(screen.bucketId)
            }
            AlbumScreen(
                name = screen.name,
                items = items,
                columns = vm.columns,
                gridState = albumGridStates.getOrPut(screen.bucketId) { LazyGridState() },
                onCycleColumns = vm::cycleColumns,
                onBack = { vm.back() },
                onOpenMedia = { vm.open(Screen.Viewer(bucketId = screen.bucketId, startId = it.id)) },
                selection = selectionFor(items),
            )
        }

        Screen.Trash -> {
            val trash by vm.trash.collectAsStateWithLifecycle()
            TrashScreen(
                items = trash,
                columns = vm.columns,
                selection = vm.selection,
                onSelectionChange = vm::setSelected,
                onClearSelection = vm::clearSelection,
                onBack = { vm.back() },
            )
        }

        is Screen.Viewer -> ViewerScreen(
            allMedia = media.orEmpty(),
            bucketId = screen.bucketId,
            startId = screen.startId,
            onBack = { vm.back() },
        )
    }
}
