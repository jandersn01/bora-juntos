package com.janderson.borajuntos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import org.koin.compose.viewmodel.koinViewModel
import com.janderson.borajuntos.navigation.BoraApp
import com.janderson.borajuntos.ui.viewmodel.AuthViewModel
import com.janderson.borajuntos.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                BoraApp(koinViewModel<AuthViewModel>(viewModelStoreOwner = this@MainActivity))
            }
        }
    }
}
