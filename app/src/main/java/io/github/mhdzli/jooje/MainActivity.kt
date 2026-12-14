package io.github.mhdzli.jooje

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import io.github.mhdzli.jooje.ui.AppViewModel
import io.github.mhdzli.jooje.ui.JoojeApp
import io.github.mhdzli.jooje.ui.theme.JoojeTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { JoojeTheme { JoojeApp(vm) } }
    }
}
