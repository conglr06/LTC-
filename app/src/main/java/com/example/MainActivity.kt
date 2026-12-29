package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.KeymapDatabase
import com.example.data.KeymapRepository
import com.example.ui.KeyMapStudioApp
import com.example.ui.theme.KeyMapStudioTheme
import com.example.viewmodel.StudioViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: StudioViewModel by viewModels {
        val db = KeymapDatabase.getInstance(applicationContext)
        StudioViewModel.Factory(KeymapRepository(db.keymapDao()))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            KeyMapStudioTheme(darkTheme = state.darkTheme) {
                KeyMapStudioApp(viewModel = viewModel)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val handled = when (event.action) {
            KeyEvent.ACTION_DOWN -> if (event.repeatCount == 0) viewModel.handleHardwareKeyDown(event.keyCode) else false
            KeyEvent.ACTION_UP -> viewModel.handleHardwareKeyUp(event.keyCode)
            else -> false
        }
        return if (handled) true else super.dispatchKeyEvent(event)
    }
}
