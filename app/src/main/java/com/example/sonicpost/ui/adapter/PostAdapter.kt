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

interface OnPostInteractionListener {
    fun onLikeClicked(post: Post, position: Int)
    fun onCommentClicked(post: Post)
    fun onPlayMusicClicked(post: Post)
}

class PostAdapter(
    private val context: Context,
    private val postList: MutableList<Post>,
    private val listener: OnPostInteractionListener
) : RecyclerView.Adapter<PostAdapter.PostViewHolder>() {
    private var currentPlayingSongId: String? = null
    private var isPlayerPlaying: Boolean = false


    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PostViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_post, parent, false)
        return PostViewHolder(view)
    }

    override fun onBindViewHolder(holder: PostViewHolder, position: Int) {
        val post = postList[position]

        // --- BIND DATA ---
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

        updateLikeIcon(holder.iconLike, post.isLiked)

        // --- SỰ KIỆN CLICK ---
        if (post.id == currentPlayingSongId && isPlayerPlaying) {
            holder.btnPlayMusic.setImageResource(R.drawable.ic_pause)
        } else {
            holder.btnPlayMusic.setImageResource(R.drawable.outline_play_arrow_24)
        }
        holder.layoutLike.setOnClickListener {
            listener.onLikeClicked(post, position)
        }

        holder.layoutComment.setOnClickListener {
            listener.onCommentClicked(post)
        }

        // 🆕 Cập nhật sự kiện nút Play
        holder.btnPlayMusic.setOnClickListener {
            if (post.musicUrl != null) {
                // Gọi ngược về Fragment để xử lý phát nhạc bằng ViewModel
                listener.onPlayMusicClicked(post)

            } else {
                Toast.makeText(context, "Không có tệp âm thanh", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun getItemCount(): Int = postList.size

    private fun updateLikeIcon(imageView: ImageView, isLiked: Boolean) {
        imageView.setImageResource(if (isLiked) R.drawable.ic_like_filled else R.drawable.ic_like_outline)
    }

    // Hàm updatePostItem vẫn giữ lại nếu cần
    fun updatePostItem(position: Int) {
        notifyItemChanged(position)
    }
    fun updatePlaybackState(currentSongId: String?, isPlaying: Boolean) {
        this.currentPlayingSongId = currentSongId
        this.isPlayerPlaying = isPlaying
        notifyDataSetChanged()
    }


    inner class PostViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        // ... (Các view giữ nguyên)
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