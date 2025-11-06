package com.example.sonicpost.ui.fragment

import android.os.Bundle
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ListView // 👈 IMPORT ListView
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.sonicpost.R
import com.example.sonicpost.data.Repository.PlaylistRepository
import com.example.sonicpost.data.model.Song
import com.example.sonicpost.ui.adapter.MiniMusicAdapter // 👈 IMPORT MiniMusicAdapter
import com.example.sonicpost.viewmodel.MusicPlayerViewModel
import kotlinx.coroutines.launch

class PlaylistDetailsFragment : Fragment() {

    private val TAG = "PlaylistDetailsFragment"

    // Dữ liệu nhận được
    private var playlistId: String? = null
    private var playlistName: String? = null
    private var playlistPhotoUrl: String? = null

    // Views
    private lateinit var backbnt: ImageButton
    private lateinit var tvPlaylistName: TextView
    private lateinit var imgPlaylistCover: ImageView
    private lateinit var listView: ListView

    // Dependencies
    private val playlistRepository = PlaylistRepository()
    private val musicPlayerViewModel: MusicPlayerViewModel by activityViewModels()
    private lateinit var songAdapter: MiniMusicAdapter
    private var currentSongList: List<Song> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            playlistId = it.getString("PLAYLIST_ID")
            playlistName = it.getString("PLAYLIST_NAME")
            playlistPhotoUrl = it.getString("PLAYLIST_PHOTO_URL")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_playlist_details, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)


        backbnt = view.findViewById(R.id.btn_back)
        imgPlaylistCover = view.findViewById(R.id.img_playlist_detail_cover)
        tvPlaylistName = view.findViewById(R.id.tv_playlist_detail_name)
        listView = view.findViewById(R.id.lv_playlist_detail)

        //  Kết nối ViewModel
        musicPlayerViewModel.initializeController(requireContext())

        // Hiển thị thông tin cơ bản
        tvPlaylistName.text = playlistName
        Glide.with(this)
            .load(playlistPhotoUrl)
            .placeholder(R.drawable.logo_app)
            .into(imgPlaylistCover)


        backbnt.setOnClickListener {
            requireActivity().supportFragmentManager.popBackStack()
        }

        // Cài đặt ListView
        setupListView(emptyList())

        //  Tải danh sách bài hát
        loadSongs()
    }


    private fun setupListView(songs: List<Song>) {
        songAdapter = MiniMusicAdapter(
            songList = songs,
            onItemClick = { clickedSong ->
                // Phát nhạc
                val startIndex = currentSongList.indexOf(clickedSong)
                if (startIndex != -1) {
                    musicPlayerViewModel.playSongFromList(currentSongList, startIndex)
                } else {
                    musicPlayerViewModel.playSong(clickedSong)
                }
            },
            onMenuClick = { song, anchorView ->
                // Hiển thị menu
                showSongMenu(song, anchorView)
            }
        )

        listView.adapter = songAdapter
    }


    private fun loadSongs() {
        if (playlistId == null) {
            Log.e(TAG, "Playlist ID is null!")
            return
        }

        lifecycleScope.launch {
            try {
                //  Lấy playlist (để lấy songIds)
                val playlist = playlistRepository.getPlaylist(playlistId!!)

                if (playlist == null || playlist.songIds.isEmpty()) {
                    Log.d(TAG, "Playlist rỗng hoặc không tìm thấy.")
                    currentSongList = emptyList()
                    setupListView(currentSongList) // Cập nhật adapter với ds rỗng
                    return@launch
                }


                val songs = playlistRepository.getSongsForPlaylist(playlist.songIds)


                currentSongList = songs
                setupListView(currentSongList)

            } catch (e: Exception) {
                Log.e(TAG, "Lỗi khi tải bài hát: $e")
            }
        }
    }


    private fun showSongMenu(song: Song, anchorView: View) {
        val popup = PopupMenu(requireContext(), anchorView)
        popup.menuInflater.inflate(R.menu.song_in_playlist_menu, popup.menu)

        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_remove_from_playlist -> {
                    removeSongFromCurrentPlaylist(song)
                    true
                }
                else -> false
            }
        }
        popup.show()
    }


    private fun removeSongFromCurrentPlaylist(song: Song) {
        if (playlistId == null) return

        lifecycleScope.launch {
            try {
                val success = playlistRepository.removeSongFromPlaylist(playlistId!!, song.songId)
                if (success) {
                    Toast.makeText(context, "Đã xóa bài hát", Toast.LENGTH_SHORT).show()
                    loadSongs() // Tải lại danh sách để làm mới UI
                } else {
                    Toast.makeText(context, "Lỗi: Không thể xóa", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Lỗi khi xóa bài hát: $e")
            }
        }
    }
}