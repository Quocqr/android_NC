package com.example.sonicpost.ui.main

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.sonicpost.R
import com.example.sonicpost.data.Repository.ArtistRepository
import com.example.sonicpost.data.Repository.UserRepository
import com.example.sonicpost.data.model.Artist
import com.example.sonicpost.ui.fragment.HomeFeedFragment
import com.example.sonicpost.ui.fragment.LibraryFragment
import com.example.sonicpost.ui.fragment.MiniPlayerFragment
import com.example.sonicpost.ui.fragment.ProfileFragment
import com.example.sonicpost.ui.fragment.AddPostFragment
import com.example.sonicpost.viewmodel.MusicPlayerViewModel
import com.example.sonicpost2.ui.fragment.SearchFragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DashboardActivity : AppCompatActivity() {
    private val viewModel: MusicPlayerViewModel by viewModels()
    private var miniPlayerContainer: FrameLayout? = null
    private var bottomNavigationView: BottomNavigationView? = null

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private var isUserAlreadyArtist: Boolean = false

    private val artistRepository = ArtistRepository()
    private val userRepository: UserRepository = UserRepository()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_dashboard)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        miniPlayerContainer = findViewById(R.id.mini_player_container)
        bottomNavigationView = findViewById(R.id.bottomNavigationView)

        viewModel.initializeController(applicationContext)

        if (savedInstanceState == null) {
            loadFragment(HomeFeedFragment(), R.id.fragment_container)
        }

        setupBottomNavigation()
        setupObservers()
        checkAndCreateArtist()
    }

    /** Xử lý bottom navigation */
    private fun setupBottomNavigation() {
        bottomNavigationView?.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.home -> {
                    loadFragment(HomeFeedFragment(), R.id.fragment_container)
                    true
                }
                R.id.library -> {
                    loadFragment(LibraryFragment(), R.id.fragment_container)
                    true
                }
                R.id.add_post -> {
                    loadFragment(AddPostFragment(), R.id.fragment_container)
                    true
                }
                R.id.search -> {
                    loadFragment(SearchFragment(), R.id.fragment_container)
                    true
                }
                R.id.account -> {
                    loadFragment(ProfileFragment(), R.id.fragment_container)
                    true
                }
                else -> false
            }
        }
    }

    /** Nạp fragment vào container */
    private fun loadFragment(fragment: Fragment, containerId: Int) {
        supportFragmentManager.beginTransaction()
            .replace(containerId, fragment)
            .commit()
    }

    /** Quan sát player */
    private fun setupObservers() {
        lifecycleScope.launch {
            viewModel.currentSong.collectLatest { metadata ->
                if (metadata != null) showMiniPlayer() else hideMiniPlayer()
            }
        }
    }

    /** Hiển thị mini player */
    private fun showMiniPlayer() {
        val existing = supportFragmentManager.findFragmentById(R.id.mini_player_container)
        if (existing == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.mini_player_container, MiniPlayerFragment())
                .commitNow()
        }
        miniPlayerContainer?.visibility = View.VISIBLE
    }

    /** Ẩn mini player */
    fun hideMiniPlayer() {
        miniPlayerContainer?.visibility = View.GONE
        supportFragmentManager.findFragmentById(R.id.mini_player_container)?.let { fragment ->
            supportFragmentManager.beginTransaction()
                .remove(fragment)
                .commitNow()
        }
    }

    /** Kiểm tra & tạo nghệ sĩ nếu cần */
    private fun checkAndCreateArtist() {
        lifecycleScope.launch {
            val currentUserId = auth.currentUser?.uid ?: return@launch

            Log.d("DashboardActivity", "Đang kiểm tra nghệ sĩ cho User ID: $currentUserId")
            val artistResult = artistRepository.getArtistByUserId(currentUserId)

            artistResult.onSuccess { existingArtist ->
                if (existingArtist != null) {
                    isUserAlreadyArtist = true
                } else {
                    val user = userRepository.getUserById(currentUserId)
                    if (user != null && user.name.isNotEmpty()) {
                        val newArtist = Artist(name = user.name, bio = "", userId = currentUserId)
                        val createResult = artistRepository.createArtistForUser(newArtist)
                        createResult.onSuccess {
                            Log.d("DashboardActivity", "Tạo nghệ sĩ mới thành công.")
                        }
                        createResult.onFailure {
                            Log.e("DashboardActivity", "Lỗi khi tạo nghệ sĩ", it)
                        }
                    }
                }
            }
        }
    }
}