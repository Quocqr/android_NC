package com.example.sonicpost.ui.fragment

import android.app.AlertDialog
import android.os.Bundle
import android.text.InputType
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.ListView
import android.widget.PopupMenu
import android.widget.Toast
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.sonicpost.R
import com.example.sonicpost.data.Repository.PlaylistRepository
import com.example.sonicpost.data.Repository.UserRepository
import com.example.sonicpost.data.model.Playlist
import com.example.sonicpost.data.model.Song
import com.example.sonicpost.viewmodel.MusicPlayerViewModel
import com.example.sonicpost.ui.adapter.MiniMusicAdapter
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


private const val ARG_PARAM1 = "param1"
private const val ARG_PARAM2 = "param2"

/**
 * A simple [Fragment] subclass.
 * Use the [LibraryFragment.newInstance] factory method to
 * create an instance of this fragment.
 */
// *** CẬP NHẬT: THÊM TRIỂN KHAI INTERFACE ***
class LibraryFragment : Fragment(), AddToPlaylistListener {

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
    private var userRepository : UserRepository = UserRepository()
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
        val userId = currentUserId
        if (userId == null) {
            Log.w(TAG, "User ID is null, cannot load playlists.")
            return
        }
        loadUserBasic(userId)
        likelistbtn.setOnClickListener {
            loadLikedSongs(userId)
        }

        playlisttn.setOnClickListener {
            loadUserPlaylists(userId)
        }

