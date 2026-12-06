package com.videosaver.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppFirebaseMessagingService.createNotificationChannel(this)
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            VideoSaverTheme {
                AllMediaWebApp(vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(i: Intent?) {
        if (i?.action == Intent.ACTION_SEND) {
            vm.onShared(i.getStringExtra(Intent.EXTRA_TEXT))
        }
    }
}
