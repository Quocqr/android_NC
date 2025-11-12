package com.example.sonicpost.ui.main

import android.os.Bundle
import android.util.Log
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.SeekBar // MỚI: Import
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.sonicpost.R
import com.example.sonicpost.data.Repository.ArtistRepository
import com.example.sonicpost.utils.ShakeControlManager
import com.example.sonicpost.viewmodel.MusicPlayerViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch


class PlayMusic : AppCompatActivity() {

    private val viewModel: MusicPlayerViewModel by viewModels()

    // khai báo View
    private lateinit var btnBack: ImageButton
    private lateinit var ivArtwork: ImageView
    private lateinit var tvTitle: TextView
    private lateinit var tvArtist: TextView
    private lateinit var layoutProgress: ConstraintLayout
    private lateinit var tvCurrentTime: TextView
    private lateinit var seekBarMusic: SeekBar
    private lateinit var tvTotalTime: TextView
    private lateinit var btnRepeat: ImageButton
    private lateinit var btnRewind: ImageButton
    private lateinit var btnPlayPause: ImageButton
    private lateinit var btnForward: ImageButton
    private lateinit var btnSpeed: ImageButton
    private val artistRepository : ArtistRepository = ArtistRepository()


    // Cờ để theo dõi khi người dùng đang chạm vào seekbar
    private var isUserSeeking = false
    // MỚI: Thêm cờ để biết ViewModel đã kết nối lần đầu chưa
    private var hasInitialized = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_play_music)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        initializeViews()

        // Kết nối ViewModel với Service
        viewModel.initializeController(applicationContext)


        // Lắng nghe thay đổi từ ViewModel để cập nhật UI
        setupObservers()

        //  Thiết lập sự kiện cho các nút điều khiển
        setupClickListeners()

        //  Thiết lập sự kiện cho SeekBar
        setupSeekBar()
    }

    //  kiểm tra trang thái liên tục
    private fun setupObservers() {
        // Lắng nghe thông tin bài hát
        lifecycleScope.launch {
            viewModel.currentSong.collectLatest { metadata ->

                if (metadata != null) {
                    // Đã có dữ liệu, đánh dấu là đã khởi tạo
                    hasInitialized = true
                    tvTitle.text = metadata.title
                    val name =artistRepository.getArtistName(metadata.artist.toString())
                    tvArtist.text = name.toString()
                    
                    Glide.with(this@PlayMusic)
                        .load(metadata.artworkUri)
                        .placeholder(R.drawable.ic_music_note)
                        .into(ivArtwork)
                } else {
                    if (hasInitialized) {
                        finish()
                    }
                }

            }
        }

        // Lắng nghe trạng thái Play/Pause
        lifecycleScope.launch {
            viewModel.isPlaying.collectLatest { isPlaying ->
                if (isPlaying) {
                    btnPlayPause.setImageResource(R.drawable.pause)
                } else {
                    btnPlayPause.setImageResource(R.drawable.outline_play_arrow_24)
                }
            }
        }

        //  Lắng nghe tổng thời lượng
        lifecycleScope.launch {
            viewModel.totalDuration.collectLatest { duration ->
                // Chỉ cập nhật max nếu nó khác 0
                if (duration > 0) {
                    seekBarMusic.max = duration.toInt()
                }
                tvTotalTime.text = formatDuration(duration)
            }
        }

        //  Lắng nghe tiến trình (vị trí) hiện tại
        lifecycleScope.launch {
            viewModel.currentPosition.collectLatest { position ->
                // CHỈ cập nhật UI nếu người dùng KHÔNG đang kéo seekbar
                if (!isUserSeeking) {
                    seekBarMusic.progress = position.toInt()
                    tvCurrentTime.text = formatDuration(position)
                }
            }
        }

        //  Lắng nghe tốc độ phát
        lifecycleScope.launch {
            viewModel.playbackSpeed.collectLatest { speed ->
                // Cập nhật contentDescription cho trợ năng
                btnSpeed.contentDescription = "Tốc độ phát ${speed}X"

                // cập nhật UI
                when (speed) {
                    1.0f -> btnSpeed.setImageResource(R.drawable._1x_mobiledata)
                    1.5f -> btnSpeed.setImageResource(R.drawable.speed_1_5x)
                    2.0f -> btnSpeed.setImageResource(R.drawable.speed_2x)
                }

            }
        }
    }

    // Hàm thiết lập tất cả các sự kiện click
    private fun setupClickListeners() {
        btnBack.setOnClickListener {
            finish() // Đóng Activity
        }

        btnPlayPause.setOnClickListener {
            if (viewModel.isPlaying.value) {
                viewModel.pause()
            } else {
                viewModel.resume()
            }
        }

        //  Nút tua lùi 10s
        btnRewind.setOnClickListener {
            viewModel.seekRewind10s()
        }

        //  Nút tua tới 10s
        btnForward.setOnClickListener {
            viewModel.seekForward10s()
        }

        //  Nút thay đổi tốc độ (ví dụ: xoay vòng)
        btnSpeed.setOnClickListener {
            val currentSpeed = viewModel.playbackSpeed.value
            val nextSpeed = when (currentSpeed) {
                1.0f -> 1.5f
                1.5f -> 2.0f
                2.0f -> 1.0f
                else -> 1.0f // Mặc định quay về 1x
            }
            viewModel.setPlaybackSpeed(nextSpeed)
        }

        //  Nút phat laij
//        btnRepeat.setOnClickListener {
//            viewModel.toggleRepeatMode()
//            btnRepeat.setBackgroundResource(R.drawable.circular_background_primary)
//        }
    }

    // MỚI: Hàm thiết lập SeekBar
    private fun setupSeekBar() {
        seekBarMusic.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                // Cập nhật text thời gian khi người dùng kéo
                if (fromUser) {
                    tvCurrentTime.text = formatDuration(progress.toLong())
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                // Đánh dấu là người dùng đang kéo
                isUserSeeking = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                // Khi người dùng thả tay, ra lệnh seek
                seekBar?.let {
                    viewModel.seekTo(it.progress.toLong())
                }
                // Hủy đánh dấu
                isUserSeeking = false
            }
        })
    }

    // MỚI: Hàm tiện ích để chuyển đổi Long (ms) sang String (mm:ss)
    private fun formatDuration(millis: Long): String {
        // Chuyển mili giây sang giây
        val totalSeconds = millis / 1000
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        // Định dạng chuỗi "phút:giây" (luôn có 2 chữ số cho giây)
        return String.format("%d:%02d", minutes, seconds)
    }


    private fun initializeViews() {
        btnBack = findViewById(R.id.btn_back)
        ivArtwork = findViewById(R.id.iv_artwork)
        tvTitle = findViewById(R.id.tv_title)
        tvArtist = findViewById(R.id.tv_artist)
        layoutProgress = findViewById(R.id.layout_progress)
        tvCurrentTime = findViewById(R.id.tv_current_time)
        seekBarMusic = findViewById(R.id.seek_bar_music)
        tvTotalTime = findViewById(R.id.tv_total_time)

        // *** 🗲 SỬA LỖI ID TẠI ĐÂY ***
        // Giả sử ID trong XML là 'btn_repeat'
        //btnRepeat = findViewById(R.id.btn_repeat)
        // *** KẾT THÚC SỬA ***

        btnRewind = findViewById(R.id.btn_rewind)
        btnPlayPause = findViewById(R.id.btn_play_pause)
        btnForward = findViewById(R.id.btn_forward)
        btnSpeed = findViewById(R.id.btn_speed)
    }
    override fun onResume() {
        super.onResume()
        ShakeControlManager.updateMediaController(viewModel.getMediaController())
    }

    override fun onResume() {
        super.onResume()
        ShakeControlManager.updateMediaController(viewModel.getMediaController())
    }

}