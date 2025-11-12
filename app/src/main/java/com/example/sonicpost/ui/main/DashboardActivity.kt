package com.example.sonicpost.ui.main

import android.os.Bundle
import android.util.Log // 🆕 Thêm import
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
// 🆕 Import các lớp cần thiết
import com.example.sonicpost.data.Repository.ArtistRepository
import com.example.sonicpost.data.Repository.UserIdAlreadyLinkedException
import com.example.sonicpost.data.Repository.UserRepository
import com.example.sonicpost.data.model.Artist
import com.example.sonicpost.ui.fragment.HomeFeedFragment
import com.example.sonicpost.viewmodel.MusicPlayerViewModel
import com.example.sonicpost.ui.fragment.LibraryFragment
import com.example.sonicpost.ui.fragment.MiniPlayerFragment
import com.example.sonicpost.ui.fragment.TestFragment
import com.example.sonicpost.utils.ShakeControlManager
import com.example.sonicpost2.ui.fragment.SearchFragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth // 🆕 Giả sử bạn dùng Firebase Auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DashboardActivity : AppCompatActivity() {
    private val viewModel: MusicPlayerViewModel by viewModels()
    private var miniPlayerContainer: FrameLayout? = null
    private var bottomNavigationView: BottomNavigationView? = null
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    private var isUserAlreadyArtist: Boolean = false

    // Khởi tạo artistRepository.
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
        lifecycleScope.launch {
            delay(1000)
            ShakeControlManager.initializeFromPreferences(
                this@DashboardActivity,
                viewModel.getMediaController()
            )
        }

        setupBottomNavigation()
        setupObservers()
        lifecycleScope.launch {
            delay(1000)
            ShakeControlManager.initializeFromPreferences(
                this@DashboardActivity,
                viewModel.getMediaController()
            )
        }

        // (Code kiểm tra Artist)
        lifecycleScope.launch {
            val currentUserId = auth.currentUser?.uid
            if (currentUserId == null) {
                Log.w("DashboardActivity", "Không có user ID, không thể kiểm tra nghệ sĩ")
                return@launch // Thoát sớm
            }

            Log.d("DashboardActivity", "Đang kiểm tra nghệ sĩ cho User ID: $currentUserId")

            // Bước 1: Luôn kiểm tra xem nghệ sĩ đã tồn tại chưa
            val artistResult = artistRepository.getArtistByUserId(currentUserId)

            artistResult.onSuccess { existingArtist ->
                if (existingArtist != null) {
                    // ---- TRƯỜNG HỢP 1: NGHỆ SĨ ĐÃ TỒN TẠI ----
                    Log.d("DashboardActivity", "Nghệ sĩ đã tồn tại: ${existingArtist.name}. Sẽ không tạo mới.")
                    isUserAlreadyArtist = true
                } else {
                    // ---- TRƯỜNG HỢP 2: NGHỆ SĨ CHƯA TỒN TẠI ----
                    Log.d("DashboardActivity", "Không tìm thấy nghệ sĩ. Tiến hành tạo mới...")
                    isUserAlreadyArtist = false

                    // Lấy thông tin user để tạo nghệ sĩ
                    val user = userRepository.getUserById(currentUserId)
                    if (user != null && user.name.isNotEmpty()) {

                        // Tiến hành tạo nghệ sĩ
                        val newArtist = Artist(name = user.name, bio = "", userId = currentUserId)
                        val createResult = artistRepository.createArtistForUser(newArtist)

                        createResult.onSuccess { artistId ->
                            Log.d("DashboardActivity", "Tạo nghệ sĩ mới thành công với ID: $artistId")
                        }
                        createResult.onFailure { createException ->

                            Log.e("DashboardActivity", "Lỗi khi tạo nghệ sĩ dù đã kiểm tra: ", createException)
                        }

                    } else {
                        Log.w("DashboardActivity", "Không tìm thấy user hoặc tên rỗng, không thể tạo nghệ sĩ.")
                    }
                }
            }

            artistResult.onFailure { getException ->
                // Lỗi khi *kiểm tra* (ví dụ: mất mạng)
                Log.e("DashboardActivity", "Lỗi khi gọi getArtistByUserId: ", getException)
            }
        }
    }

    // *** 🗲 THÊM HÀM onResume ĐỂ SỬA LỖI ***
    override fun onResume() {
        super.onResume()
        // Cập nhật controller mỗi khi quay lại Dashboard
        // Điều này đảm bảo ShakeService luôn có controller mới nhất
        ShakeControlManager.updateMediaController(viewModel.getMediaController())
    }
    // *** KẾT THÚC THÊM ***


    private fun setupBottomNavigation() {
        bottomNavigationView?.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.home -> {
                    loadFragment(HomeFeedFragment(), R.id.fragment_container)
                    true
                }
                R.id.library ->{
                    loadFragment(LibraryFragment(), R.id.fragment_container)
                    true
                }
                R.id.search -> {
                    loadFragment(SearchFragment(), R.id.fragment_container)
                    true
                }
                else -> false
            }
        }
    }

    private fun loadFragment(fragment: Fragment, containerId: Int) {
        // ... (code không đổi)
        supportFragmentManager.beginTransaction()
            .replace(containerId, fragment)
            .commit()
    }

    private fun setupObservers() {
        lifecycleScope.launch {
            viewModel.currentSong.collectLatest { metadata ->
                if (metadata != null) {
                    showMiniPlayer()
                } else {
                    hideMiniPlayer()
                }
            }
        }
    }

    private fun showMiniPlayer() {

        val existing = supportFragmentManager.findFragmentById(R.id.mini_player_container)
        if (existing == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.mini_player_container, MiniPlayerFragment())
                .commitNow()
        }
        miniPlayerContainer?.visibility = View.VISIBLE
    }

    fun hideMiniPlayer() {
        miniPlayerContainer?.visibility = View.GONE
        supportFragmentManager.findFragmentById(R.id.mini_player_container)?.let { fragment ->
            supportFragmentManager.beginTransaction()
                .remove(fragment)
                .commitNow()
        }
    }
}