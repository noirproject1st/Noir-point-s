package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.data.configureAppCheck
import com.example.ui.navigation.NoirAppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // App Check MUST be configured as the very first Firebase call before UI/ViewModels
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            NoirAppRoot()
        }
    }
}
