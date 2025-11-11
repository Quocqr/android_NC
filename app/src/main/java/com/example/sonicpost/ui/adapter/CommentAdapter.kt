package com.example.sonicpost.ui.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import com.example.sonicpost.R
import com.example.sonicpost.data.model.Comment
import com.bumptech.glide.Glide
import com.example.sonicpost.data.Repository.UserRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit


class CommentAdapter(
    private val commentList: List<Comment>,
    private val scope: CoroutineScope,
    // THÊM: Listener cho sự kiện long click
    private val longClickListener: OnCommentLongClickListener
) : RecyclerView.Adapter<CommentAdapter.CommentViewHolder>() {
    val userRepository : UserRepository = UserRepository()

    // THÊM: Interface để gửi sự kiện về Fragment
    interface OnCommentLongClickListener {
        fun onCommentLongClick(comment: Comment)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CommentViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_comment, parent, false)
        return CommentViewHolder(view)
    }

    override fun onBindViewHolder(holder: CommentViewHolder, position: Int) {
        val comment = commentList[position]
        val context = holder.itemView.context
        holder.txtUser.text = comment.userName
        holder.txtContent.text = comment.text

        val currentUser = FirebaseAuth.getInstance().currentUser?.uid
        holder.txtTime.text = getTimeAgo(comment.createdAt)

        // Căn chỉnh tin nhắn của người dùng hiện tại sang phải
        if(comment.userId == currentUser.toString()){
            holder.ItemComment.layoutDirection = View.LAYOUT_DIRECTION_RTL
        } else {
            holder.ItemComment.layoutDirection = View.LAYOUT_DIRECTION_LTR // Đảm bảo reset về mặc định
        }

        Glide.with(context)
            .load(R.drawable.ic_user) // Placeholder
            .error(R.drawable.ic_user)
            .into(holder.imgAvatar)

        // Bắt đầu Coroutine để tải URL
        scope.launch {
            val avatarUrl = userRepository.getavtarById(comment.userId)

            // Tải ảnh sau khi đã có URL
            // Tải lại Glide để hiển thị ảnh thực tế
            Glide.with(context)
                .load(avatarUrl)
                .placeholder(R.drawable.ic_user)
                .error(R.drawable.ic_user)
                .into(holder.imgAvatar)
        }

    }

    override fun getItemCount(): Int = commentList.size

    inner class CommentViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val txtUser: TextView = view.findViewById(R.id.txtUser)
        val ItemComment=view.findViewById<ViewGroup>(R.id.Item_comment)
        val txtContent: TextView = view.findViewById(R.id.txtContent)
        val txtTime: TextView = view.findViewById(R.id.txtTime)
        val imgAvatar: ImageView =view.findViewById(R.id.imgAvatar)

        // THÊM: Đặt listener trong init
        init {
            itemView.setOnLongClickListener {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    // Gọi interface
                    longClickListener.onCommentLongClick(commentList[position])
                }
                true // Đã xử lý long click
            }
        }
    }

    fun getTimeAgo(timeInMillis: Long): String {
        val now = System.currentTimeMillis()
        //  Nếu thời gian tạo lớn hơn thời gian hiện tại, trả về "Vừa xong"
        if (timeInMillis > now || timeInMillis <= 0) {
            return "Vừa xong"
        }

        val diff = now - timeInMillis

        // Định nghĩa các khoảng thời gian lớn
        val second = TimeUnit.SECONDS.toMillis(1)
        val minute = TimeUnit.MINUTES.toMillis(1)
        val hour = TimeUnit.HOURS.toMillis(1)
        val day = TimeUnit.DAYS.toMillis(1)
        val week = 7 * day
        val month = 30 * day
        val year = 365 * day

        // So sánh và trả về chuỗi tương ứng
        return when {
            // Dưới 1 phút
            diff < minute -> {
                val seconds = TimeUnit.MILLISECONDS.toSeconds(diff)
                if (seconds < 5) "Vừa xong" else "$seconds giây trước"
            }
            // Dưới 1 giờ
            diff < hour -> {
                val minutes = TimeUnit.MILLISECONDS.toMinutes(diff)
                "$minutes phút trước"
            }
            // Dưới 1 ngày
            diff < day -> {
                val hours = TimeUnit.MILLISECONDS.toHours(diff)
                "$hours giờ trước"
            }
            // Dưới 7 ngày (1 tuần)
            diff < week -> {
                val days = TimeUnit.MILLISECONDS.toDays(diff)
                "$days ngày trước"
            }
            // Dưới 1 tháng
            diff < month -> {
                val weeks = diff / week // Tính số tuần
                "$weeks tuần trước"
            }
            // Dưới 1 năm
            diff < year -> {
                val months = diff / month // Tính số tháng
                "$months tháng trước"
            }
            // Hơn 1 năm
            else -> {
                val years = diff / year // Tính số năm
                "$years năm trước"
            }
        }
    }
}