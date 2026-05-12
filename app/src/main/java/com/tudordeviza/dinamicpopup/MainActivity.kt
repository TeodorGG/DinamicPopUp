package com.tudordeviza.dinamicpopup

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tudordeviza.dinamicpopup.ui.EcommerceConfirmationScreen
import com.tudordeviza.dinamicpopup.ui.SecurityConfirmScreen
import com.tudordeviza.dinamicpopup.ui.TransferDetailsScreen
import com.tudordeviza.dinamicpopup.ui.theme.DinamicPopUpTheme
import com.tudordeviza.notificationsdk.sdk.NotificationSdk
import com.tudordeviza.notificationsdk.sdk.NotificationSdkConfig
import androidx.core.net.toUri

class BankApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationSdk.init(
            application = this,
            config = NotificationSdkConfig(
                baseUrl = "http://10.0.2.2:3000/",
                onDeepLink = { url -> MainActivity.pendingDeepLink = url }
            )
        )
    }
}

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            DinamicPopUpTheme {
                val deepLink = pendingDeepLink
                if (deepLink != null) {
                    DeepLinkRouter(
                        url = deepLink,
                        onBack = { pendingDeepLink = null }
                    )
                } else {
                    MainScreen()
                }
            }
        }

        NotificationSdk.start()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) NotificationSdk.release()
    }

    private fun handleIncomingIntent(intent: Intent) {
        intent.data?.let { uri ->
            if (uri.scheme == "bankapp") pendingDeepLink = uri.toString()
        }
    }

    companion object {
        var pendingDeepLink: String? by mutableStateOf(null)
    }
}

@Composable
private fun DeepLinkRouter(url: String, onBack: () -> Unit) {
    val uri = url.toUri()
    when (uri.host) {
        "ecommerce-confirmation" -> EcommerceConfirmationScreen(uri = uri, onBack = onBack)
        "transfer-details" -> TransferDetailsScreen(uri = uri, onBack = onBack)
        "security-confirm" -> SecurityConfirmScreen(uri = uri, onBack = onBack)
        else -> MainScreen()
    }
}

@Composable
private fun MainScreen() {
    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Bank App", style = MaterialTheme.typography.headlineLarge)
            Text(
                text = "Ожидание уведомлений…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }
}
