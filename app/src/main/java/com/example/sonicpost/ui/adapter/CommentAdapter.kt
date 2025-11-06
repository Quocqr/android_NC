package com.example.sonicpost.ui.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.sonicpost.R
import com.example.sonicpost.data.model.Comment
import com.example.sonicpost.utils.TimeUtils // Giả định bạn có TimeUtils để hiển thị thời gian đẹp hơn

class CommentAdapter(
    private val commentList: List<Comment>
) : RecyclerView.Adapter<CommentAdapter.CommentViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CommentViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_comment, parent, false)
        return CommentViewHolder(view)
    }

    override fun onBindViewHolder(holder: CommentViewHolder, position: Int) {
        val comment = commentList[position]
        holder.txtUser.text = comment.userName
        holder.txtContent.text = comment.text

        // Tùy chọn: Nếu layout item_comment có TextView hiển thị thời gian
        // holder.txtTime.text = TimeUtils.getTimeAgo(comment.createdAt.toLongOrNull() ?: 0L)
    }

    override fun getItemCount(): Int = commentList.size

    inner class CommentViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val txtUser: TextView = view.findViewById(R.id.txtUser)
        val txtContent: TextView = view.findViewById(R.id.txtContent)
        // val txtTime: TextView = view.findViewById(R.id.txtTime) // Nếu có
    }
}