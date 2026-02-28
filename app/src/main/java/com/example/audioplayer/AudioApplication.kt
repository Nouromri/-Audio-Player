package com.example.audioplayer

import android.app.Application
import androidx.room.Room
import com.example.audioplayer.data.db.MusicDatabase

class AudioApplication : Application() {
    val database: MusicDatabase by lazy {
        Room.databaseBuilder(
            this,
            MusicDatabase::class.java,
            "audio_database"
        ).build()
    }
}
