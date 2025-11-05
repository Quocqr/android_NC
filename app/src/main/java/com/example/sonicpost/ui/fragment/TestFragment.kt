package com.example.sonicpost.ui.fragment

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import androidx.fragment.app.activityViewModels
import com.example.sonicpost.R
import com.example.sonicpost.viewmodel.MusicPlayerViewModel
import com.example.sonicpost.data.model.Song

// TODO: Rename parameter arguments, choose names that match
// the fragment initialization parameters, e.g. ARG_ITEM_NUMBER
private const val ARG_PARAM1 = "param1"
private const val ARG_PARAM2 = "param2"

/**
 * A simple [Fragment] subclass.
 * Use the [TestFragment.newInstance] factory method to
 * create an instance of this fragment.
 */
class TestFragment : Fragment() {
    // TODO: Rename and change types of parameters
    private var param1: String? = null
    private var param2: String? = null
    private lateinit var bnt_play : Button
    private val musicPlayerViewModel: MusicPlayerViewModel by activityViewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            param1 = it.getString(ARG_PARAM1)
            param2 = it.getString(ARG_PARAM2)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        return inflater.inflate(R.layout.fragment_test, container, false)
    }
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        bnt_play = view.findViewById(R.id.testplaymusic)
        val testSong = Song(
            songId = "testSong123",
            title = "Bài hát Test (Big Buck Bunny)",
            artistId = "Nghệ sĩ Test", // ViewModel của bạn đang dùng artistId
            text = "Lời bài hát test...",
            albumId = null,
            genreId = "gTest",

            //  Dùng URL ảnh công khai
            photoUrl = "https://firebasestorage.googleapis.com/v0/b/muahehe-9ff35.firebasestorage.app/o/photoMusic%2FMMa6vXaCyufshHw0zTQ2Tw0J4pX2%2Fchung-ta-cua-hien-tai-son-tung-m-tp.jpg?alt=media&token=097776f9-98e6-4e62-a7fd-699e67e31558",

            //  Dùng URL stream MP3 công khai
            fileUrl = "https://firebasestorage.googleapis.com/v0/b/muahehe-9ff35.firebasestorage.app/o/music%2FMMa6vXaCyufshHw0zTQ2Tw0J4pX2%2FCh%C3%BAng%20Ta%20C%E1%BB%A7a%20Hi%E1%BB%87n%20T%E1%BA%A1i.mp3?alt=media&token=a6892165-dafc-4836-b0aa-5b69612ee459",

            duration = 596000L, // 596 giây
            createAt = com.google.firebase.Timestamp.now()
        )
        bnt_play.setOnClickListener {
            musicPlayerViewModel.playSong(testSong)


        }
    }

    companion object {

        @JvmStatic
        fun newInstance(param1: String, param2: String) =
            TestFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_PARAM1, param1)
                    putString(ARG_PARAM2, param2)
                }
            }
    }
}