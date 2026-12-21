package com.runai.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.runai.app.ui.AppRoot
import com.runai.app.ui.theme.RunAITheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            RunAITheme { AppRoot() }
        }
    }
}
