package com.example.sonicpost2.ui.fragment

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.sonicpost.R
import com.example.sonicpost.data.data.Post
import com.example.sonicpost.data.model.Song
import com.example.sonicpost.data.repository.SearchRepository
import com.example.sonicpost.viewmodel.MusicPlayerViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SearchFragment : Fragment() {

    private lateinit var searchEditText: EditText
    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyStateText: TextView
    private lateinit var loadingIndicator: ProgressBar

    private val searchRepository = SearchRepository()
    private val musicPlayerViewModel: MusicPlayerViewModel by activityViewModels()

    private var searchJob: Job? = null
    private val searchAdapter = SearchAdapter()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_search, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        searchEditText = view.findViewById(R.id.searchEditText)
        recyclerView = view.findViewById(R.id.searchResultsRecyclerView)
        emptyStateText = view.findViewById(R.id.emptyStateText)
        loadingIndicator = view.findViewById(R.id.loadingIndicator)

        // Kết nối ViewModel với Service
        musicPlayerViewModel.initializeController(requireContext())

        setupRecyclerView()
        setupSearchListener()
    }

    private fun setupRecyclerView() {
        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = searchAdapter
    }

    private fun setupSearchListener() {
        searchEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                val query = s.toString().trim()
                if (query.length >= 2) {
                    performSearchWithDebounce(query)
                } else {
                    searchAdapter.clearResults()
                    updateEmptyState()
                }
            }
        })
    }

    private fun performSearchWithDebounce(query: String) {
        searchJob?.cancel()
        searchJob = CoroutineScope(Dispatchers.Main).launch {
            loadingIndicator.isVisible = true

            delay(500) // Debounce 500ms

            if (!isNetworkAvailable()) {
                Toast.makeText(requireContext(), "Không có kết nối mạng", Toast.LENGTH_SHORT).show()
                loadingIndicator.isVisible = false
                return@launch
            }

            val result = kotlin.runCatching {
                searchRepository.searchAll(query)
            }

            loadingIndicator.isVisible = false

            result.onSuccess { searchResult ->
                searchAdapter.submitResults(searchResult)
                updateEmptyState()
            }

            result.onFailure { error ->
                Toast.makeText(requireContext(), "Lỗi tìm kiếm: ${error.message}", Toast.LENGTH_SHORT).show()
                error.printStackTrace()
            }
        }
    }

    private fun updateEmptyState() {
        val hasResults = searchAdapter.itemCount > 0
        emptyStateText.isVisible = !hasResults
        recyclerView.isVisible = hasResults

        if (!hasResults && searchEditText.text.isNotEmpty()) {
            emptyStateText.text = "Không tìm thấy kết quả"
        } else {
            emptyStateText.text = "Nhập từ khóa để tìm kiếm"
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val connectivityManager = requireContext().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val activeNetwork = connectivityManager.getNetworkCapabilities(network) ?: return false

        return when {
            activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> true
            activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> true
            activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> true
            else -> false
        }
    }

    private inner class SearchAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        private val items = mutableListOf<Any>()

        fun submitResults(result: com.example.sonicpost.data.repository.SearchResult) {
            items.clear()

            if (result.posts.isNotEmpty()) {
                items.add("Bài viết")
                items.addAll(result.posts)
            }

            if (result.songs.isNotEmpty()) {
                items.add("Bài hát")
                items.addAll(result.songs)
            }

            notifyDataSetChanged()
        }

        fun clearResults() {
            items.clear()
            notifyDataSetChanged()
        }

        override fun getItemViewType(position: Int): Int {
            return when (items[position]) {
                is String -> 0
                is Post -> 1
                is Song -> 2
                else -> -1
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            return when (viewType) {
                0 -> HeaderViewHolder(inflater.inflate(android.R.layout.simple_list_item_1, parent, false))
                1 -> PostViewHolder(inflater.inflate(R.layout.item_search_result, parent, false))
                2 -> SongViewHolder(inflater.inflate(R.layout.item_search_result, parent, false))
                else -> throw IllegalArgumentException("Unknown view type")
            }
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (holder) {
                is HeaderViewHolder -> holder.bind(items[position] as String)
                is PostViewHolder -> holder.bind(items[position] as Post)
                is SongViewHolder -> holder.bind(items[position] as Song)
            }
        }

        override fun getItemCount() = items.size

        private inner class HeaderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val text: TextView = itemView.findViewById(android.R.id.text1)
            fun bind(header: String) {
                text.text = header
                text.setTextColor(0xFF666666.toInt())
                text.textSize = 18f
                text.setPadding(16, 24, 16, 8)
            }
        }

        private inner class PostViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val imgThumb: ImageView = itemView.findViewById(R.id.img_search_thumb)
            private val tvTitle: TextView = itemView.findViewById(R.id.tv_search_title)
            private val tvSubtitle: TextView = itemView.findViewById(R.id.tv_search_subtitle)

            fun bind(post: Post) {
                tvTitle.text = post.musicTitle ?: "Bài viết"
                tvSubtitle.text = "Bài viết • ${post.artist ?: post.userName}"

                Glide.with(requireContext())
                    .load(post.imageUrl)
                    .placeholder(R.drawable.ic_music_placeholder)
                    .into(imgThumb)

                itemView.setOnClickListener {
                    // Phát nhạc ngay nếu có musicUrl
                    if (!post.musicUrl.isNullOrEmpty() && !post.musicTitle.isNullOrEmpty()) {
                        val song = Song(
                            songId = post.id,
                            title = post.musicTitle ?: "",
                            artistId = post.artist ?: "",
                            fileUrl = post.musicUrl ?: "",
                            photoUrl = post.imageUrl ?: ""
                        )
                        musicPlayerViewModel.playSong(song)
                        Toast.makeText(requireContext(), "Đang phát: ${post.musicTitle}", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(requireContext(), "Bài viết không có nhạc", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        private inner class SongViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val imgThumb: ImageView = itemView.findViewById(R.id.img_search_thumb)
            private val tvTitle: TextView = itemView.findViewById(R.id.tv_search_title)
            private val tvSubtitle: TextView = itemView.findViewById(R.id.tv_search_subtitle)

            fun bind(song: Song) {
                tvTitle.text = song.title
                tvSubtitle.text = "Bài hát"

                Glide.with(requireContext())
                    .load(song.photoUrl)
                    .placeholder(R.drawable.ic_music_note)
                    .into(imgThumb)

                itemView.setOnClickListener {
                    // Phát nhạc ngay
                    musicPlayerViewModel.playSong(song)
                    Toast.makeText(requireContext(), "Đang phát: ${song.title}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}