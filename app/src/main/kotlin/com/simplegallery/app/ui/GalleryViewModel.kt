package com.simplegallery.app.ui

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.net.Uri
import com.simplegallery.app.data.Album
import com.simplegallery.app.data.Importer
import com.simplegallery.app.data.Media
import com.simplegallery.app.data.MediaRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Home : Screen
    data class AlbumDetail(val bucketId: Long, val name: String) : Screen

    /** Full-screen viewer over the whole library ([bucketId] null) or one album. */
    data class Viewer(val bucketId: Long?, val startId: Long) : Screen

    data object Trash : Screen
}

enum class HomeTab { PHOTOS, ALBUMS }

class GalleryViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = MediaRepository(app)
    private val importer = Importer(app)
    private val prefs = app.getSharedPreferences("gallery", Context.MODE_PRIVATE)

    private val _media = MutableStateFlow<List<Media>?>(null)

    /** Null until the first load finishes. */
    val media: StateFlow<List<Media>?> = _media.asStateFlow()

    private val _trash = MutableStateFlow<List<Media>?>(null)

    /** Items in the system trash, newest first. Null until first loaded. */
    val trash: StateFlow<List<Media>?> = _trash.asStateFlow()

    /** Non-null while an import runs: the number of files being copied. */
    var importing by mutableStateOf<Int?>(null)
        private set

    val albums: StateFlow<List<Album>> = _media
        .map { MediaRepository.buildAlbums(it.orEmpty()) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val backStack = mutableStateListOf<Screen>(Screen.Home)
    var homeTab by mutableStateOf(HomeTab.PHOTOS)
        private set

    /** Ids of the items picked in a grid. Non-empty means the grid is in selection mode. */
    var selection by mutableStateOf<Set<Long>>(emptySet())
        private set

    var columns by mutableIntStateOf(prefs.getInt(KEY_COLUMNS, DEFAULT_COLUMNS))
        private set

    private var loadJob: Job? = null
    private var observing = false

    /** Call whenever read access is (re)confirmed: loads media and starts watching for changes. */
    @OptIn(FlowPreview::class)
    fun onAccessAvailable() {
        refresh()
        if (!observing) {
            observing = true
            viewModelScope.launch {
                repository.changes().debounce(CHANGE_DEBOUNCE_MS).collect { refresh() }
            }
        }
    }

    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val (loaded, trashed) = try {
                repository.loadAll() to repository.loadAll(trashed = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Could not read MediaStore", e)
                if (_media.value == null) _media.value = emptyList()
                if (_trash.value == null) _trash.value = emptyList()
                return@launch
            }
            _media.value = loaded
            _trash.value = trashed.sortedByDescending { it.expiresMillis }
            // Drop selected items that no longer exist (deleted, restored, or changed by another app).
            if (selection.isNotEmpty()) {
                val present = HashSet<Long>()
                val onTrashScreen = backStack.last() == Screen.Trash
                (if (onTrashScreen) trashed else loaded).mapTo(present) { it.id }
                selection = selection.filterTo(HashSet()) { it in present }
            }
        }
    }

    /** Copies [uris] into the gallery's "Imported" album; [onDone] gets how many succeeded. */
    fun import(uris: List<Uri>, onDone: (imported: Int, total: Int) -> Unit) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            importing = uris.size
            val count = try {
                importer.import(uris)
            } finally {
                importing = null
            }
            onDone(count, uris.size)
            refresh()
        }
    }

    fun setSelected(ids: Collection<Long>, selected: Boolean) {
        selection = if (selected) selection + ids else selection - ids.toSet()
    }

    fun clearSelection() {
        selection = emptySet()
    }

    fun selectTab(tab: HomeTab) {
        clearSelection()
        homeTab = tab
    }

    fun cycleColumns() {
        columns = if (columns >= MAX_COLUMNS) MIN_COLUMNS else columns + 1
        prefs.edit().putInt(KEY_COLUMNS, columns).apply()
    }

    fun open(screen: Screen) {
        clearSelection()
        backStack.add(screen)
    }

    /** Returns false when there was nothing to go back to. */
    fun back(): Boolean {
        if (selection.isNotEmpty()) {
            clearSelection()
            return true
        }
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
            return true
        }
        if (homeTab != HomeTab.PHOTOS) {
            homeTab = HomeTab.PHOTOS
            return true
        }
        return false
    }

    private companion object {
        const val TAG = "Gallery"
        const val KEY_COLUMNS = "columns"
        const val DEFAULT_COLUMNS = 4
        const val MIN_COLUMNS = 2
        const val MAX_COLUMNS = 6
        const val CHANGE_DEBOUNCE_MS = 400L
    }
}
