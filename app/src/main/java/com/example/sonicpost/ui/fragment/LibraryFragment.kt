package com.example.sonicpost.ui.fragment

import android.os.Bundle
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.ListView
import android.widget.PopupMenu
import android.widget.Toast
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import androidx.lifecycle.lifecycleScope
import com.example.sonicpost.R
import com.example.sonicpost.data.Repository.PlaylistRepository
import com.example.sonicpost.data.model.Playlist
import com.example.sonicpost.data.model.Song
import com.example.sonicpost.viewmodel.MusicPlayerViewModel
import com.example.sonicpost.ui.adapter.MiniMusicAdapter
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch


private const val ARG_PARAM1 = "param1"
private const val ARG_PARAM2 = "param2"

/**
 * A simple [Fragment] subclass.
 * Use the [LibraryFragment.newInstance] factory method to
 * create an instance of this fragment.
 */
class LibraryFragment : Fragment() {

    private var param1: String? = null
    private var param2: String? = null
    private val TAG = "LibraryFragment"
    private lateinit var likelistbtn : Button
    private lateinit var playlisttn: Button
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val currentUserId: String?
        get() = auth.currentUser?.uid
    private lateinit var listview: ListView
    private lateinit var ImgAvatar : ImageView
    private lateinit var adapter: MiniMusicAdapter
    private var currentSongList: List<Song> = emptyList()
    private var playlistRepository : PlaylistRepository = PlaylistRepository()
    private val musicPlayerViewModel : MusicPlayerViewModel by activityViewModels()



    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            param1 = it.getString(ARG_PARAM1)
            param2 = it.getString(ARG_PARAM2)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {

        return inflater.inflate(R.layout.fragment_library, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        likelistbtn = view.findViewById(R.id.btn_favorites)
        playlisttn = view.findViewById(R.id.btn_playlists)
        ImgAvatar = view.findViewById(R.id.img_avatar)
        listview = view.findViewById(R.id.list_view_content)


        musicPlayerViewModel.initializeController(requireContext())

        likelistbtn.setOnClickListener {
            loadLikedSongs()
        }

        playlisttn.setOnClickListener {
            loadUserPlaylists()
        }

        // Tải danh sách yêu thích làm mặc định
        loadLikedSongs()
    }
    private fun loadLikedSongs(){
        val userId= currentUserId ?: return
        lifecycleScope.launch {

            try {
                val likedSongs = playlistRepository.getLikedSongIds(userId)
                val Song= playlistRepository.getSongsForPlaylist(likedSongs)
                if(Song.isEmpty()){
                   setupSongAdapter(emptyList())
                   return@launch
                }
                setupSongAdapter(Song)

            }catch (e : Exception){
                Log.e(TAG, "Error loading liked songs: ${e.message}")

            }
        }
    }
    private fun loadUserPlaylists() {
        val userId = currentUserId
        if (userId == null) {
            Log.w(TAG, "User ID is null, cannot load playlists.")
            return
        }

        lifecycleScope.launch {
            try {
                // Bước 1: Lấy List<Playlist> từ repository
                val playlists = playlistRepository.getPlaylistsByUserId(userId)
                Log.d(TAG, "Loaded ${playlists.size} playlists.")

                // Bước 2: "Biến đổi" List<Playlist> thành List<Song> (giả)
                // để MiniMusicAdapter có thể hiển thị
                val playlistsAsSongs = playlists.map { playlist ->
                    mapPlaylistToFakeSong(playlist)
                }

                // Bước 3: Dùng hàm setup adapter mới
                setupPlaylistAdapter(playlistsAsSongs)

            } catch (e: Exception) {
                Log.e(TAG, "Error loading user playlists: $e")
            }
        }
    }
    private fun mapPlaylistToFakeSong(playlist: Playlist): Song {
        return Song(
            songId = playlist.playlistId,
            title = playlist.name,
            artistId = "danh sach phát",
            photoUrl = playlist.photoUrl

        )
    }
    private fun setupSongAdapter(songs: List<Song>) {

        currentSongList = songs

        adapter = MiniMusicAdapter(
            songList = currentSongList,


            onItemClick = { clickedSong ->
                Log.d(TAG, "Clicked song: ${clickedSong.title}")

                // Tìm chỉ mục của bài hát được nhấp
                val startIndex = currentSongList.indexOf(clickedSong)

                if (startIndex != -1) {
                    // Gọi ViewModel để phát nhạc từ danh sách này,
                    // bắt đầu từ chỉ mục (startIndex) đã tìm thấy.
                    musicPlayerViewModel.playSongFromList(currentSongList, startIndex)
                } else {
                    Log.e(TAG, "Song not found in current list!")
                    // Phát bài hát đó như một bài hát đơn lẻ (fallback)
                    musicPlayerViewModel.playSong(clickedSong)
                }
            },

            onMenuClick = { song, anchorView ->
                Log.d(TAG, "Clicked menu for song: ${song.title}")
                showSongMenu(song, anchorView)
            }
        )
        listview.adapter = adapter
    }
    private fun setupPlaylistAdapter(playlistsAsSongs: List<Song>) {

        adapter = MiniMusicAdapter(
            songList = playlistsAsSongs,
            onItemClick = { clickedFakeSong ->
                Log.d(TAG, "Clicked playlist: ${clickedFakeSong.title}")

                val playlistId = clickedFakeSong.songId
                if (playlistId.isEmpty()) {
                    Log.e(TAG, "Playlist ID is empty, cannot navigate.")
                    return@MiniMusicAdapter
                }



                // 1. Tạo Fragment mới mà bạn muốn chuyển đến
                val detailsFragment = PlaylistDetailsFragment()

                // 2. Tạo và gán Bundle arguments (giống hệt như trước)
                val bundle = Bundle().apply {
                    putString("PLAYLIST_ID", playlistId)
                    putString("PLAYLIST_NAME", clickedFakeSong.title)
                    putString("PLAYLIST_PHOTO_URL", clickedFakeSong.photoUrl)
                }
                detailsFragment.arguments = bundle // Gán bundle cho fragment mới

                // 3. Thực hiện transaction (giao dịch)
                requireActivity().supportFragmentManager.beginTransaction()
                    .replace(R.id.fragment_container, detailsFragment)
                    .addToBackStack(null) // để nhấn Back quay lại được
                    .commit()
                // --------------------------------------------------
            },
            onMenuClick = { clickedFakeSong, anchorView ->
                Log.d(TAG, "Clicked menu for playlist: ${clickedFakeSong.title}")
                showPlaylistMenu(clickedFakeSong, anchorView)
            }
        )
        listview.adapter = adapter
    }
    private fun showSongMenu(song: Song, anchorView: View) {


         val popup = PopupMenu(requireContext(), anchorView)
         popup.menuInflater.inflate(R.menu.mini_item_menu, popup.menu)

         popup.setOnMenuItemClickListener { item ->
             when (item.itemId) {
                 R.id.action_remove_from_likes -> {
                     // TODO: Gọi hàm unlikeSong
                     true
                 }
                 R.id.action_add_to_playlist -> {
                     // TODO: Hiển thị dialog chọn playlist
                     true
                 }
                 else -> false
             }
         }
         popup.show()

        // Tạm thời dùng Toast
        Toast.makeText(context, "Menu cho: ${song.title}", Toast.LENGTH_SHORT).show()
    }
    private fun showPlaylistMenu(playlistAsSong: Song, anchorView: View) {
        val popup = PopupMenu(requireContext(), anchorView)

        popup.menuInflater.inflate(R.menu.playlist_menu, popup.menu)

        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_rename_playlist -> {

                    Toast.makeText(context, "Đổi tên: ${playlistAsSong.title}", Toast.LENGTH_SHORT).show()
                    true
                }
                R.id.action_delete_playlist -> {

                    Toast.makeText(context, "Xóa: ${playlistAsSong.title}", Toast.LENGTH_SHORT).show()
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    companion object {
        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param param1 Parameter 1.
         * @param param2 Parameter 2.
         * @return A new instance of fragment LibraryFragment.
         */
        // TODO: Rename and change types and number of parameters
        @JvmStatic
        fun newInstance(param1: String, param2: String) =
            LibraryFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_PARAM1, param1)
                    putString(ARG_PARAM2, param2)
                }
            }
    }
}