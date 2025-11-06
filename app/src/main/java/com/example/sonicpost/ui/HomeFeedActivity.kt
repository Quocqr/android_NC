//package com.example.sonicpost.ui
//
//import android.os.Bundle
//import androidx.appcompat.app.AppCompatActivity
//import androidx.recyclerview.widget.LinearLayoutManager
//import com.example.sonicpost.data.Repository.PostRepository
//import com.example.sonicpost.databinding.FragmentHomeFeedBinding
//import com.example.sonicpost.data.model.Post
//import com.example.sonicpost.ui.adapter.PostAdapter
//import com.google.firebase.auth.FirebaseAuth
//import com.google.firebase.firestore.FirebaseFirestore
//import com.google.firebase.firestore.Query
//
//class HomeFeedActivity : AppCompatActivity() {
//
//    private lateinit var binding: FragmentHomeFeedBinding
//    private lateinit var adapter: PostAdapter
//    private val db = FirebaseFirestore.getInstance()
//    private val postRepository = PostRepository()
//    private val posts = mutableListOf<Post>()
//    private val currentUserId = FirebaseAuth.getInstance().currentUser?.uid
//
//    override fun onCreate(savedInstanceState: Bundle?) {
//        super.onCreate(savedInstanceState)
//        binding = FragmentHomeFeedBinding.inflate(layoutInflater)
//        setContentView(binding.root)
//
//        adapter = PostAdapter(this, posts,)
//        binding.recyclerPosts.layoutManager = LinearLayoutManager(this)
//        binding.recyclerPosts.adapter = adapter
//
//        binding.swipeRefresh.setOnRefreshListener { loadPosts() }
//
//        loadPosts()
//    }
//
//    private fun loadPosts() {
//        binding.swipeRefresh.isRefreshing = true
//        db.collection("post")
//            .orderBy("createdAt", Query.Direction.DESCENDING)
//            .get()
//            .addOnSuccessListener { result ->
//                posts.clear()
//                for (doc in result) {
//                    val post = doc.toObject(Post::class.java)
//                    posts.add(post)
//                }
//                adapter.notifyDataSetChanged()
//                binding.swipeRefresh.isRefreshing = false
//            }
//            .addOnFailureListener {
//                binding.swipeRefresh.isRefreshing = false
//            }
//    }
//}
