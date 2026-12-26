package com.example.keepdata

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.keepdata.ui.KeepDataApp
import com.example.keepdata.ui.KeepDataViewModel
import com.example.keepdata.ui.theme.KeepDataTheme

class MainActivity : ComponentActivity() {

    private val viewModel: KeepDataViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KeepDataTheme {
                KeepDataApp(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 从 Shizuku 授权页返回后重新探测通道
        viewModel.onResume()
    }
}
