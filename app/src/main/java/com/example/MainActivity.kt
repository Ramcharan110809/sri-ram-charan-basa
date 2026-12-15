package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.SessionState
import com.example.core.ThemePreferenceStore
import com.example.core.configureAppCheck
import com.example.data.AiCoachRepository
import com.example.data.TrackStackRepository
import com.example.navigation.TrackStackAppShell
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.TrackStackTheme
import com.example.viewmodel.TrackStackViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check for Firebase AI Logic before UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val themeStore = remember(context) { ThemePreferenceStore(context.applicationContext) }
            val darkTheme by themeStore.darkModeFlow.collectAsStateWithLifecycle(initialValue = true)

            TrackStackTheme(darkTheme = darkTheme) {
                TrackStackRoot(
                    themeStore = themeStore,
                    darkTheme = darkTheme,
                )
            }
        }
    }
}

@Composable
private fun TrackStackRoot(
    themeStore: ThemePreferenceStore,
    darkTheme: Boolean,
) {
    val context = LocalContext.current
    val repository = remember(context) { TrackStackRepository(context.applicationContext) }
    val sessionState by themeStore.sessionFlow.collectAsStateWithLifecycle(initialValue = SessionState.Loading)
    val scope = rememberCoroutineScope()

    when (val session = sessionState) {
        SessionState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }
        SessionState.SignedOut -> {
            AuthScreen(
                repository = repository,
                onAuthSuccess = { userId ->
                    scope.launch { themeStore.setActiveUserId(userId) }
                },
            )
        }
        is SessionState.SignedIn -> {
            val uid = session.userId
            key(uid) {
                val viewModel: TrackStackViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            TrackStackViewModel(
                                repository = repository,
                                aiRepository = AiCoachRepository(),
                                themeStore = themeStore,
                                currentUserId = uid,
                            )
                        }
                    },
                )

                TrackStackAppShell(
                    viewModel = viewModel,
                    darkTheme = darkTheme,
                    onToggleThemeLocal = { enabled ->
                        scope.launch { themeStore.setDarkMode(enabled) }
                    },
                    onSignOut = {
                        scope.launch { themeStore.setActiveUserId(null) }
                    },
                )
            }
        }
    }
}
