package com.example.sonicpost.service

import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

class MusicService : MediaLibraryService(){
    private var player: ExoPlayer? = null
    private var mediaSession : MediaLibrarySession? = null
    // goij khi service đucowj tạo
    override fun onCreate(){
        super.onCreate()
        player = ExoPlayer.Builder(this).build() // khởi tao player
        mediaSession = MediaLibrarySession.Builder(this, player!!, MyMediaLibrarySessionCallback()).build() // khởi tạo session

    }
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaSession
    }
    override fun onDestroy(){
        mediaSession?.run {
            player?.release()
            release()
            mediaSession = null
        }
        super.onDestroy()

    }
    // callback xử lý các lệnh media
    private class MyMediaLibrarySessionCallback : MediaLibrarySession.Callback {

    }
}