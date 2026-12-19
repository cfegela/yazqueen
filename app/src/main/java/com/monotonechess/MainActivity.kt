package com.monotonechess

import android.graphics.Color
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.monotonechess.ui.GameScreen
import com.monotonechess.ui.GameViewModel
import com.monotonechess.ui.theme.MonotoneChessTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_MUSIC
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )
        setContent {
            MonotoneChessTheme {
                val gameViewModel: GameViewModel = viewModel(
                    factory = GameViewModel.factory(applicationContext)
                )
                GameScreen(viewModel = gameViewModel)
            }
        }
    }
}
