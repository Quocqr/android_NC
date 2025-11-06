package com.example.sonicpost.ui.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.TextView
import com.bumptech.glide.Glide
import com.example.sonicpost.R
import com.example.sonicpost.data.model.Song

class MiniMusicAdapter(
    private val songList: List<Song> = emptyList(),
    private val onItemClick: (Song) -> Unit,
    private val onMenuClick: (Song, View) -> Unit

) : BaseAdapter() {

    override fun getCount(): Int {
        return songList.size
    }

    override fun getItem(position: Int): Any {
        return songList[position]
    }

    override fun getItemId(position: Int): Long {
        return songList[position].songId.hashCode().toLong()
    }

    override fun getView(
        position: Int,
        convertView: View?,
        parent: ViewGroup?
    ): View {

        val view: View
        val holder: ViewHolder

        if (convertView == null) {
            view = LayoutInflater.from(parent?.context)
                .inflate(R.layout.mini_item_music_adapter, parent, false)
            holder = ViewHolder(view)
            view.tag = holder
        } else {
            view = convertView
            holder = view.tag as ViewHolder
        }

        val song = getItem(position) as Song

        // Gán dữ liệu
        holder.title.text = song.title
        //holder.artist.text = song.artistId

        // --- CẬP NHẬT TẢI ẢNH ---
        // Sử dụng Glide để tải ảnh
        if (parent != null) {
            Glide.with(parent.context)
                .load(song.photoUrl)
                .placeholder(R.drawable.logo_app)
                .error(R.drawable.ic_music_note)
                .into(holder.albumArt)
        }
        // ------------------------

        view.setOnClickListener {
            onItemClick(song)
        }

        holder.menu.setOnClickListener {
            onMenuClick(song, it)
        }

        return view
    }


    private class ViewHolder(view: View) {
        val albumArt: ImageView = view.findViewById(R.id.img_album_art)
        val title: TextView = view.findViewById(R.id.tv_song_title)
        val artist: TextView = view.findViewById(R.id.tv_song_artist)
        val menu: ImageView = view.findViewById(R.id.iv_menu)
    }
}