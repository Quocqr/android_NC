package com.example.sonicpost.ui.fragment

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.paging.LoadState
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.sonicpost.data.Repository.PlaylistRepository
import com.example.sonicpost.data.Repository.PostRepository
import com.example.sonicpost.data.data.BasicPlaylist
import com.example.sonicpost.databinding.FragmentHomeFeedBinding
import com.example.sonicpost.data.data.Post
import com.example.sonicpost.data.model.Song
import com.example.sonicpost.ui.adapter.OnPostInteractionListener
import com.example.sonicpost.ui.adapter.PostAdapter
import com.example.sonicpost.viewmodel.HomeFeedViewModel
import com.example.sonicpost.viewmodel.MusicPlayerViewModel
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class HomeFeedFragment : Fragment(), OnPostInteractionListener, AddToPlaylistListener {
    private val musicPlayerViewModel: MusicPlayerViewModel by activityViewModels()

    private val homeViewModel: HomeFeedViewModel by viewModels()

    private var _binding: FragmentHomeFeedBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: PostAdapter


    private val playlistRepository: PlaylistRepository = PlaylistRepository()
    private val postRepository: PostRepository = PostRepository() // *** SỬA LỖI 2b ***

    private val currentUserId = FirebaseAuth.getInstance().currentUser?.uid

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeFeedBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupSwipeRefresh()
        setupObservers()

    }

    private fun setupObservers() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {

                launch {
                    homeViewModel.feedFlow.collectLatest { pagingData ->
                        adapter.submitData(pagingData)
                    }
                }

                launch {
                    kotlinx.coroutines.flow.combine(
                        musicPlayerViewModel.currentMediaId,
                        musicPlayerViewModel.isPlaying
                    ) { mediaId, isPlaying ->
                        Pair(mediaId, isPlaying)
                    }.collectLatest { (mediaId, isPlaying) ->
                        adapter.updatePlaybackState(mediaId, isPlaying)
                    }
                }
            }
        }
    }

    override fun onPlayMusicClicked(post: Post) {
        val songToPlay = Song(
            songId = post.id,
            title = post.musicTitle ?: "Unknown Title",
            artistId = post.artistId,
            photoUrl = post.imageUrl ?: "",
            fileUrl = post.musicUrl ?: "",
            duration = 0L
        )

        val currentSongId = musicPlayerViewModel.currentMediaId.value
        val isCurrentlyPlaying = musicPlayerViewModel.isPlaying.value

        if (currentSongId == post.id) {
            if (isCurrentlyPlaying) {
                musicPlayerViewModel.pause()
            } else {
                musicPlayerViewModel.playSong(songToPlay)
            }
        } else {
            musicPlayerViewModel.playSong(songToPlay)
        }
    }

    private fun setupRecyclerView() {
        adapter = PostAdapter(requireContext(), this)
        binding.recyclerPosts.layoutManager = LinearLayoutManager(context)
        binding.recyclerPosts.adapter = adapter

        adapter.addLoadStateListener { loadState ->
            binding.swipeRefresh.isRefreshing = (loadState.refresh is LoadState.Loading)

            val errorState = loadState.refresh as? LoadState.Error
            errorState?.let {
                Toast.makeText(
                    context,
                    "Lỗi tải tin: ${it.error.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    override fun onAddToPlaylistClicked(songId: String) {
        if (currentUserId == null) {
            Toast.makeText(context, "Vui lòng đăng nhập", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                // Sử dụng currentUserId đã được kiểm tra, không cần .toString() nữa
                val playlist =
                    playlistRepository.getPlaylistsByUserIdFordialod(currentUserId)
                withContext(Dispatchers.Main) {
                    val dialog = AddToPlaylistDialog(songId)
                    dialog.setListener(this@HomeFeedFragment)
                    dialog.setPlaylists(playlist)

                    dialog.show(childFragmentManager, "AddToPlaylistDialog")
                }
            } catch (e: Exception) {
                Log.e("HomeFeedFragment", "Error fetching playlists: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Lỗi tải danh sách playlist", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }


    override fun onLikeClicked(post: Post, position: Int) {
        if (currentUserId == null) {
            Toast.makeText(context, "Vui lòng đăng nhập để thích!", Toast.LENGTH_SHORT).show()
            return
        }

        val newStatus = !post.isLiked
        post.isLiked = newStatus
        post.likes += if (newStatus) 1 else -1
        adapter.notifyItemChanged(position)

        lifecycleScope.launch(Dispatchers.IO) {
            val success = if (newStatus) {
                postRepository.likePost(currentUserId, post.id)
            } else {
                postRepository.unlikePost(currentUserId, post.id)
            }

            if (!success) {
                withContext(Dispatchers.Main) {
                    post.isLiked = !newStatus
                    post.likes += if (!newStatus) 1 else -1
                    adapter.notifyItemChanged(position)
                    Toast.makeText(context, "Không thể cập nhật lượt thích", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onCommentClicked(post: Post, postUserAvatar: String?) {
        val dialog = CommentDialogFragment(post.id)
        dialog.show(childFragmentManager, "CommentDialog")
    }

    private fun setupSwipeRefresh() {
        binding.swipeRefresh.setOnRefreshListener {
            adapter.refresh()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun onPlaylistSelected(playlistId: String, songId: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            val success = playlistRepository.addSongToPlaylist(playlistId, songId)

            withContext(Dispatchers.Main) {
                if (success) {
                    Toast.makeText(context, "Đã thêm bài hát vào playlist", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Lỗi khi thêm bài hát", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onNewPlaylistCreated(playlistName: String, songId: String) {
        if (currentUserId == null) {
            Toast.makeText(context, "Lỗi: Không tìm thấy người dùng", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            val newPlaylistId = playlistRepository.createPlaylist(playlistName, currentUserId, songId)

            withContext(Dispatchers.Main) {
                if (newPlaylistId != null) {
                    Toast.makeText(context, "Đã tạo playlist '$playlistName'", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Lỗi khi tạo playlist", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}