package com.example.sonicpost.ui.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.TextView
import com.bumptech.glide.Glide
import com.example.sonicpost.R
import com.example.sonicpost.data.data.BasicPlaylist

class DialogPlaylistAdapter(
    private val playlistList: List<BasicPlaylist> = emptyList(),
    private val onItemClick: (BasicPlaylist) -> Unit
) : BaseAdapter() {

    override fun getCount(): Int {
        return playlistList.size
    }

    override fun getItem(position: Int): Any {
        return playlistList[position]
    }

    override fun getItemId(position: Int): Long {
        return playlistList[position].playlistId.hashCode().toLong()
    }

    override fun getView(
        position: Int,
        convertView: View?,
        parent: ViewGroup?
    ): View {

        val view: View
        val holder: ViewHolder

        if (convertView == null) {
            // Sử dụng layout MỚI mà bạn đã tạo
            view = LayoutInflater.from(parent?.context)
                .inflate(R.layout.item_dialog_playlist, parent, false)
            holder = ViewHolder(view)
            view.tag = holder
        } else {
            view = convertView
            holder = view.tag as ViewHolder
        }

        val playlist = getItem(position) as BasicPlaylist

        // Gán dữ liệu
        holder.title.text = playlist.name
        //holder.artist.text = "Playlist" // Hoặc "Playlist của bạn"

        // Sử dụng Glide để tải ảnh
        if (parent != null) {
            Glide.with(parent.context)
                .load(playlist.photoUrl)
                .placeholder(R.drawable.ic_music_note) // Đảm bảo bạn có drawable này
                .error(R.drawable.ic_music_note)
                .into(holder.albumArt)
        }

        // Xử lý sự kiện click trên toàn bộ item
        view.setOnClickListener {
            onItemClick(playlist)
        }

        return view
    }

    // ViewHolder sử dụng các ID từ item_dialog_playlist.xml
    private class ViewHolder(view: View) {
        val albumArt: ImageView = view.findViewById(R.id.img_album_art)
        val title: TextView = view.findViewById(R.id.tv_song_title)
        val artist: TextView = view.findViewById(R.id.tv_song_artist)
        // Không cần tham chiếu đến iv_menu vì nó đã bị ẩn
    }
}