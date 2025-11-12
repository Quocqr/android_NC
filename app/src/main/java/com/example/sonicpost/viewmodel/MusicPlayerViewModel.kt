package com.example.sonicpost.viewmodel

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.sonicpost.data.Repository.ArtistRepository // Import Repository
import com.example.sonicpost.data.model.Song
import com.example.sonicpost.service.MusicService
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MusicPlayerViewModel : ViewModel() {
    private var mediaController: MediaController? = null
    private val TAG = "MusicPlayerViewModel"

    // Thêm Repository (Giả định khởi tạo trực tiếp, thay bằng DI nếu có)
    private val artistRepository = ArtistRepository()

    // --- STATE FLOWS ---

    // Trạng thái Play/Pause
    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    // Metadata bài hát hiện tại (Title, Artist, Artwork...)
    private val _currentSong = MutableStateFlow<MediaMetadata?>(null)
    val currentSong: StateFlow<MediaMetadata?> = _currentSong.asStateFlow()

    //  ID bài hát hiện tại (Dùng để so sánh trong Adapter)
    private val _currentMediaId = MutableStateFlow<String?>(null)
    val currentMediaId: StateFlow<String?> = _currentMediaId.asStateFlow()

    // Tiến trình hiện tại (ms)
    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    // Tổng thời lượng (ms)
    private val _totalDuration = MutableStateFlow(0L)
    val totalDuration: StateFlow<Long> = _totalDuration.asStateFlow()

    // Tốc độ phát
    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    // Chế độ lặp lại và phát ngẫu nhiên
    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode: StateFlow<Int> = _repeatMode.asStateFlow()
    private val _isShuffleModeEnabled = MutableStateFlow(false)
    val isShuffleModeEnabled: StateFlow<Boolean> = _isShuffleModeEnabled.asStateFlow()

    // Tên tác giả hiện tại
    private val _currentArtistName = MutableStateFlow("Unknown Artist")
    val currentArtistName: StateFlow<String> = _currentArtistName.asStateFlow()

    // Job cập nhật tiến trình
    private var positionUpdateJob: Job? = null

    // --- PLAYER LISTENER ---
    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
            if (isPlaying) startPositionUpdates() else stopPositionUpdates()
        }

        //  Bắt sự kiện chuyển bài để cập nhật ID và Metadata
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            _currentMediaId.value = mediaItem?.mediaId
            _currentSong.value = mediaItem?.mediaMetadata
            mediaItem?.mediaMetadata?.artist?.let { artistId ->
                fetchArtistName(artistId.toString()) // Gọi hàm fetch tên tác giả
            } ?: run {
                _currentArtistName.value = "Unknown Artist"
            }
            updateDuration()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            updateDuration() // Cập nhật duration khi state thay đổi (VD: READY)
            when (playbackState) {
                Player.STATE_IDLE -> {
                    // Chỉ reset nếu thực sự dừng (không phải do lỗi tạm thời)
                    if (!isPlaying.value) resetState()
                }
                Player.STATE_ENDED -> {
                    // Khi kết thúc danh sách phát
                    if (!isPlaying.value) resetState()
                }
                Player.STATE_READY -> {
                    // Đồng bộ lại trạng thái nếu cần thiết
                    if (_currentMediaId.value == null) {
                        _currentMediaId.value = mediaController?.currentMediaItem?.mediaId
                        _currentSong.value = mediaController?.mediaMetadata
                        // Fetch tên tác giả khi đồng bộ trạng thái ban đầu
                        mediaController?.mediaMetadata?.artist?.let { artistId ->
                            fetchArtistName(artistId.toString())
                        }
                    }
                }
            }
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            // Cập nhật metadata nếu nó thay đổi giữa chừng (ví dụ: load thêm ảnh bìa chất lượng cao)
            _currentSong.value = mediaMetadata
            mediaMetadata.artist?.let { artistId ->
                fetchArtistName(artistId.toString()) // Gọi hàm fetch tên tác giả
            } ?: run {
                _currentArtistName.value = "Unknown Artist"
            }
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            _playbackSpeed.value = playbackParameters.speed
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _repeatMode.value = repeatMode
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _isShuffleModeEnabled.value = shuffleModeEnabled
        }
    }

    private fun updateDuration() {
        _totalDuration.value = mediaController?.duration?.takeIf { it > 0 } ?: 0L
    }

    private fun resetState() {
        _currentSong.value = null
        _currentMediaId.value = null
        _isPlaying.value = false
        _currentPosition.value = 0L
        _totalDuration.value = 0L
        _currentArtistName.value = "Unknown Artist" // Reset tên tác giả
    }

    // --- INITIALIZATION ---
    fun initializeController(context: Context) {
        if (mediaController != null) return

        val sessionToken = SessionToken(context, ComponentName(context, MusicService::class.java))
        val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()

        controllerFuture.addListener(
            {
                try {
                    mediaController = controllerFuture.get()
                    mediaController?.addListener(playerListener)
                    syncInitialState()
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to connect to MediaController", e)
                }
            },
            MoreExecutors.directExecutor()
        )
    }
    fun getMediaController(): MediaController? {
        return mediaController
    }

    fun isControllerInitialized(): Boolean {
        return mediaController != null
    }

    private fun syncInitialState() {
        val controller = mediaController ?: return
        val state = controller.playbackState

        if (state == Player.STATE_IDLE || state == Player.STATE_ENDED) {
            if (!controller.isPlaying) resetState()
        } else {
            _currentMediaId.value = controller.currentMediaItem?.mediaId
            _currentSong.value = controller.mediaMetadata
            _isPlaying.value = controller.isPlaying
            _currentPosition.value = controller.currentPosition
            _playbackSpeed.value = controller.playbackParameters.speed
            _repeatMode.value = controller.repeatMode
            _isShuffleModeEnabled.value = controller.shuffleModeEnabled
            updateDuration()
            if (controller.isPlaying) startPositionUpdates()

            // Fetch tên tác giả khi đồng bộ trạng thái ban đầu
            controller.mediaMetadata.artist?.let { artistId ->
                fetchArtistName(artistId.toString())
            }
        }
    }
    fun getMediaController(): MediaController? {
        return mediaController
    }

    fun isControllerInitialized(): Boolean {
        return mediaController != null
    }

    // Hàm mới để lấy tên tác giả
    private fun fetchArtistName(artistId: String) {
        // Nếu artistId là null hoặc rỗng, không làm gì
        if (artistId.isBlank()) {
            _currentArtistName.value = "Unknown Artist"
            return
        }

        // Dùng coroutine để gọi repository
        viewModelScope.launch {
            val result = artistRepository.getArtistName(artistId)
            result.onSuccess { name ->
                _currentArtistName.value = name ?: "Unknown Artist"
            }.onFailure {
                Log.e(TAG, "Failed to fetch artist name for ID: $artistId", it)
                _currentArtistName.value = "Error Loading Artist"
            }
        }
    }

    // --- POSITION UPDATES ---
    private fun startPositionUpdates() {
        stopPositionUpdates()
        positionUpdateJob = viewModelScope.launch {
            while (_isPlaying.value) {
                _currentPosition.value = mediaController?.currentPosition ?: 0L
                delay(500L)
            }
        }
    }

    private fun stopPositionUpdates() {
        positionUpdateJob?.cancel()
        positionUpdateJob = null
    }

    // --- CLEANUP ---
    fun stopAndClearPlayer() {
        mediaController?.stop()
        mediaController?.clearMediaItems()
        // State sẽ tự reset thông qua listener (onPlaybackStateChanged -> STATE_IDLE)
    }

    override fun onCleared() {
        mediaController?.removeListener(playerListener)
        mediaController?.release()
        mediaController = null
        super.onCleared()
    }

    // --- PLAYBACK CONTROLS ---
    fun playSong(song: Song) {
        val mediaItem = song.toMediaItem()
        viewModelScope.launch {
            mediaController?.apply {
                // Nếu đang phát đúng bài này thì chỉ cần resume (tùy chọn)
                if (currentMediaItem?.mediaId == song.songId) {
                    play()
                    return@launch
                }
                stop()
                setMediaItem(mediaItem)
                prepare()
                play()
            }
        }
    }

    fun playSongFromList(songs: List<Song>, startIndex: Int) {
        if (startIndex !in songs.indices) return
        val mediaItems = songs.map { it.toMediaItem() }
        viewModelScope.launch {
            mediaController?.apply {
                stop()
                setMediaItems(mediaItems, startIndex, 0L)
                prepare()
                play()
            }
        }
    }

    fun pause() = mediaController?.pause()
    fun resume() = mediaController?.play()
    fun seekTo(position: Long) {
        mediaController?.seekTo(position)
        _currentPosition.value = position // Cập nhật UI ngay lập tức
    }
    fun seekForward10s() = seekRelative(10000L)
    fun seekRewind10s() = seekRelative(-10000L)

    private fun seekRelative(offset: Long) {
        mediaController?.let {
            val newPos = (it.currentPosition + offset).coerceIn(0L, it.duration)
            it.seekTo(newPos)
            _currentPosition.value = newPos
        }
    }

    fun next() {
        if (mediaController?.hasNextMediaItem() == true) mediaController?.seekToNextMediaItem()
    }
    fun previous() {
        mediaController?.let {
            // Nếu đã phát hơn 3 giây thì tua lại đầu, ngược lại mới chuyển bài trước
            if (it.currentPosition > 3000 || !it.hasPreviousMediaItem()) {
                it.seekTo(0)
            } else {
                it.seekToPreviousMediaItem()
            }
        }
    }

    fun toggleShuffleMode() {
        mediaController?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    fun toggleRepeatMode() {
        mediaController?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
                Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        mediaController?.setPlaybackParameters(PlaybackParameters(speed))
    }

    fun addToPlaylist(songs: List<Song>) {
        mediaController?.addMediaItems(songs.map { it.toMediaItem() })
    }

    // --- HELPER ---
    private fun Song.toMediaItem(): MediaItem {
        return MediaItem.Builder()
            .setMediaId(this.songId)
            .setUri(this.fileUrl)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(this.title)
                    .setArtist(this.artistId) //  hiển thị có thể là ID nếu chưa convert sang tên
                    .setArtworkUri(Uri.parse(this.photoUrl))
                    .build()
            )
            .build()
    }
}