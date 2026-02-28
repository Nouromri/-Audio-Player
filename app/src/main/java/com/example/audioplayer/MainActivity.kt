package com.example.audioplayer

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import com.example.audioplayer.data.db.SongRepository
import com.example.audioplayer.ui.AudioPlayerScreen
import com.example.audioplayer.ui.AudioViewModel
import com.example.audioplayer.ui.AudioViewModelFactory
import com.example.audioplayer.ui.theme.AudioPlayerTheme

class MainActivity : ComponentActivity() {
    private val viewModel: AudioViewModel by viewModels {
        AudioViewModelFactory((application as AudioApplication).database.songDao().let { SongRepository(it) }, applicationContext)
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            setContentState()
        }
    }

    private val pickAudioLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { viewModel.addAudioFile(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            setContentState()
        } else {
            requestPermissionLauncher.launch(permission)
        }
    }

    private fun setContentState() {
        setContent {
            AudioPlayerTheme {
                AudioPlayerScreen(viewModel) { pickAudioLauncher.launch("audio/*") }
            }
        }
    }
}