package com.pealsegram.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pealsegram.app.data.ServiceLocator
import com.pealsegram.app.ui.AppViewModel
import com.pealsegram.app.ui.PealseGramRoot

class MainActivity : FragmentActivity() {

    private var sharedChatId by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ServiceLocator.init(applicationContext)
        enableEdgeToEdge()
        sharedChatId = intent.chatId()
        setContent {
            val appViewModel: AppViewModel = viewModel(factory = AppViewModel.Factory)
            PealseGramRoot(
                appViewModel = appViewModel,
                initialChatId = sharedChatId,
                onInitialChatHandled = { sharedChatId = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sharedChatId = intent.chatId()
    }

    /** FCM notifications open MainActivity with a chatId extra. */
    private fun Intent.chatId(): Long? =
        getLongExtra("chatId", 0L).takeIf { it > 0L }
}
