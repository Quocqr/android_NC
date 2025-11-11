package com.example.sonicpost.ui.fragment

import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.GestureDetectorCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.sonicpost.R
import com.example.sonicpost.viewmodel.MusicPlayerViewModel
import com.example.sonicpost.ui.main.DashboardActivity
import com.example.sonicpost.ui.main.PlayMusic
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

class MiniPlayerFragment : Fragment() {

    private val viewModel: MusicPlayerViewModel by activityViewModels()

    private var imgAlbumArt: ImageView? = null
    private var tvSongTitle: TextView? = null
    private var tvSongArtist: TextView? = null
    private var btnPlayPause: ImageButton? = null
    private lateinit var gestureDetector: GestureDetectorCompat

    companion object {
        private const val SWIPE_THRESHOLD = 100
        private const val SWIPE_VELOCITY_THRESHOLD = 100
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_mini_player, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        imgAlbumArt = view.findViewById(R.id.img_album_art)
        tvSongTitle = view.findViewById(R.id.tv_song_title)
        tvSongArtist = view.findViewById(R.id.tv_song_artist)
        btnPlayPause = view.findViewById(R.id.btn_play_pause)

        gestureDetector = GestureDetectorCompat(requireContext(), SwipeGestureListener())


        view.setOnTouchListener { v, event ->
            // Xử lý gesture trước
            val gestureHandled = gestureDetector.onTouchEvent(event)

            // Nếu gesture đã xử lý (swipe thành công), return true
            if (gestureHandled) {
                return@setOnTouchListener true
            }

            // Nếu không phải swipe, cho phép sự kiện click xử lý
            // Return false để sự kiện được truyền tiếp đến onClick
            return@setOnTouchListener false
        }

        setupClickListeners()
        setupObservers()
    }

    private fun setupClickListeners() {
        // Click nút Play/Pause
        btnPlayPause?.setOnClickListener {
            if (viewModel.isPlaying.value == true) {
                viewModel.pause()
            } else {
                viewModel.resume()
            }
        }

        // Click vào vùng khác → mở full player
        requireView().setOnClickListener {
            openFullPlayer()
        }
    }

    private fun openFullPlayer() {
        val intent = Intent(requireActivity(), PlayMusic::class.java)
        startActivity(intent)
    }

    private inner class SwipeGestureListener : GestureDetector.SimpleOnGestureListener() {

        //  Return false trong onDown để không "nuốt" tất cả touch event
        override fun onDown(e: MotionEvent): Boolean = false

        override fun onFling(
            e1: MotionEvent?,
            e2: MotionEvent,
            velocityX: Float,
            velocityY: Float
        ): Boolean {
            if (e1 == null) return false

            val diffX = e2.x - e1.x
            val diffY = e2.y - e1.y

            // Chỉ xử lý swipe ngang khi KHÔNG đang phát nhạc
            return if (abs(diffX) > abs(diffY) &&
                abs(diffX) > SWIPE_THRESHOLD &&
                abs(velocityX) > SWIPE_VELOCITY_THRESHOLD &&
                !isTapOnView(btnPlayPause, e1) &&
                !viewModel.isPlaying.value
            ) {
                (activity as? DashboardActivity)?.hideMiniPlayer()
                true // Swipe thành công, ngăn onClick
            } else {
                false // Không phải swipe, cho phép onClick hoạt động
            }
        }

        //  Override onSingleTapUp để phân biệt tap và swipe
        override fun onSingleTapUp(e: MotionEvent): Boolean {

            return false
        }
    }

    private fun isTapOnView(view: View?, e: MotionEvent): Boolean {
        if (view == null) return false
        val hitRect = Rect()
        view.getHitRect(hitRect)
        val localX = e.rawX - view.x
        val localY = e.rawY - view.y
        return hitRect.contains(localX.toInt(), localY.toInt())
    }

    private fun setupObservers() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.currentSong.collectLatest { metadata ->
                if (metadata != null) {
                    tvSongTitle?.text = metadata.title

                    imgAlbumArt?.let {
                        Glide.with(this@MiniPlayerFragment)
                            .load(metadata.artworkUri)
                            .placeholder(R.drawable.ic_music_note)
                            .into(it)
                    }
                }
            }
        }

        //  Lắng nghe tên tác giả đã được fetch
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.currentArtistName.collectLatest { artistName ->
                tvSongArtist?.text = artistName
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.isPlaying.collectLatest { isPlaying ->
                btnPlayPause?.setImageResource(
                    if (isPlaying) R.drawable.pause else R.drawable.outline_play_arrow_24
                )
            }
        }
    }

    override fun onDestroyView() {
        imgAlbumArt = null
        tvSongTitle = null
        tvSongArtist = null
        btnPlayPause = null
        super.onDestroyView()
    }
}