package com.example.sonicpost.ui.fragment

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import com.bumptech.glide.Glide
import com.example.sonicpost.R
import com.example.sonicpost.data.Repository.FirebaseManager
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class AddPostFragment : Fragment() {

    private var audioUri: Uri? = null
    private var coverUri: Uri? = null

    // Views
    private lateinit var btnUploadFile: View
    private lateinit var btnUploadCover: View
    private lateinit var tvFileName: TextView
    private lateinit var tvCoverName: TextView
    private lateinit var imgCoverPreview: ImageView
    private lateinit var etCaption: EditText
    private lateinit var btnPost: Button
    private lateinit var progressBar: ProgressBar

    private val storage = FirebaseStorage.getInstance()
    private val firestore: FirebaseFirestore = FirebaseManager.firestoreDb
    private val auth = FirebaseAuth.getInstance()

    private val pickAudioLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let {
                audioUri = it
                tvFileName.text = it.lastPathSegment ?: "audio_selected"
            }
        }
    }

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let {
                coverUri = it
                tvCoverName.text = it.lastPathSegment ?: "image_selected"
                imgCoverPreview.visibility = View.VISIBLE
                Glide.with(requireContext()).load(it).into(imgCoverPreview)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.activity_add_post, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        btnUploadFile = view.findViewById(R.id.btnUploadFile)
        btnUploadCover = view.findViewById(R.id.btnUploadCover)
        tvFileName = view.findViewById(R.id.tvFileName)
        tvCoverName = view.findViewById(R.id.tvCoverName)
        imgCoverPreview = view.findViewById(R.id.imgCoverPreview)
        etCaption = view.findViewById(R.id.etCaption)
        btnPost = view.findViewById(R.id.btnPost)
        progressBar = view.findViewById(R.id.progressBar)

        progressBar.visibility = View.GONE

        btnUploadFile.setOnClickListener {
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "audio/*" }
            pickAudioLauncher.launch(Intent.createChooser(intent, "Chọn file nhạc"))
        }

        btnUploadCover.setOnClickListener {
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }
            pickImageLauncher.launch(Intent.createChooser(intent, "Chọn ảnh bìa"))
        }

        btnPost.setOnClickListener { checkTermsAndUpload() }
    }

    /**
     * ✅ Kiểm tra xem người dùng đã đồng ý điều khoản chưa.
     * Nếu chưa -> Hiển thị hộp thoại điều khoản.
     */
    private fun checkTermsAndUpload() {
        val prefs = requireContext().getSharedPreferences("user_prefs", Context.MODE_PRIVATE)
        val accepted = prefs.getBoolean("terms_accepted", false)

        if (!accepted) {
            // Inflate layout tùy chỉnh
            val dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_terms_of_service, null)

            // Tìm các view trong layout tùy chỉnh
            val cbAgree = dialogView.findViewById<CheckBox>(R.id.cbAgree)
            val btnAccept = dialogView.findViewById<Button>(R.id.btnAccept)
            val btnDecline = dialogView.findViewById<Button>(R.id.btnDecline)
            val tvTermsContent = dialogView.findViewById<TextView>(R.id.tvTermsContent)

            // Lấy nội dung từ strings.xml và hiển thị
            // (Chúng ta làm điều này để hỗ trợ định dạng HTML như <B>)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                tvTermsContent.text = android.text.Html.fromHtml(getString(R.string.full_terms_content), android.text.Html.FROM_HTML_MODE_LEGACY)
            } else {
                @Suppress("DEPRECATION")
                tvTermsContent.text = android.text.Html.fromHtml(getString(R.string.full_terms_content))
            }

            // Xây dựng Dialog
            val dialog = AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .setCancelable(false)
                .create()

            // Vô hiệu hóa nút đồng ý lúc đầu
            btnAccept.isEnabled = false

            // Bật/tắt nút đồng ý dựa trên checkbox
            cbAgree.setOnCheckedChangeListener { _, isChecked ->
                btnAccept.isEnabled = isChecked
            }

            // Xử lý khi nhấn Từ chối
            btnDecline.setOnClickListener {
                dialog.dismiss()
                Toast.makeText(requireContext(), "Bạn cần đồng ý điều khoản để đăng bài", Toast.LENGTH_SHORT).show()
            }

            // Xử lý khi nhấn Đồng ý
            btnAccept.setOnClickListener {
                // Lưu lại là người dùng đã đồng ý
                prefs.edit().putBoolean("terms_accepted", true).apply()
                dialog.dismiss()
                uploadPost() // 🔹 Sau khi đồng ý thì cho phép đăng
            }

            // Hiển thị dialog
            dialog.show()

        } else {
            // Nếu đã đồng ý từ trước, tiến hành đăng bài luôn
            uploadPost()
        }
    }

    private fun uploadPost() {
        val user = auth.currentUser
        val caption = etCaption.text.toString().trim()

        if (user == null) {
            Toast.makeText(requireContext(), "Bạn cần đăng nhập để đăng bài", Toast.LENGTH_SHORT).show()
            return
        }
        if (audioUri == null) {
            Toast.makeText(requireContext(), "Vui lòng chọn file nhạc", Toast.LENGTH_SHORT).show()
            return
        }

        btnPost.isEnabled = false
        btnPost.text = "Đang đăng..."
        progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val userId = user.uid

                val newSongRef = firestore.collection("songs").document()
                val songId = newSongRef.id

                // Upload nhạc
                val audioRef = storage.reference.child("music/$userId/$songId.mp3")
                audioRef.putFile(audioUri!!).await()
                val audioUrl = audioRef.downloadUrl.await().toString()

                // Upload ảnh bìa (nếu có)
                var coverUrl = ""
                if (coverUri != null) {
                    val coverRef = storage.reference.child("photoMusic/$userId/$songId.jpg")
                    coverRef.putFile(coverUri!!).await()
                    coverUrl = coverRef.downloadUrl.await().toString()
                }

                // Lấy hoặc tạo artistId
                val artistSnapshot = firestore.collection("artists")
                    .whereEqualTo("userId", userId)
                    .get()
                    .await()

                val artistId = if (artistSnapshot.isEmpty) {
                    val newArtistRef = firestore.collection("artists").document()
                    val newArtist = mapOf(
                        "userId" to userId,
                        "displayName" to (user.displayName ?: "Unknown Artist"),
                        "createdAt" to Timestamp.now()
                    )
                    newArtistRef.set(newArtist).await()
                    newArtistRef.id
                } else {
                    artistSnapshot.documents.first().id
                }

                val song = mapOf(
                    "title" to (tvFileName.text.toString().takeIf { it.isNotBlank() } ?: "Untitled"),
                    "text" to caption,
                    "photoUrl" to coverUrl,
                    "fileUrl" to audioUrl,
                    "artistId" to artistId,
                    "createAt" to Timestamp.now()
                )

                newSongRef.set(song).await()

                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "Đăng bài thành công", Toast.LENGTH_SHORT).show()
                    resetForm()

                    parentFragmentManager.commit {
                        replace(R.id.fragment_container, HomeFeedFragment())
                        addToBackStack(null)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(requireContext(), "Lỗi: ${e.message}", Toast.LENGTH_LONG).show()
                    btnPost.isEnabled = true
                    btnPost.text = "Post Song"
                    progressBar.visibility = View.GONE
                }
            }
        }
    }

    private fun resetForm() {
        etCaption.setText("")
        tvFileName.text = "Chọn file nhạc (MP3, WAV...)"
        tvCoverName.text = "Chọn ảnh bìa (JPG, PNG)"
        imgCoverPreview.visibility = View.GONE
        audioUri = null
        coverUri = null
        btnPost.isEnabled = true
        btnPost.text = "Post Song"
        progressBar.visibility = View.GONE
    }
}