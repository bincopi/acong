package com.acong.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.acong.app.data.LedgerDbHelper
import com.acong.app.data.LedgerRepository
import com.acong.app.ui.LedgerViewModel
import com.acong.app.ui.MainScreen
import com.acong.app.ui.theme.AppTheme

class MainActivity : ComponentActivity() {

    private val repository by lazy {
        LedgerRepository(LedgerDbHelper(this))
    }

    private val viewModel by viewModels<LedgerViewModel> {
        LedgerViewModel.Factory(repository, applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppTheme {
                MainScreen(viewModel = viewModel)
            }
        }
    }
}
