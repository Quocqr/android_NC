package com.example.sonicpost.viewmodel

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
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

    // Trạng thái Play/Pause
    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    // Bài hát hiện tại (dưới dạng MediaMetadata)
    private val _currentSong = MutableStateFlow<MediaMetadata?>(null)
    val currentSong: StateFlow<MediaMetadata?> = _currentSong.asStateFlow()

    //  Tiến trình hiện tại (tính bằng mili giây)
    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    //  Tổng thời lượng (tính bằng mili giây)
    private val _totalDuration = MutableStateFlow(0L)
    val totalDuration: StateFlow<Long> = _totalDuration.asStateFlow()

    //  Tốc độ phát hiện tại
    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode: StateFlow<Int> = _repeatMode.asStateFlow()
    private val _isShuffleModeEnabled = MutableStateFlow(false)
    val isShuffleModeEnabled: StateFlow<Boolean> = _isShuffleModeEnabled.asStateFlow()

    //  Job coroutine để cập nhật tiến trình
    private var positionUpdateJob: Job? = null


    // === LISTENER ĐỂ CẬP NHẬT STATE TỪ SERVICE ===
    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying

            // Bắt đầu hoặc dừng job cập nhật tiến trình
            if (isPlaying) {
                startPositionUpdates()
            } else {
                stopPositionUpdates()
            }
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            // Cập nhật metadata bài hát khi thay đổi
            if (mediaController?.playbackState != Player.STATE_IDLE &&
                mediaController?.playbackState != Player.STATE_ENDED) {
                _currentSong.value = mediaMetadata
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                // Reset khi kết thúc hoặc không có bài hát
                Player.STATE_ENDED, Player.STATE_IDLE -> {
                    _currentSong.value = null
                    _isPlaying.value = false
                    //  Reset thời gian
                    _currentPosition.value = 0L
                    _totalDuration.value = 0L
                }
                // Sẵn sàng phát - cập nhật metadata và thời lượng
                Player.STATE_READY -> {
                    mediaController?.mediaMetadata?.let {
                        _currentSong.value = it
                    }
                    //  Cập nhật tổng thời lượng khi bài hát sẵn sàng
                    _totalDuration.value = mediaController?.duration ?: 0L
                }
            }
        }

        //  Lắng nghe thay đổi tốc độ phát từ service
        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            // Cập nhật tốc độ phát
            _playbackSpeed.value = playbackParameters.speed
        }
    }

    // === HÀM KHỞI TẠO VÀ HỦY ===

    fun initializeController(context: Context) {
        if (mediaController != null) return // Đã kết nối rồi

        val sessionToken = SessionToken(context, ComponentName(context, MusicService::class.java))
        val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()

        controllerFuture.addListener(
            {
                mediaController = controllerFuture.get()
                mediaController?.addListener(playerListener)

                //CHỈ ĐỌC TRẠNG THÁI
                // Lấy trạng thái hiện tại từ service và cập nhật StateFlow

                val currentState = mediaController?.playbackState ?: Player.STATE_IDLE

                if (currentState == Player.STATE_IDLE || currentState == Player.STATE_ENDED) {
                    // Service không phát gì
                    _currentSong.value = null
                    _isPlaying.value = false
                    _currentPosition.value = 0L
                    _totalDuration.value = 0L
                    _playbackSpeed.value = 1.0f
                    _repeatMode.value = Player.REPEAT_MODE_OFF
                    _isShuffleModeEnabled.value = false
                } else {
                    // Service đang ở STATE_READY, STATE_BUFFERING (hoặc đang tạm dừng)
                    _currentSong.value = mediaController?.mediaMetadata
                    _isPlaying.value = mediaController?.isPlaying ?: false
                    _totalDuration.value = mediaController?.duration ?: 0L
                    _currentPosition.value = mediaController?.currentPosition ?: 0L
                    _playbackSpeed.value = mediaController?.playbackParameters?.speed ?: 1.0f
                    _repeatMode.value = mediaController?.repeatMode ?: Player.REPEAT_MODE_OFF
                    _isShuffleModeEnabled.value = mediaController?.shuffleModeEnabled ?: false

                    // Nếu đang phát, bắt đầu polling
                    if (_isPlaying.value) {
                        startPositionUpdates()
                    }
                }
            },
            MoreExecutors.directExecutor()
        )
    }


    //  Hàm bắt đầu polling vị trí
    private fun startPositionUpdates() {
        stopPositionUpdates() // Hủy job cũ nếu có
        positionUpdateJob = viewModelScope.launch {
            while (_isPlaying.value) {
                mediaController?.currentPosition?.let {
                    _currentPosition.value = it
                }
                delay(500L) // Cập nhật mỗi 500ms (bạn có thể đổi thành 1000ms)
            }
        }
    }

    //  Hàm dừng polling
    private fun stopPositionUpdates() {
        positionUpdateJob?.cancel()
        positionUpdateJob = null
    }

    // HÀM NÀY DÙNG KHI USER MUỐN TẮT NHẠC
    fun stopAndClearPlayer() {
        stopPositionUpdates()
        mediaController?.stop() // <-- Lệnh dừng
        mediaController?.clearMediaItems()
        // Không release ở đây, listener sẽ nhận state và tự reset
    }

    // Hàm chỉ để ngắt kết nối
    private fun disconnectController() {
        stopPositionUpdates()
        mediaController?.removeListener(playerListener)
        mediaController?.release() // Chỉ giải phóng controller, không dừng service
        mediaController = null
    }

    // onCleared() chỉ ngắt kết nối, không dừng nhạc
    override fun onCleared() {
        disconnectController()
        super.onCleared()
    }

    // === CÁC HÀM ĐIỀU KHIỂN ===

    fun playSong(song: Song) {
        if (mediaController == null) {
            return
        }

        val mediaItem = MediaItem.Builder()
            .setMediaId(song.songId)
            .setUri(song.fileUrl)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(song.title)
                    .setArtist(song.artistId)
                    .setArtworkUri(Uri.parse(song.photoUrl))
                    .build()
            )
            .build()
        // Lệnh điều hiển khi phát bài hát mới
        viewModelScope.launch {
            mediaController?.stop()
            mediaController?.setMediaItem(mediaItem)
            mediaController?.prepare()
            mediaController?.play()
        }
    }
    /**
     * Phát một bài hát từ một danh sách cụ thể.
     * Đây là hàm chính để xử lý việc phát nhạc từ playlist/album/danh sách yêu thích.
     * @param songs Danh sách đầy đủ các bài hát.
     * @param startIndex Chỉ mục (index) của bài hát cần phát đầu tiên.
     */
    fun playSongFromList(songs: List<Song>, startIndex: Int) {
        if (mediaController == null || startIndex < 0 || startIndex >= songs.size) {
            return
        }

        // 1. Chuyển List<Song> thành List<MediaItem>
        val mediaItems = songs.map { song ->
            MediaItem.Builder()
                .setMediaId(song.songId)
                .setUri(song.fileUrl)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(song.title)
                        .setArtist(song.artistId)
                        .setArtworkUri(Uri.parse(song.photoUrl))
                        .build()
                )
                .build()
        }

        // 2. Gửi lệnh cho Service
        viewModelScope.launch {
            mediaController?.stop() // Dừng bài hát hiện tại (nếu có)

            // ⭐️ Quan trọng: Đặt danh sách media items VÀ chỉ mục bắt đầu
            mediaController?.setMediaItems(mediaItems, startIndex, 0L /* Bắt đầu từ 0ms */)

            mediaController?.prepare()
            mediaController?.play()
        }
    }


    fun toggleShuffleMode(){
        val currentMode = mediaController?.shuffleModeEnabled ?: false
        mediaController?.shuffleModeEnabled = !currentMode
        // Listener sẽ tự động cập nhật _isShuffleModeEnabled.value
    }


    fun pause() {
        mediaController?.pause()
    }

    fun resume() {
        mediaController?.play()
    }

    //  Điều khiển seek bar (thanh tua)
    fun seekTo(position: Long) {
        mediaController?.seekTo(position)
        // Cập nhật UI ngay lập tức để mượt hơn
        _currentPosition.value = position
    }

    //  Tua tới 10 giây (như nút btn_forward)
    fun seekForward10s() {
        val currentPos = mediaController?.currentPosition ?: 0L
        val duration = mediaController?.duration ?: 0L
        // Đảm bảo không tua quá tổng thời lượng
        val newPos = (currentPos + 10000L).coerceAtMost(duration)
        seekTo(newPos)
    }

    //  Tua lùi 10 giây (như nút btn_rewind)
    fun seekRewind10s() {
        val currentPos = mediaController?.currentPosition ?: 0L
        // Đảm bảo không tua về số âm
        val newPos = (currentPos - 10000L).coerceAtLeast(0L)
        seekTo(newPos)
    }

    //  Đặt tốc độ phát
    fun setPlaybackSpeed(speed: Float) {
        val params = PlaybackParameters(speed)
        mediaController?.setPlaybackParameters(params)
        // StateFlow _playbackSpeed sẽ tự động cập nhật qua listener
    }
    // lăp lại bài hát
    fun toggleRepeatMode() {
        val currentMode = mediaController?.repeatMode ?: Player.REPEAT_MODE_OFF
        val nextMode = when (currentMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
            Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_OFF
            else -> Player.REPEAT_MODE_OFF
        }
        mediaController?.repeatMode = nextMode
        // Listener sẽ tự động cập nhật _repeatMode.value
    }
    // === Quản lý Danh sách bài hát ====//

    fun addToPlaylist(songs: List<Song>) {
        val mediaItems = songs.map { song ->
            MediaItem.Builder()
                .setMediaId(song.songId)
                .setUri(song.fileUrl)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(song.title)
                        .setArtist(song.artistId)
                        .setArtworkUri(Uri.parse(song.photoUrl))
                        .build()
                )
                .build()
        }

        mediaController?.addMediaItems(mediaItems)
    }

    // Chuyển đến bài hát tiếp theo
    fun next() {
        mediaController?.seekToNextMediaItem()
    }

    // Quay lại bài hát trước
    fun previous() {
        mediaController?.seekToPreviousMediaItem()
    }
}