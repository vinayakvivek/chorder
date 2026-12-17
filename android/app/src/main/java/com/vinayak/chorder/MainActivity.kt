package com.vinayak.chorder

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Snackbar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.vinayak.chorder.data.FirestoreSongs
import com.vinayak.chorder.data.GitHubUpdates
import com.vinayak.chorder.data.GoogleAccounts
import com.vinayak.chorder.ui.ChorderTheme
import com.vinayak.chorder.ui.EditorScreen
import com.vinayak.chorder.ui.Ink
import com.vinayak.chorder.ui.ReadingScreen
import com.vinayak.chorder.ui.SetScreen
import com.vinayak.chorder.ui.SignInScreen
import com.vinayak.chorder.ui.SongsScreen
import com.vinayak.chorder.ui.StageScreen
import com.vinayak.chorder.ui.style
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val vm: ChorderViewModel by viewModels {
        viewModelFactory {
            initializer { ChorderViewModel(GoogleAccounts(applicationContext, FirebaseConfig.WEB_CLIENT_ID), { FirestoreSongs(it.id) }, GitHubUpdates(applicationContext)) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        setContent { Chorder(vm) }
    }

    override fun onStop() {
        vm.saveNow()
        super.onStop()
    }
}

@Composable
fun Chorder(vm: ChorderViewModel) = ChorderTheme {
    Box(Modifier.fillMaxSize().background(Ink.ground)) {
        BackHandler(vm.user != null && (vm.screen != Screen.Songs || vm.showingSets)) { vm.back() }
        if (vm.user == null) SignInScreen(vm) else when (vm.screen) {
            Screen.Songs -> SongsScreen(vm)
            Screen.Reading -> ReadingScreen(vm)
            Screen.Editing -> EditorScreen(vm)
            Screen.SetList -> SetScreen(vm)
            Screen.Stage -> StageScreen(vm)
        }
        vm.message?.let { text ->
            LaunchedEffect(text) { delay(5_000); vm.message = null }
            Snackbar(Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(16.dp), containerColor = Ink.raised) {
                androidx.compose.material3.Text(text, style = style(16.sp))
            }
        }
    }
}
