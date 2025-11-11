package com.example.sonicpost.ui.fragment

import android.app.Dialog
import android.os.Bundle
import android.view.*
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog // THÊM IMPORT
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.sonicpost.R
import com.example.sonicpost.data.Repository.PostRepository
import com.example.sonicpost.data.model.Comment
import com.example.sonicpost.ui.adapter.CommentAdapter
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

// THAY ĐỔI: Triển khai interface của Adapter
class CommentDialogFragment(private val postId: String) : BottomSheetDialogFragment(),
    CommentAdapter.OnCommentLongClickListener {

    private lateinit var recyclerView: RecyclerView
    private lateinit var edtComment: EditText
    private lateinit var btnSend: ImageView

    private lateinit var tvTitleInt: TextView
    private lateinit var adapter: CommentAdapter
    private val commentList = mutableListOf<Comment>()

    // Sử dụng repository mới
    private val postRepository = PostRepository()
    private val auth = FirebaseAuth.getInstance()

    override fun onStart() {
        super.onStart()
        // Lấy dialog hiện tại và ép kiểu về BottomSheetDialog
        val dialog = dialog as? BottomSheetDialog
        // Lấy view bottom sheet từ dialog
        val bottomSheet =
            dialog?.findViewById<FrameLayout>(com.google.android.material.R.id.design_bottom_sheet)

        bottomSheet?.let { sheet ->
            // Lấy behavior của bottom sheet
            val behavior = BottomSheetBehavior.from(sheet)

            // Thiết lập chiều cao mong muốn. Ví dụ: 70% chiều cao màn hình
            val displayMetrics = resources.displayMetrics
            val height = (displayMetrics.heightPixels * 0.7).toInt()

            // Đặt chiều cao cho view
            sheet.layoutParams.height = height

            // Mở rộng bottom sheet ngay khi hiển thị
            behavior.state = BottomSheetBehavior.STATE_EXPANDED

            // Ngăn người dùng kéo xuống để ẩn nếu muốn cố định chiều cao
            // behavior.isHideable = false
        }
    }


    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.dialog_comment, container, false)
        recyclerView = view.findViewById(R.id.recyclerComments)
        edtComment = view.findViewById(R.id.edtComment)
        btnSend = view.findViewById(R.id.btnSend)
        tvTitleInt = view.findViewById(R.id.tvTitle)


        // THAY ĐỔI: Truyền 'this' (Fragment) làm listener
        adapter = CommentAdapter(commentList, viewLifecycleOwner.lifecycleScope, this)
        recyclerView.layoutManager = LinearLayoutManager(context).apply {
            stackFromEnd = false
        }
        recyclerView.adapter = adapter

        setupCommentsObserver() // Bắt đầu lắng nghe
        setupSendButton()

        return view
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

    }

    private fun setupSendButton() {
        btnSend.setOnClickListener {
            val text = edtComment.text.toString().trim()
            if (text.isNotEmpty()) {
                val user = auth.currentUser
                if (user == null) {
                    Toast.makeText(context, "Vui lòng đăng nhập", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                // Tạo đối tượng Comment mới (không cần commentId ở đây)
                // Quy tắc của bạn sẽ validate 'userName'
                val newComment = Comment(
                    userId = auth.currentUser?.uid ?: "",
                    userName = auth.currentUser?.displayName ?: "Ẩn danh", // Thêm userName
                    text = text,
                    createdAt = System.currentTimeMillis() // Quy tắc của bạn yêu cầu .isNumber()
                )

                // Gửi lên thông qua Repository
                lifecycleScope.launch {
                    val success = postRepository.addComment(postId, newComment)
                    if (success) {
                        edtComment.text.clear()
                        // Không cần cập nhật list thủ công vì Flow sẽ tự động làm điều đó
                    } else {
                        Toast.makeText(context, "Gửi thất bại", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun setupCommentsObserver() {
        // Sử dụng repeatOnLifecycle để lắng nghe Flow một cách an toàn
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                postRepository.getCommentsFlow(postId).collect { comments ->
                    commentList.clear()
                    commentList.addAll(comments)
                    adapter.notifyDataSetChanged()
                    tvTitleInt.text = "Bình luận (${commentList.size})"
                }
            }
        }
    }

    // THÊM: Hàm override từ interface
    override fun onCommentLongClick(comment: Comment) {
        val currentUser = auth.currentUser

        // Chỉ chủ sở hữu bình luận mới được xóa
        // Quy tắc của bạn cũng đã bảo vệ điều này ở phía server
        if (currentUser == null || currentUser.uid != comment.userId) {
            //Toast.makeText(context, "Bạn không thể xóa bình luận này", Toast.LENGTH_SHORT).show()
            return
        }

        // Hiển thị dialog xác nhận
        AlertDialog.Builder(requireContext())
            .setTitle("Xóa bình luận")
            .setMessage("Bạn có chắc chắn muốn xóa bình luận này không?")
            .setPositiveButton("Xóa") { dialog, _ ->
                deleteComment(comment)
                dialog.dismiss()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun deleteComment(comment: Comment) {
        if (comment.commentId.isBlank()) {
            Toast.makeText(context, "Lỗi: Không tìm thấy ID bình luận", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch {
            val success = postRepository.deleteComment(postId, comment.commentId)
            if (success) {
                Toast.makeText(context, "Đã xóa bình luận", Toast.LENGTH_SHORT).show()
                // Flow sẽ tự động cập nhật lại danh sách
            } else {
                Toast.makeText(context, "Xóa thất bại", Toast.LENGTH_SHORT).show()
            }
        }
    }
}