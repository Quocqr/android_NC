package com.example.sonicpost.ui.fragment

import android.app.Dialog
import android.os.Bundle
import android.util.Log
import android.view.*
import android.widget.EditText
import android.widget.ImageView
import androidx.fragment.app.DialogFragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.sonicpost.R
import com.example.sonicpost.ui.adapter.CommentAdapter
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.util.*

class CommentDialogFragment(private val postId: String) : DialogFragment() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var edtComment: EditText
    private lateinit var btnSend: ImageView
    private lateinit var adapter: CommentAdapter
    private val commentList = mutableListOf<Map<String, Any>>()
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            attributes.windowAnimations = R.style.DialogAnimation
            setGravity(Gravity.BOTTOM)
        }
        return dialog
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            (resources.displayMetrics.heightPixels * 0.7).toInt()
        )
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

        adapter = CommentAdapter(commentList)
        recyclerView.layoutManager = LinearLayoutManager(context)
        recyclerView.adapter = adapter

        loadComments()
        setupSendButton()

        return view
    }

    // ✅ Gửi comment lên Firestore
    private fun setupSendButton() {
        btnSend.setOnClickListener {
            val text = edtComment.text.toString().trim()
            if (text.isNotEmpty()) {
                val user = auth.currentUser
                val newComment = mapOf(
                    "text" to text,
                    "userName" to (user?.displayName ?: "Ẩn danh"),
                    "userId" to (user?.uid ?: "unknown"),
                    "createdAt" to Date()
                )

                firestore.collection("post")
                    .document(postId)
                    .collection("comments")
                    .add(newComment)
                    .addOnSuccessListener {
                        edtComment.text.clear()
                        Log.d("CommentDialog", "Thêm comment thành công!")
                    }
                    .addOnFailureListener { e ->
                        Log.e("CommentDialog", "Lỗi khi thêm comment", e)
                    }
            }
        }
    }

    // ✅ Lắng nghe & tải dữ liệu comment theo thời gian thực
    private fun loadComments() {
        firestore.collection("post")
            .document(postId)
            .collection("comments")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("CommentDialog", "❌ Lỗi load comment", error)
                    return@addSnapshotListener
                }

                if (snapshot == null || snapshot.isEmpty) {
                    Log.d("CommentDialog", "⚠️ Không có comment nào trong postId: $postId")
                    commentList.clear()
                    adapter.notifyDataSetChanged()
                    return@addSnapshotListener
                }

                Log.d("CommentDialog", "✅ Số comment tải được: ${snapshot.size()}")

                commentList.clear()
                for (doc in snapshot.documents) {
                    val comment = mapOf(
                        "userId" to (doc.getString("userId") ?: ""),
                        "userName" to (doc.getString("userName") ?: "Ẩn danh"),
                        "text" to (doc.getString("text") ?: "")
                    )
                    Log.d("CommentDialog", "➡️ Comment: $comment")
                    commentList.add(comment)
                }

                adapter.notifyDataSetChanged()
                recyclerView.scrollToPosition(commentList.size - 1)
            }
    }
}
