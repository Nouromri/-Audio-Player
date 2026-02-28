package com.example.audioplayer.data.db

import kotlinx.coroutines.flow.Flow

class SongRepository(private val songDao: SongDao) {
    fun getAllSongs(): Flow<List<Song>> = songDao.getAllSongs()

    suspend fun insertSong(song: Song) {
        songDao.insertSong(song)
    }

    suspend fun deleteSong(song: Song) {
        songDao.deleteSong(song)
    }
}
