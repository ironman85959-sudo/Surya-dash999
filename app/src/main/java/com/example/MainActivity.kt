package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.SuryaDatabase
import com.example.data.SuryaRepository
import com.example.model.UserProfile
import com.example.ui.game.GamePlayScreen
import com.example.ui.hub.TempleHubScreen
import com.example.ui.theme.SuryaDashTheme
import com.example.viewmodel.SuryaViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SuryaDashTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val suryaViewModel: SuryaViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dao = SuryaDatabase.getInstance(app).suryaDao()
                SuryaViewModel(SuryaRepository(dao))
            }
        }
    )

    var activeRunProfile by remember { mutableStateOf<UserProfile?>(null) }

    val runProfile = activeRunProfile
    if (runProfile != null) {
        GamePlayScreen(
            profile = runProfile,
            onRunFinished = { snapshot ->
                suryaViewModel.recordRun(snapshot)
            },
            onExitToHub = {
                activeRunProfile = null
            }
        )
    } else {
        TempleHubScreen(
            viewModel = suryaViewModel,
            onLaunchRun = { profile ->
                activeRunProfile = profile
            }
        )
    }
}
