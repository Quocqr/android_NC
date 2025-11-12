package com.example.sonicpost.utils

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.example.sonicpost.data.model.Post
import com.example.sonicpost.data.Repository.PostRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot

class PostPagingSource(
    private val repository: PostRepository,
    private val currentUserId: String?
) : PagingSource<DocumentSnapshot, Post>() { // Key là DocumentSnapshot, Value là Post

    override suspend fun load(params: LoadParams<DocumentSnapshot>): LoadResult<DocumentSnapshot, Post> {
        return try {
            // Lấy key (trang) để tải. Nếu là lần đầu (params.key == null) thì startAfter là null
            val currentPageKey = params.key

            // Gọi hàm getFeed đ
            val result = repository.getFeed(
                limit = params.loadSize,
                startAfter = currentPageKey,
                currentUserId = currentUserId
            )

            val posts = result.posts
            // Lấy document cuối cùng từ snapshot
            val lastVisibleSnapshot = result.lastVisibleSnapshot?.documents?.lastOrNull()

            LoadResult.Page(
                data = posts,
                prevKey = null, // Chúng ta chỉ cuộn tiến, không cuộn lùi
                nextKey = if (posts.isEmpty()) null else lastVisibleSnapshot
            )
        } catch (e: Exception) {
            LoadResult.Error(e)
        }
    }

    override fun getRefreshKey(state: PagingState<DocumentSnapshot, Post>): DocumentSnapshot? {
        return null // Mặc định là null để bắt đầu lại từ đầu
    }
}