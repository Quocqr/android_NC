package com.example.sonicpost.ui.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.sonicpost.R
import com.example.sonicpost.data.model.Post
import com.example.sonicpost.utils.TimeUtils
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.common.MediaItem
import androidx.fragment.app.FragmentActivity
import com.example.sonicpost.ui.fragment.CommentDialogFragment

class PostAdapter(
    private val context: Context,
    private val postList: MutableList<Post>
) : RecyclerView.Adapter<PostAdapter.PostViewHolder>() {

    private var exoPlayer: ExoPlayer? = null
    private var currentlyPlayingUrl: String? = null

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PostViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_post, parent, false)
        return PostViewHolder(view)
    }

    override fun onBindViewHolder(holder: PostViewHolder, position: Int) {
        val post = postList[position]

        holder.txtUserName.text = post.userName
        holder.txtCaption.text = post.caption
        holder.txtTimeAgo.text = TimeUtils.getTimeAgo(post.createdAt)
        holder.txtMusicTitle.text = post.musicTitle
        holder.txtArtist.text = post.artist
        holder.txtDuration.text = post.duration
        holder.txtLikes.text = post.likes.toString()
        holder.txtComments.text = post.comments.toString()

        Glide.with(context)
            .load(post.userAvatar ?: R.drawable.ic_user)
            .into(holder.imgUserAvatar)

        Glide.with(context)
            .load(post.imageUrl ?: R.drawable.ic_music_placeholder)
            .into(holder.imgMusicThumb)

        // Cập nhật icon like theo trạng thái ban đầu
        if (post.isLiked) {
            holder.iconLike.setImageResource(R.drawable.ic_like_filled)
        } else {
            holder.iconLike.setImageResource(R.drawable.ic_like_outline)
        }

        // Nút Like
        holder.layoutLike.setOnClickListener {
            if (post.isLiked) {
                // Nếu đã like → bỏ like
                post.isLiked = false
                post.likes -= 1
                holder.iconLike.setImageResource(R.drawable.ic_like_outline)
            } else {
                // Nếu chưa like → like
                post.isLiked = true
                post.likes += 1
                holder.iconLike.setImageResource(R.drawable.ic_like_filled)
            }

            // Cập nhật giao diện và thông báo
            holder.txtLikes.text = post.likes.toString()
            Toast.makeText(
                context,
                if (post.isLiked) "Đã thích bài viết ❤️" else "Đã bỏ thích 💔",
                Toast.LENGTH_SHORT
            ).show()
        }

        // Nút Comment
        holder.layoutComment.setOnClickListener {
            val dialog = CommentDialogFragment(post.id)
            val activity = context as FragmentActivity
            dialog.show(activity.supportFragmentManager, "CommentDialog")
        }

        // Play / Pause button
        holder.btnPlayMusic.setOnClickListener {
            if (post.musicUrl != null) {
                if (currentlyPlayingUrl == post.musicUrl) {
                    pauseMusic()
                } else {
                    playMusic(post.musicUrl!!)
                    Toast.makeText(context, "Đang phát: ${post.musicTitle}", Toast.LENGTH_SHORT).show()
                    currentlyPlayingUrl = post.musicUrl
                }
            } else {
                Toast.makeText(context, "Không có tệp âm thanh", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun getItemCount(): Int = postList.size

    private fun playMusic(url: String) {
        if (exoPlayer == null) {
            exoPlayer = ExoPlayer.Builder(context).build()
        }
        exoPlayer!!.apply {
            stop()
            setMediaItem(MediaItem.fromUri(url))
            prepare()
            play()
        }
    }

    private fun pauseMusic() {
        exoPlayer?.pause()
        currentlyPlayingUrl = null
    }

    inner class PostViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val imgUserAvatar: ImageView = itemView.findViewById(R.id.imgUserAvatar)
        val txtUserName: TextView = itemView.findViewById(R.id.txtUserName)
        val txtTimeAgo: TextView = itemView.findViewById(R.id.txtTimeAgo)
        val txtCaption: TextView = itemView.findViewById(R.id.txtCaption)
        val imgMusicThumb: ImageView = itemView.findViewById(R.id.imgMusicThumb)
        val txtMusicTitle: TextView = itemView.findViewById(R.id.txtMusicTitle)
        val txtArtist: TextView = itemView.findViewById(R.id.txtArtist)
        val txtDuration: TextView = itemView.findViewById(R.id.txtDuration)
        val btnPlayMusic: ImageView = itemView.findViewById(R.id.btnPlayMusic)
        val txtLikes: TextView = itemView.findViewById(R.id.txtLikes)
        val txtComments: TextView = itemView.findViewById(R.id.txtComments)
        val layoutLike: LinearLayout = itemView.findViewById(R.id.layoutLike)
        val layoutComment: LinearLayout = itemView.findViewById(R.id.layoutComment)
        val iconLike: ImageView = itemView.findViewById(R.id.iconLike)
    }
}
