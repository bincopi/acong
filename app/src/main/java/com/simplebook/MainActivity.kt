package com.simplebook

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.simplebook.data.LedgerDbHelper
import com.simplebook.data.LedgerRepository
import com.simplebook.ui.LedgerViewModel
import com.simplebook.ui.MainScreen
import com.simplebook.ui.theme.AppTheme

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
