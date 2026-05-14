package com.allnow.payments

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.allnow.payments.ui.navigation.AppNavGraph
import com.allnow.payments.ui.theme.AllNowPaymentsTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AllNowPaymentsTheme {
                AppNavGraph()
            }
        }
    }
}
