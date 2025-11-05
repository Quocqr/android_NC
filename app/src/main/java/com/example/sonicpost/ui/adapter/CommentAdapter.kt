package com.example.sonicpost.ui.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.sonicpost.R

class CommentAdapter(private val commentList: List<Map<String, Any>>) :
    RecyclerView.Adapter<CommentAdapter.CommentViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CommentViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_comment, parent, false)
        return CommentViewHolder(view)
    }

    override fun onBindViewHolder(holder: CommentViewHolder, position: Int) {
        val comment = commentList[position]
        holder.txtUser.text = comment["userName"].toString()
        holder.txtContent.text = comment["text"].toString()
    }

    override fun getItemCount(): Int = commentList.size

    inner class CommentViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val txtUser: TextView = view.findViewById(R.id.txtUser)
        val txtContent: TextView = view.findViewById(R.id.txtContent)
    }
}
