package com.example.sonicpost.ui.fragment

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.fragment.app.DialogFragment
import com.example.sonicpost.R
import com.example.sonicpost.data.data.BasicPlaylist
import com.example.sonicpost.ui.adapter.DialogPlaylistAdapter // *** IMPORT MỚI ***

// *** CẬP NHẬT INTERFACE ***
interface AddToPlaylistListener {

    fun onPlaylistSelected(playlistId: String, songId: String)

    fun onNewPlaylistCreated(playlistName: String, songId: String)

}


class AddToPlaylistDialog(
    private val songIdToAdd: String
) : DialogFragment() {

    private var existingPlaylists: List<BasicPlaylist> = emptyList()
    private var listener: AddToPlaylistListener? = null
    private lateinit var adapter: DialogPlaylistAdapter

    /**
     * hàm này để gán Listener từ Fragment/Activity
     */
    fun setListener(listener: AddToPlaylistListener) {
        this.listener = listener
    }

    /**
     * hàm này để truyền danh sách playlist vào Dialog
     */
    fun setPlaylists(playlists: List<BasicPlaylist>) {
        this.existingPlaylists = playlists
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isCancelable = true
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_add_to_playlist, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val lvExistingPlaylists: ListView = view.findViewById(R.id.lv_existing_playlists)
        val tvCreateNewOption: TextView = view.findViewById(R.id.tv_create_new_option)
        val newPlaylistInputContainer: LinearLayout = view.findViewById(R.id.new_playlist_input_container)
        val etNewPlaylistName: EditText = view.findViewById(R.id.et_new_playlist_name)
        val btnCreateNew: Button = view.findViewById(R.id.btn_create_new)


        adapter = DialogPlaylistAdapter(existingPlaylists) { selectedPlaylist ->
            // Gọi listener với ID playlist VÀ ID bài hát
            listener?.onPlaylistSelected(selectedPlaylist.playlistId, songIdToAdd)
            dismiss()
        }
        lvExistingPlaylists.adapter = adapter

        // Xử lý logic ẩn/hiện và tạo Playlist Mới
        tvCreateNewOption.setOnClickListener {
            tvCreateNewOption.visibility = View.GONE
            newPlaylistInputContainer.visibility = View.VISIBLE
            etNewPlaylistName.requestFocus()
        }

        btnCreateNew.setOnClickListener {
            val newName = etNewPlaylistName.text.toString().trim()
            if (newName.isNotEmpty()) {
                listener?.onNewPlaylistCreated(newName, songIdToAdd)
                dismiss()
            } else {
                Toast.makeText(requireContext(), "Vui lòng nhập tên playlist", Toast.LENGTH_SHORT).show()
            }
        }
    }


    override fun onStart() {
        super.onStart()

        dialog?.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }
}