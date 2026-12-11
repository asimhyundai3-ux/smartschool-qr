package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.SmartSchoolApp
import com.example.ui.SmartSchoolViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: SmartSchoolViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SmartSchoolApp(viewModel = viewModel)
        }
    }
}
