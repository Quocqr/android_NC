package com.example.sonicpost.ui.fragment

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.paging.PagingData
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.example.sonicpost.R
import com.example.sonicpost.data.Repository.PostRepository
import com.example.sonicpost.data.data.Post
import com.example.sonicpost.databinding.FragmentProfileBinding
import com.example.sonicpost.ui.adapter.OnPostInteractionListener
import com.example.sonicpost.ui.adapter.PostAdapter
import com.google.android.material.tabs.TabLayout
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.launch

class ProfileFragment : Fragment(), OnPostInteractionListener {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private lateinit var postAdapter: PostAdapter
    private val postRepository = PostRepository()
    private val auth = FirebaseAuth.getInstance()
    private val dbLikes = FirebaseDatabase.getInstance().getReference("likes_by_user")

    private var currentTab = "Posts"
    private val TAG = "ProfileFragment"

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)

        setupRecyclerView()
        setupTabLayout()
        loadUserInfo()

        // Mặc định hiển thị tab Posts
        loadUserPosts()

        return binding.root
    }

    private fun setupRecyclerView() {
        postAdapter = PostAdapter(requireContext(), this)
        binding.recyclerPosts.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = postAdapter
        }
    }

    private fun setupTabLayout() {
        binding.tabLayout.addTab(binding.tabLayout.newTab().setText("Posts"))
        binding.tabLayout.addTab(binding.tabLayout.newTab().setText("Liked"))

        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                when (tab?.text) {
                    "Posts" -> {
                        currentTab = "Posts"
                        loadUserPosts()
                    }
                    "Liked" -> {
                        currentTab = "Liked"
                        loadLikedPosts()
                    }
                }
            }

            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })
    }

    private fun loadUserInfo() {
        try {
            val user = auth.currentUser
            if (user == null) {
                Toast.makeText(context, "Không tìm thấy người dùng", Toast.LENGTH_SHORT).show()
                return
            }

            binding.txtName.text = user.displayName ?: "Anonymous"
            binding.txtBio.text = "Music lover · Sharing my favorite tracks"
            binding.txtGmail.text = user.email ?: "No email"

            Glide.with(this)
                .load(user.photoUrl)
                .placeholder(R.drawable.ic_user)
                .into(binding.imgAvatar)

            Log.d(TAG, "Đã load thông tin user: ${user.uid}")

        } catch (e: Exception) {
            Log.e(TAG, "Lỗi khi load thông tin người dùng: ${e.message}", e)
        }
    }

    /** ---------------------- TAB "Posts" ---------------------- */
    private fun loadUserPosts() {
        val uid = auth.currentUser?.uid ?: return
        lifecycleScope.launch {
            try {
                Log.d(TAG, "Đang tải bài đăng của user: $uid ...")
                val feedResult = postRepository.getFeed(limit = 50, currentUserId = uid)

                Log.d(TAG, "Feed trả về ${feedResult.posts.size} bài")

                // 🔹 Lọc theo userId, KHÔNG phải artistId
                val posts = feedResult.posts.filter { it.userId == uid }

                posts.forEachIndexed { index, post ->
                    Log.d(TAG, "[$index] ${post.musicTitle ?: "Không tiêu đề"} | artistId=${post.artistId} | userId=${post.userId}")
                }

                if (posts.isEmpty()) {
                    Log.w(TAG, "Không có bài đăng nào của user $uid")
                    Toast.makeText(context, "Bạn chưa đăng bài nào", Toast.LENGTH_SHORT).show()
                }

                // Hiển thị danh sách bài đăng
                postAdapter.submitData(PagingData.from(posts))
                Log.d(TAG, "Đã hiển thị ${posts.size} bài đăng")

            } catch (e: Exception) {
                Log.e(TAG, "Lỗi khi load bài đăng của user: ${e.message}", e)
                Toast.makeText(context, "Lỗi khi tải bài đăng", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** ---------------------- TAB "Liked" ---------------------- */
    private fun loadLikedPosts() {
        val uid = auth.currentUser?.uid ?: return
        try {
            dbLikes.child(uid).get()
                .addOnSuccessListener { snapshot ->
                    val likedIds = snapshot.children.mapNotNull { it.key }
                    Log.d(TAG, "User $uid đã like ${likedIds.size} bài")

                    lifecycleScope.launch {
                        try {
                            val feedResult = postRepository.getFeed(limit = 100, currentUserId = uid)
                            val likedPosts = feedResult.posts.filter { likedIds.contains(it.songId) }

                            if (likedPosts.isEmpty()) {
                                Log.w(TAG, "Không có bài nào được thích bởi user $uid")
                                Toast.makeText(context, "Chưa có bài nào bạn thích", Toast.LENGTH_SHORT).show()
                            }

                            postAdapter.submitData(PagingData.from(likedPosts))
                            Log.d(TAG, "Đã hiển thị ${likedPosts.size} bài liked")
                        } catch (e: Exception) {
                            Log.e(TAG, "Lỗi khi load bài đã thích: ${e.message}", e)
                            Toast.makeText(context, "Lỗi khi tải bài đã thích", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "Firebase Realtime Database lỗi khi lấy liked posts: ${e.message}", e)
                    Toast.makeText(context, "Không thể tải bài đã thích", Toast.LENGTH_SHORT).show()
                }
        } catch (e: Exception) {
            Log.e(TAG, "Lỗi ngoài khi load liked posts: ${e.message}", e)
        }
    }

    /** ---------------------- Xử lý tương tác người dùng ---------------------- */
    override fun onAddToPlaylistClicked(songId: String) {
        Toast.makeText(context, "Thêm vào playlist: $songId", Toast.LENGTH_SHORT).show()
    }

    override fun onLikeClicked(post: Post, position: Int) {
        val uid = auth.currentUser?.uid ?: return
        lifecycleScope.launch {
            try {
                if (post.isLiked) {
                    postRepository.unlikePost(uid, post.songId)
                    Log.d(TAG, "Đã bỏ thích bài ${post.songId}")
                } else {
                    postRepository.likePost(uid, post.songId)
                    Log.d(TAG, "Đã thích bài ${post.songId}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Lỗi khi like/unlike bài: ${e.message}", e)
            }
        }
    }

    override fun onCommentClicked(post: Post, postUserAvatar: String?) {
        try {
            val dialog = CommentDialogFragment(post.id) // 🟢 Giống HomeFeedFragment
            dialog.show(childFragmentManager, "CommentDialog")
            Log.d(TAG, "Mở bình luận cho bài đăng: ${post.musicTitle}")
        } catch (e: Exception) {
            Log.e(TAG, "Lỗi khi mở bình luận: ${e.message}", e)
            Toast.makeText(context, "Không thể mở bình luận", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onPlayMusicClicked(post: Post) {
        Toast.makeText(context, "Phát nhạc: ${post.musicTitle}", Toast.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
