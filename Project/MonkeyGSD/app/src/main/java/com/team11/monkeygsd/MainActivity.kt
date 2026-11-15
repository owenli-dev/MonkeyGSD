package com.team11.monkeygsd

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import com.team11.monkeygsd.ui.theme.MonkeyGSDTheme

class MainActivity : ComponentActivity() {
    // The result is deliberately ignored: without the permission the app works
    // the same, and ReminderWorker simply posts nothing.
    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // POST_NOTIFICATIONS is a runtime permission only on Android 13 (API 33) and above.
        // Ask only on a fresh launch (savedInstanceState == null). Android also stops showing
        // the dialog by itself once the user has denied it twice.
        if (savedInstanceState == null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        )
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)

        setContent {
            MonkeyGSDTheme {
                AllTasksScreen()
            }
        }
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    MonkeyGSDTheme {
        Greeting("Android")
    }
}