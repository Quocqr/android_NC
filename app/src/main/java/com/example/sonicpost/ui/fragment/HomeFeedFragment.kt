package com.example.sonicpost.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.sonicpost.data.Repository.PostRepository
import com.example.sonicpost.databinding.FragmentHomeFeedBinding
import com.example.sonicpost.data.model.Post
import com.example.sonicpost.data.model.Song
import com.example.sonicpost.ui.adapter.OnPostInteractionListener
import com.example.sonicpost.ui.adapter.PostAdapter
import com.example.sonicpost.viewmodel.MusicPlayerViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HomeFeedFragment : Fragment() , OnPostInteractionListener {
    private val musicPlayerViewModel: MusicPlayerViewModel by activityViewModels()

    private var _binding: FragmentHomeFeedBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: PostAdapter
    private val db = FirebaseFirestore.getInstance()
    private val postRepository = PostRepository()
    private val posts = mutableListOf<Post>()
    private val currentUserId = FirebaseAuth.getInstance().currentUser?.uid
    private var play : Boolean = false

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
        lifecycleScope.launch {
            loadPosts()

        }
        setupObservers()
    }
    private fun setupObservers() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {

                kotlinx.coroutines.flow.combine(
                    musicPlayerViewModel.currentMediaId,
                    musicPlayerViewModel.isPlaying
                ) { mediaId, isPlaying ->
                    // mediaId ở đây tự động được hiểu là String?
                    Pair(mediaId, isPlaying)
                }.collectLatest { (mediaId, isPlaying) ->
                    // Không còn lỗi unresolved reference 'mediaId' nữa
                    adapter.updatePlaybackState(mediaId, isPlaying)
                }
            }
        }
    }


    override fun onPlayMusicClicked(post: Post) {
        val songToPlay = Song(
            songId = post.id,      
            title = post.musicTitle ?: "Unknown Title",
            artistId = post.artist
                ?: "Unknown Artist", 
            photoUrl = post.imageUrl ?: "",
            fileUrl = post.musicUrl ?: "",
            duration = 0L // Nếu Post có lưu duration dưới dạng Long thì tốt, không thì để 0
        )
        if(play == false){
            musicPlayerViewModel.playSong(songToPlay)
            play = true
        }else{
            musicPlayerViewModel.pause()
            play = false
        }


        
    }

    private fun setupRecyclerView() {
        adapter = PostAdapter(requireContext(), posts, this)
        binding.recyclerPosts.layoutManager = LinearLayoutManager(context)
        binding.recyclerPosts.adapter = adapter
    }
    // hàm từ OnPostInteractionListener (interface)
    override fun onLikeClicked(post: Post, position: Int) {
        val currentUserId = FirebaseAuth.getInstance().currentUser?.uid
        if (currentUserId == null) {
            Toast.makeText(context, "Vui lòng đăng nhập để thích!", Toast.LENGTH_SHORT).show()
            return
        }

        // Optimistic UI Update: Cập nhật giao diện ngay lập tức
        val newStatus = !post.isLiked
        post.isLiked = newStatus
        post.likes += if (newStatus) 1 else -1
        adapter.notifyItemChanged(position) // Cập nhật chỉ item này

        // Gọi Repository trong background để đồng bộ với server
        lifecycleScope.launch(Dispatchers.IO) {
            val success = if (newStatus) {
                postRepository.likePost(currentUserId, post.id)
            } else {
                postRepository.unlikePost(currentUserId, post.id)
            }

            if (!success) {
                // Nếu lỗi, hoàn tác lại UI trên Main Thread
                withContext(Dispatchers.Main) {
                    post.isLiked = !newStatus
                    post.likes += if (!newStatus) 1 else -1
                    adapter.notifyItemChanged(position)
                    Toast.makeText(context, "Không thể cập nhật lượt thích", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onCommentClicked(post: Post) {
        // Hiển thị dialog bình luận
        val dialog = CommentDialogFragment(post.id)
        dialog.show(childFragmentManager, "CommentDialog")
    }

    private fun setupSwipeRefresh() {

        binding.swipeRefresh.setOnRefreshListener {
            lifecycleScope.launch { loadPosts() }
        }
    }

    private suspend fun loadPosts() {
        binding.swipeRefresh.isRefreshing = true
        try {
            // Gọi hàm getFeed từ Repository, truyền currentUserId để kiểm tra like status
            val newPosts = postRepository.getFeed(limit = 20, currentUserId = currentUserId)

            posts.clear()
            posts.addAll(newPosts)
            adapter.notifyDataSetChanged()
        } catch (e: Exception) {
            Toast.makeText(context, "Lỗi tải tin: ${e.message}", Toast.LENGTH_SHORT).show()
        } finally {
            binding.swipeRefresh.isRefreshing = false
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}