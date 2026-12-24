package com.xucenh.harmona

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.xucenh.harmona.ui.HarmonaApp
import com.xucenh.harmona.ui.theme.HarmonaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HarmonaTheme {
                HarmonaApp()
            }
        }
    }
}
