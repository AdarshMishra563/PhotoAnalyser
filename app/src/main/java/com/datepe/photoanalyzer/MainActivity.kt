package com.datepe.photoanalyzer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.datepe.photoanalyzer.ui.AnalyzerViewModel
import com.datepe.photoanalyzer.ui.AppRoot

class MainActivity : ComponentActivity() {
    private val viewModel: AnalyzerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { AppRoot(viewModel) }
    }
}
