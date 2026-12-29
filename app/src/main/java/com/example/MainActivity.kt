package com.example

import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.AuthScreen
import com.example.core.AppLanguage
import com.example.core.LanguagePreferences
import com.example.core.configureAppCheck
import com.example.ui.screens.MainScaffoldScreen
import com.example.ui.theme.NabdTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        volumeControlStream = AudioManager.STREAM_MUSIC
        enableEdgeToEdge()

        setContent {
            val currentLanguage by LanguagePreferences.observeLanguage(this)
                .collectAsStateWithLifecycle(initialValue = AppLanguage.ARABIC)
            val scope = rememberCoroutineScope()
            val onSelectLanguage: (AppLanguage) -> Unit = { lang ->
                scope.launch {
                    LanguagePreferences.setLanguage(this@MainActivity, lang)
                }
            }

            NabdTheme(language = currentLanguage) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    NabdAppRoot(onSelectLanguage = onSelectLanguage)
                }
            }
        }
    }
}

@Composable
fun NabdAppRoot(
    onSelectLanguage: (AppLanguage) -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onSelectLanguage = onSelectLanguage,
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        key(user.uid) {
            MainScaffoldScreen(
                currentUserId = user.uid,
                onSelectLanguage = onSelectLanguage
            )
        }
    }
}
