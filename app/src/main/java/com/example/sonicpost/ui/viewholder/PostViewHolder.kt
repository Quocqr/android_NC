package com.example.sonicpost.ui.viewholder

import android.content.Context
import android.net.Uri
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.bumptech.glide.Glide
import com.example.sonicpost.R
import com.example.sonicpost.data.model.Post
import com.example.sonicpost.utils.TimeUtils

class PostViewHolder(private val view: View) :
    androidx.recyclerview.widget.RecyclerView.ViewHolder(view) {

    private var exoPlayer: ExoPlayer? = null
    private var isPlaying = false

    private val imgUserAvatar: ImageView = view.findViewById(R.id.imgUserAvatar)
    private val txtUserName: TextView = view.findViewById(R.id.txtUserName)
    private val txtTimeAgo: TextView = view.findViewById(R.id.txtTimeAgo)
    private val txtCaption: TextView = view.findViewById(R.id.txtCaption)
    private val imgMusicThumb: ImageView = view.findViewById(R.id.imgMusicThumb)
    private val txtMusicTitle: TextView = view.findViewById(R.id.txtMusicTitle)
    private val txtArtist: TextView = view.findViewById(R.id.txtArtist)
    private val txtDuration: TextView = view.findViewById(R.id.txtDuration)
    private val btnPlayMusic: ImageView = view.findViewById(R.id.btnPlayMusic)
    private val txtLikes: TextView = view.findViewById(R.id.txtLikes)
    private val txtComments: TextView = view.findViewById(R.id.txtComments)

    fun bind(context: Context, post: Post) {
        txtUserName.text = post.userName
        txtCaption.text = post.caption
        txtTimeAgo.text = TimeUtils.getTimeAgo(post.createdAt)
        txtMusicTitle.text = post.musicTitle
        txtArtist.text = post.artist
        txtDuration.text = post.duration
        txtLikes.text = post.likes.toString()
        txtComments.text = post.comments.toString()

        Glide.with(context).load(post.userAvatar ?: R.drawable.ic_user).into(imgUserAvatar)
        Glide.with(context).load(post.imageUrl ?: R.drawable.ic_music_placeholder).into(imgMusicThumb)

        btnPlayMusic.setOnClickListener {
            post.musicUrl?.let { url ->
                if (isPlaying) {
                    pauseMusic()
                    btnPlayMusic.setImageResource(R.drawable.ic_play)
                } else {
                    playMusic(context, url)
                }
                isPlaying = !isPlaying
            }
        }
    }

    private fun playMusic(context: Context, url: String) {
        if (exoPlayer == null) {
            exoPlayer = ExoPlayer.Builder(context).build()
            exoPlayer?.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    when (state) {
                        Player.STATE_BUFFERING -> {
                            btnPlayMusic.setImageResource(R.drawable.ic_play) // đang loading
                        }
                        Player.STATE_READY -> {
                            btnPlayMusic.setImageResource(R.drawable.ic_pause) // nhạc bắt đầu
                        }
                        Player.STATE_ENDED -> {
                            btnPlayMusic.setImageResource(R.drawable.ic_play)
                            isPlaying = false
                        }
                    }
                }
            })
        }

        val mediaItem = MediaItem.fromUri(Uri.parse(url))
        exoPlayer?.apply {
            stop()
            setMediaItem(mediaItem)
            prepare()
            play()
        }
    }

    private fun pauseMusic() {
        exoPlayer?.pause()
        btnPlayMusic.setImageResource(R.drawable.ic_play)
    }

    fun releasePlayer() {
        exoPlayer?.stop()
        exoPlayer?.release()
        exoPlayer = null
        isPlaying = false
        btnPlayMusic.setImageResource(R.drawable.ic_play)
    }
}
