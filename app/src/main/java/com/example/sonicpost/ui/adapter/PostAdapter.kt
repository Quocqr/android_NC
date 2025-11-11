package com.example.sonicpost.ui.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.paging.PagingDataAdapter
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.sonicpost.R
import com.example.sonicpost.data.data.Post
import com.example.sonicpost.utils.TimeUtils

// Interface của bạn giữ nguyên, không thay đổi
interface OnPostInteractionListener {
    fun onAddToPlaylistClicked(songId: String)
    fun onLikeClicked(post: Post, position: Int)
    fun onCommentClicked(post: Post, postUserAvatar: String?)
    fun onPlayMusicClicked(post: Post)
}


class PostAdapter(
    private val context: Context,

    private val listener: OnPostInteractionListener
) : PagingDataAdapter<Post, PostAdapter.PostViewHolder>(POST_COMPARATOR) {

    private var currentPlayingSongId: String? = null
    private var isPlayerPlaying: Boolean = false



    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PostViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_post, parent, false)
        return PostViewHolder(view)
    }

    override fun onBindViewHolder(holder: PostViewHolder, position: Int) {
        val post = getItem(position)
        if (post == null) {
            // tạm thời cứ return
            return
        }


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

        // --- SỰ KIỆN CLICK (Logic của bạn giữ nguyên) ---
        if (post.id == currentPlayingSongId && isPlayerPlaying) {
            holder.btnPlayMusic.setImageResource(R.drawable.ic_pause)
        } else {
            holder.btnPlayMusic.setImageResource(R.drawable.outline_play_arrow_24)
        }

        holder.layoutLike.setOnClickListener {

            val currentPosition = holder.absoluteAdapterPosition
            if (currentPosition != RecyclerView.NO_POSITION) {

                getItem(currentPosition)?.let { postAtPosition ->
                    listener.onLikeClicked(postAtPosition, currentPosition)
                }
            }
        }

        holder.layoutComment.setOnClickListener {
            listener.onCommentClicked(post, post.userAvatar)
        }

        holder.btnPlayMusic.setOnClickListener {
            if (post.musicUrl != null) {
                listener.onPlayMusicClicked(post)
            } else {
                Toast.makeText(context, "Không có tệp âm thanh", Toast.LENGTH_SHORT).show()
            }
        }
        // chuyền id bài hát cho dialog
        val songId =post.songId
        holder.layoutAddPlaylist.setOnClickListener {
            listener.onAddToPlaylistClicked(post.id)
        }

    }

    private fun updateLikeIcon(imageView: ImageView, isLiked: Boolean) {
        imageView.setImageResource(if (isLiked) R.drawable.ic_like_filled else R.drawable.ic_like_outline)
    }

    fun updatePlaybackState(currentSongId: String?, isPlaying: Boolean) {
        val oldPlayingId = this.currentPlayingSongId
        this.currentPlayingSongId = currentSongId
        this.isPlayerPlaying = isPlaying

        // 1. Tìm và cập nhật item cũ (để tắt icon)
        val oldIndex = snapshot().indexOfFirst { it?.id == oldPlayingId }
        if (oldIndex != -1) {
            notifyItemChanged(oldIndex)
        }

        // 2. Tìm và cập nhật item mới (để bật icon)
        val newIndex = snapshot().indexOfFirst { it?.id == currentSongId }
        if (newIndex != -1) {
            notifyItemChanged(newIndex)
        }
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
        val layoutAddPlaylist: LinearLayout = itemView.findViewById(R.id.layout_add_playlist)


    }
    companion object {
        /**
         * Paging 3 dùng DiffUtil để biết item nào thay đổi,
         * giúp tối ưu RecyclerView và tránh gọi notifyDataSetChanged()
         */
        private val POST_COMPARATOR = object : DiffUtil.ItemCallback<Post>() {
            // Kiểm tra xem 2 item có phải là MỘT (cùng ID)
            override fun areItemsTheSame(oldItem: Post, newItem: Post): Boolean =
                oldItem.id == newItem.id

            // Kiểm tra xem nội dung của item có thay đổi không
            // (Data class sẽ tự động so sánh tất cả các trường: likes, isLiked, v.v.)
            override fun areContentsTheSame(oldItem: Post, newItem: Post): Boolean =
                oldItem == newItem
        }
    }

}