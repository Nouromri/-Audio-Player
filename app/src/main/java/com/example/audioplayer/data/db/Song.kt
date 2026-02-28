package com.example.audioplayer.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "songs")
data class Song(
    @PrimaryKey
    val uri: String,
    val name: String,
    val artist: String,
    val duration: Long,
    val albumArtUri: String
)