        // Tải danh sách yêu thích làm mặc định
        loadLikedSongs(userId)
    }
    private fun loadUserBasic(userId : String){
        lifecycleScope.launch {
            try {
                val user = userRepository.getUserById(userId)
                if(user != null){
                    Glide.with(requireContext())
                        .load(user.avatar ?: R.drawable.ic_user)
                        .error(R.drawable.ic_user)
                        .into(ImgAvatar)

                }

            } catch (e : Exception) {
                Log.e(TAG, "Error loading user basic info: ${e.message}")
            }
        }
    }
    private fun loadLikedSongs(userId : String ){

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
    private fun loadUserPlaylists(userId : String ) {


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
    // xửa lại thêm lấy tác giả
    private fun setupSongAdapter(songs: List<Song>) {

        currentSongList = songs

        adapter = MiniMusicAdapter(
            songList = currentSongList,


            onItemClick = { clickedSong ->
                Log.d(TAG, "Clicked song: ${clickedSong.title}")

                // Tìm chỉ mục của bài hát được nhấp
                val startIndex = currentSongList.indexOf(clickedSong)

                if (startIndex != -1) {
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

                    currentUserId?.let { userId ->
                        unlikeSong(userId, song)
                    }
                    true
                }
                R.id.action_add_to_playlist -> {

                    showAddToPlaylistDialog(song.songId)
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    private fun showPlaylistMenu(playlistAsSong: Song, anchorView: View) {
        val popup = PopupMenu(requireContext(), anchorView)
        popup.menuInflater.inflate(R.menu.playlist_menu, popup.menu)

        // Lấy ID và Tên thật từ "bài hát giả"
        val playlistId = playlistAsSong.songId
        val currentPlaylistName = playlistAsSong.title

        popup.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_rename_playlist -> {

                    showRenameDialog(playlistId, currentPlaylistName)
                    true
                }
                R.id.action_delete_playlist -> {

                    showDeleteConfirmDialog(playlistId, currentPlaylistName)
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    // ------------------------------------------------------------------
    // *** CÁC HÀM SỬ LÝ LIKE AND ADD PLAYLIST  ***
    // ------------------------------------------------------------------

    /**
     * Xử lý logic xóa bài hát khỏi danh sách yêu thích và cập nhật UI.
     */
    private fun unlikeSong(userId: String, song: Song) {
        lifecycleScope.launch {
            try {
                val success = withContext(Dispatchers.IO) {
                    playlistRepository.unlikeSong(userId, song.songId)
                }

                if (success) {
                    // Cập nhật UI: Tải lại danh sách Bài hát đã thích
                    // (Thao tác này sẽ tự động loại bỏ bài hát khỏi ListView)
                    loadLikedSongs(userId)

                    // KHÔNG CẦN TƯƠNG TÁC VỚI MusicPlayerViewModel
                    // vì việc xóa khỏi database không làm gián đoạn phát nhạc
                    // hoặc thay đổi playlist đang phát trong dịch vụ.

                    Toast.makeText(requireContext(), "${song.title} đã xóa khỏi Yêu thích", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(requireContext(), "Lỗi khi xóa khỏi Yêu thích", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error unliking song: ${e.message}")
                Toast.makeText(requireContext(), "Lỗi hệ thống khi xóa", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     * Lấy danh sách playlist và hiển thị AddToPlaylistDialog.
     */
    private fun showAddToPlaylistDialog(songIdToLoad: String) {
        currentUserId?.let { userId ->
            lifecycleScope.launch {
                try {
                    // Lấy danh sách playlist cơ bản từ Repository (sử dụng hàm Fordialod)
                    val playlists = withContext(Dispatchers.IO) {
                        playlistRepository.getPlaylistsByUserIdFordialod(userId)
                    }

                    // Khởi tạo và hiển thị Dialog
                    val dialog = AddToPlaylistDialog(songIdToLoad).apply {
                        setPlaylists(playlists)
                        setListener(this@LibraryFragment) // Gán listener là Fragment này
                    }
                    dialog.show(parentFragmentManager, "AddToPlaylistDialog")

                } catch (e: Exception) {
                    Log.e(TAG, "Error loading playlists for dialog: ${e.message}")
                    Toast.makeText(requireContext(), "Không thể tải danh sách phát.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }


    // ------------------------------------------------------------------
    // *** TRIỂN KHAI PLAYLIST LISTENER ***
    // ------------------------------------------------------------------

    /**
     * Xử lý khi người dùng chọn một playlist đã có để thêm bài hát vào.
     */
    override fun onPlaylistSelected(playlistId: String, songId: String) {
        lifecycleScope.launch {
            try {
                val success = withContext(Dispatchers.IO) {
                    playlistRepository.addSongToPlaylist(playlistId, songId)
                }
                if (success) {
                    Toast.makeText(requireContext(), "Đã thêm bài hát vào Playlist.", Toast.LENGTH_SHORT).show()
                    // Không cần tương tác với ViewModel/Dịch vụ phát nhạc
                } else {
                    Toast.makeText(requireContext(), "Lỗi khi thêm bài hát.", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error adding song to existing playlist: ${e.message}")
                Toast.makeText(requireContext(), "Lỗi hệ thống khi thêm bài hát.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     * Xử lý khi người dùng tạo playlist mới và thêm bài hát vào đó.
     */
    override fun onNewPlaylistCreated(playlistName: String, songId: String) {
        currentUserId?.let { userId ->
            lifecycleScope.launch {
                try {
                    val newPlaylistId = withContext(Dispatchers.IO) {
                        playlistRepository.createPlaylist(playlistName, userId, songId)
                    }
                    if (newPlaylistId != null) {
                        Toast.makeText(requireContext(), "Đã tạo Playlist '$playlistName' và thêm bài hát.", Toast.LENGTH_SHORT).show()

                        loadUserPlaylists(userId)
                    } else {
                        Toast.makeText(requireContext(), "Lỗi khi tạo Playlist mới.", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error creating new playlist: ${e.message}")
                    Toast.makeText(requireContext(), "Lỗi hệ thống khi tạo Playlist.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    /**
     * Hiển thị dialog để đổi tên playlist.
     */
    private fun showRenameDialog(playlistId: String, currentName: String) {
        val builder = AlertDialog.Builder(requireContext())
        builder.setTitle("Đổi tên Playlist")

        // Thiết lập một EditText để người dùng nhập tên mới
        val input = EditText(requireContext())
        input.inputType = InputType.TYPE_CLASS_TEXT
        input.setText(currentName)
        input.setSelection(currentName.length) // Đặt con trỏ ở cuối
        builder.setView(input)

        // Thiết lập các nút
        builder.setPositiveButton("Lưu") { dialog, _ ->
            val newName = input.text.toString().trim()
            if (newName.isNotEmpty() && newName != currentName) {
                currentUserId?.let { userId ->
                    // Gọi hàm logic để đổi tên
                    renamePlaylist(userId, playlistId, newName)
                }
            } else if (newName.isEmpty()) {
                Toast.makeText(requireContext(), "Tên không được để trống", Toast.LENGTH_SHORT).show()
            }
            dialog.dismiss()
        }
        builder.setNegativeButton("Hủy") { dialog, _ -> dialog.cancel() }

        builder.show()
    }
    /**
     * Hiển thị dialog xác nhận trước khi xóa playlist.
     */
    private fun showDeleteConfirmDialog(playlistId: String, playlistName: String) {
        AlertDialog.Builder(requireContext())
            .setTitle("Xóa Playlist")
            .setMessage("Bạn có chắc chắn muốn xóa playlist '$playlistName'? Thao tác này không thể hoàn tác.")
            .setPositiveButton("Xóa") { _, _ ->
                currentUserId?.let { userId ->
                    // Gọi hàm logic để xóa
                    deletePlaylist(userId, playlistId, playlistName)
                }
            }
            .setNegativeButton("Hủy", null)
            .setIcon(android.R.drawable.ic_dialog_alert) // Icon cảnh báo
            .show()
    }

    /**
     * Hàm logic: Gọi Repository để đổi tên và tải lại UI.
     */
    private fun renamePlaylist(userId: String, playlistId: String, newName: String) {
        lifecycleScope.launch {
            try {
                val success = withContext(Dispatchers.IO) {
                    playlistRepository.renamePlaylist(playlistId, newName)
                }
                if (success) {
                    Toast.makeText(requireContext(), "Đã đổi tên thành '$newName'", Toast.LENGTH_SHORT).show()
                    // Tải lại danh sách playlist để cập nhật UI
                    loadUserPlaylists(userId)
                } else {
                    Toast.makeText(requireContext(), "Lỗi khi đổi tên", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error renaming playlist: ${e.message}")
            }
        }
    }

    /**
     * Hàm logic: Gọi Repository để xóa và tải lại UI.
     */
    private fun deletePlaylist(userId: String, playlistId: String, playlistName: String) {
        lifecycleScope.launch {
            try {
                val success = withContext(Dispatchers.IO) {
                    playlistRepository.deletePlaylist(playlistId)
                }
                if (success) {
                    Toast.makeText(requireContext(), "Đã xóa playlist '$playlistName'", Toast.LENGTH_SHORT).show()
                    // Tải lại danh sách playlist để cập nhật UI
                    loadUserPlaylists(userId)
                } else {
                    Toast.makeText(requireContext(), "Lỗi khi xóa playlist", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error deleting playlist: ${e.message}")
            }
        }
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