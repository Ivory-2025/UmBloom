package com.umbloom.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.umbloom.app.ui.navigation.AppNavigation
import com.umbloom.app.ui.theme.UMbloomTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContent {
            UMbloomTheme {
                AppNavigation()
            }
        }
    }
}