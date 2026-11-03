package com.myai.uvs

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.myai.uvs.ui.AppRoot
import com.myai.uvs.ui.theme.UvsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            UvsTheme {
                AppRoot()
            }
        }
    }
}
