package com.example.performancefocus

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private val appPrefs by lazy { getSharedPreferences("focus", MODE_PRIVATE) }

    private fun openSettings(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "This setting is not available on this device.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                FocusScreen(
                    onChooseApp = { intent, packageName ->
                        try {
                            startActivity(intent)
                            appPrefs.edit().putString("selected_app", packageName).apply()
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(this, "That app cannot be opened.", Toast.LENGTH_SHORT).show()
                        } catch (_: SecurityException) {
                            Toast.makeText(this, "Android blocked opening that app.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onBatterySettings = {
                        openSettings(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    },
                    onNotifications = {
                        openSettings(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    },
                    onDoNotDisturb = {
                        openSettings(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                    },
                    selectedPackage = appPrefs.getString("selected_app", null)
                )
            }
        }
    }
}

@Composable
fun FocusScreen(
    onChooseApp: (Intent, String) -> Unit,
    onBatterySettings: () -> Unit,
    onNotifications: () -> Unit,
    onDoNotDisturb: () -> Unit,
    selectedPackage: String?
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var query by remember { mutableStateOf("") }

    val apps = remember(query) {
        val launcherQuery = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        context.packageManager.queryIntentActivities(launcherQuery, 0)
            .mapNotNull { resolve ->
                val app = resolve.activityInfo.applicationInfo
                if ((app.flags and ApplicationInfo.FLAG_SYSTEM) != 0) {
                    null
                } else {
                    val launchIntent = context.packageManager.getLaunchIntentForPackage(app.packageName)
                    if (launchIntent == null) null else AppInfo(
                        app.loadLabel(context.packageManager).toString(),
                        app.packageName,
                        launchIntent
                    )
                }
            }
            .distinctBy { it.packageName }
            .filter { it.label.contains(query, ignoreCase = true) }
            .sortedBy { it.label.lowercase() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Performance Focus", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Text("Choose an app to open. Use Do Not Disturb and battery settings to reduce interruptions.")
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search apps") },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onDoNotDisturb) { Text("Do Not Disturb") }
                OutlinedButton(onClick = onBatterySettings) { Text("Battery") }
            }
        }
        item {
            OutlinedButton(onClick = onNotifications, modifier = Modifier.fillMaxWidth()) {
                Text("Notification controls")
            }
        }
        items(apps) { app ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(app.label, style = MaterialTheme.typography.titleMedium)
                        if (app.packageName == selectedPackage) {
                            Text("Selected", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Button(onClick = { onChooseApp(app.intent, app.packageName) }) {
                        Text("Open")
                    }
                }
            }
        }
    }
}

data class AppInfo(val label: String, val packageName: String, val intent: Intent)
