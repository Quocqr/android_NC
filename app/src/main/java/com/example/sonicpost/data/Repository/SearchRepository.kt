package com.example.sonicpost.data.Repository

import com.example.sonicpost.data.data.Post
import com.example.sonicpost.data.model.Song
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class SearchRepository @Inject constructor() {

    private val db = FirebaseFirestore.getInstance()

    suspend fun searchAll(query: String): SearchResult {
        if (query.isEmpty()) return SearchResult()

        val searchText = query.trim().lowercase()

        return try {
            // Tìm kiếm Posts
            val allPosts = db.collection("post")
                .limit(50) // Lấy 50 posts gần nhất
                .get()
                .await()
                .toObjects(Post::class.java)

            // Filter posts ở client
            val filteredPosts = allPosts.filter { post ->
                (post.musicTitle?.lowercase()?.contains(searchText) == true) ||
                        (post.artist?.lowercase()?.contains(searchText) == true) ||
                        (post.caption?.lowercase()?.contains(searchText) == true) ||
                        (post.userName?.lowercase()?.contains(searchText) == true)
            }.take(10)

            // Tìm kiếm Songs
            val allSongs = db.collection("songs")
                .limit(50)
                .get()
                .await()
                .toObjects(Song::class.java)

            // Filter songs ở client
            val filteredSongs = allSongs.filter { song ->
                song.title.lowercase().contains(searchText)
            }.take(10)

            SearchResult(
                posts = filteredPosts,
                songs = filteredSongs
            )
        } catch (e: Exception) {
            e.printStackTrace()
            SearchResult()
        }
    }
}

data class SearchResult(
    val posts: List<Post> = emptyList(),
    val songs: List<Song> = emptyList()
)