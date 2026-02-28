package com.example.audioplayer.ui

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.audioplayer.data.AudiusRepository
import com.example.audioplayer.data.AudiusTrack
import com.example.audioplayer.data.AudioScanner
import com.example.audioplayer.data.DownloadManager
import com.example.audioplayer.data.db.Song
import com.example.audioplayer.data.db.SongRepository
import com.example.audioplayer.model.AudioFile
import com.example.audioplayer.player.PlaybackService
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class PlayerState(
    val audioFiles: List<AudioFile> = emptyList(),
    val currentPlaying: AudioFile? = null,
    val isPlaying: Boolean = false,
    val currentPosition: Long = 0L,
    val duration: Long = 0L,
    val isSearching: Boolean = false,
    val searchResults: List<AudiusTrack> = emptyList()
)

class AudioViewModel(private val repository: SongRepository, private val context: Context) : ViewModel() {
    private val _uiState = MutableStateFlow(PlayerState())
    val uiState: StateFlow<PlayerState> = _uiState

    private var mediaControllerFuture: ListenableFuture<MediaController>? = null
    private val mediaController: MediaController?
        get() = if (mediaControllerFuture?.isDone == true) mediaControllerFuture?.get() else null

    private val audioScanner = AudioScanner(context)
    private val downloadManager = DownloadManager(context)
    private val audiusRepository = AudiusRepository()

    init {
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        mediaControllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        mediaControllerFuture?.addListener({
            setupPlayer()
        }, MoreExecutors.directExecutor())

        loadSongs()
        startProgressUpdater()
    }

    private fun loadSongs() {
        viewModelScope.launch {
            val songs = repository.getAllSongs().first()
            _uiState.value = _uiState.value.copy(audioFiles = songs.map { it.toAudioFile() })
        }
    }

    fun addAudioFile(uri: Uri) {
        viewModelScope.launch {
            audioScanner.fetchAudioFile(uri)?.let { newFile ->
                repository.insertSong(newFile.toSong())
                loadSongs()
            }
        }
    }

    fun deleteSong(audioFile: AudioFile) {
        viewModelScope.launch {
            repository.deleteSong(audioFile.toSong())
            loadSongs()
        }
    }

    fun addAudioFromUrl(url: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSearching = true)
            downloadManager.downloadAudio(url)?.let { uri ->
                addAudioFile(uri)
            }
            _uiState.value = _uiState.value.copy(isSearching = false)
        }
    }

    fun searchAudius(query: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSearching = true)
            val results = audiusRepository.searchTracks(query)
            _uiState.value = _uiState.value.copy(searchResults = results, isSearching = false)
        }
    }

    fun clearSearchResults() {
        _uiState.value = _uiState.value.copy(searchResults = emptyList())
    }

    fun downloadAndAddAudiusTrack(track: AudiusTrack) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSearching = true)
            val streamUrl = audiusRepository.getStreamUrl(track.id)
            val uri = downloadManager.downloadAudio(streamUrl, track.title)
            uri?.let {
                val baseAudio = audioScanner.fetchAudioFile(it)
                val newSong = Song(
                    uri = it.toString(),
                    name = track.title,
                    artist = track.user.name,
                    duration = baseAudio?.duration ?: (track.duration * 1000L),
                    albumArtUri = track.artwork?.large ?: track.artwork?.medium ?: track.artwork?.small ?: baseAudio?.albumArtUri.toString()
                )
                repository.insertSong(newSong)
                loadSongs()
            }
            _uiState.value = _uiState.value.copy(isSearching = false)
            clearSearchResults()
        }
    }

    private fun setupPlayer() {
        mediaController?.let { controller ->
            controller.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _uiState.value = _uiState.value.copy(isPlaying = isPlaying)
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    val currentFile = _uiState.value.audioFiles.find { it.uri.toString() == mediaItem?.mediaId }
                    _uiState.value = _uiState.value.copy(
                        currentPlaying = currentFile,
                        duration = controller.duration.coerceAtLeast(0L)
                    )
                }
            })
        }
    }

    private fun startProgressUpdater() {
        viewModelScope.launch {
            while (true) {
                mediaController?.let { controller ->
                    if (controller.isPlaying) {
                        _uiState.value = _uiState.value.copy(
                            currentPosition = controller.currentPosition,
                            duration = controller.duration.coerceAtLeast(0L)
                        )
                    }
                }
                delay(1000)
            }
        }
    }

    fun playAudio(audioFile: AudioFile) {
        mediaController?.let { controller ->
            val mediaItem = MediaItem.Builder()
                .setMediaId(audioFile.uri.toString())
                .setUri(audioFile.uri)
                .build()
            controller.setMediaItem(mediaItem)
            controller.prepare()
            controller.play()
        }
    }

    fun togglePlayPause() {
        mediaController?.let { controller ->
            if (controller.isPlaying) {
                controller.pause()
            } else {
                controller.play()
            }
        }
    }

    fun seekTo(position: Long) {
        mediaController?.seekTo(position)
    }

    override fun onCleared() {
        super.onCleared()
        mediaControllerFuture?.let {
            MediaController.releaseFuture(it)
        }
    }

    private fun AudioFile.toSong(): Song {
        return Song(
            uri = this.uri.toString(),
            name = this.name,
            artist = this.artist,
            duration = this.duration,
            albumArtUri = this.albumArtUri.toString()
        )
    }

    private fun Song.toAudioFile(): AudioFile {
        return AudioFile(
            id = this.uri.hashCode().toLong(),
            uri = this.uri.toUri(),
            name = this.name,
            artist = this.artist,
            duration = this.duration,
            albumArtUri = this.albumArtUri.toUri()
        )
    }
}
