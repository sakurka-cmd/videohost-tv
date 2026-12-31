package com.videohost.tv

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.videohost.tv.data.api.VideoHostRepository
import com.videohost.tv.logging.AppLogger
import com.videohost.tv.ui.NavGraph
import com.videohost.tv.ui.theme.UTubeColors
import com.videohost.tv.ui.theme.UTubeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLogger.init(applicationContext)
        AppLogger.i("MainActivity", "onCreate, app v${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})")

        val repo = VideoHostRepository(applicationContext)
        val intent: Intent? = intent
        val serverUrl = intent?.getStringExtra("server_url")
        val username = intent?.getStringExtra("username")
        val password = intent?.getStringExtra("password")
        if (serverUrl != null) AppLogger.i("MainActivity", "provisioning: url=$serverUrl user=$username")
        setContent {
            UTubeTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = UTubeColors.Background,
                ) {
                    NavGraph(
                        repo = repo,
                        serverUrl = serverUrl,
                        username = username,
                        password = password,
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        AppLogger.i("MainActivity", "onDestroy")
        super.onDestroy()
    }
}
