package com.simplebook

import android.content.Intent
import android.net.Uri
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
        handleIncomingShare(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingShare(intent)
    }

    /**
     * 从相册 / 微信 / 支付宝「分享」截图给本应用时，直接进识别流程。
     * 处理完把 action 清掉，避免转屏重建时重复识别。
     */
    private fun handleIncomingShare(intent: Intent?) {
        if (intent == null) return
        if (intent.action != Intent.ACTION_SEND && intent.action != Intent.ACTION_SEND_MULTIPLE) {
            return
        }

        val uris = mutableListOf<Uri>()
        if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.let { uris += it }
        } else {
            @Suppress("DEPRECATION")
            (intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri)?.let { uris += it }
        }
        intent.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i).uri?.let { uris += it }
            }
        }

        intent.action = null
        val distinct = uris.distinct()
        if (distinct.isNotEmpty()) {
            viewModel.importFromScreenshots(distinct)
        }
    }
}
