package com.example.sonicpost.viewmodel // Tạo package mới nếu cần

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.example.sonicpost.data.model.Post
import com.example.sonicpost.data.Repository.PostRepository
import com.example.sonicpost.utils.PostPagingSource
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.Flow

class HomeFeedViewModel : ViewModel() {

    private val repository = PostRepository()
    private val currentUserId = FirebaseAuth.getInstance().currentUser?.uid

    //  Tải 10 item mỗi lần
    private val pagingConfig = PagingConfig(pageSize = 10, enablePlaceholders = false)

    // Đây là dòng chảy  (Flow)
    val feedFlow: Flow<PagingData<Post>> = Pager(
        config = pagingConfig,

        pagingSourceFactory = { PostPagingSource(repository, currentUserId) }
    ).flow
        .cachedIn(viewModelScope) // Đây chính là ViewModel Caching!
    // .cachedIn() giữ dữ liệu ngay cả khi Fragment bị huỷ view
}