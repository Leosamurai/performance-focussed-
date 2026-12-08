package com.example.performancefocus

import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.os.BatteryManager
import android.os.Bundle
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale

private val Night = Color(0xFF080D17)
private val Panel = Color(0xFF111B2B)
private val PanelSoft = Color(0xFF172438)
private val Neon = Color(0xFF55E6D0)
private val Violet = Color(0xFF9B8CFF)
private val Muted = Color(0xFF91A2B8)

class MainActivity : ComponentActivity() {
    private val appPrefs by lazy { getSharedPreferences("focus", MODE_PRIVATE) }

    private fun openSettings(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "This setting is not available on this device.", Toast.LENGTH_SHORT).show()
        } catch (_: SecurityException) {
            Toast.makeText(this, "Android blocked access to this setting.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val colors = darkColorScheme(
                primary = Neon,
                secondary = Violet,
                background = Night,
                surface = Panel,
                onPrimary = Night,
                onBackground = Color(0xFFF1F5FA),
                onSurface = Color(0xFFF1F5FA)
            )
            MaterialTheme(colorScheme = colors) {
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
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var stats by remember { mutableStateOf(readDeviceStats(context)) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000)
            stats = readDeviceStats(context)
        }
    }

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
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Night),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 24.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("PERFORMANCE SYSTEM", color = Neon, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Spacer(Modifier.height(7.dp))
                    Text("Control center", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text("Live device intelligence", color = Muted, fontSize = 13.sp)
                }
                Surface(color = PanelSoft, shape = RoundedCornerShape(50), onClick = { stats = readDeviceStats(context) }) {
                    Text("↻  SYNC", color = Neon, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp))
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("DEVICE STATUS", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                            Spacer(Modifier.height(5.dp))
                            Text(stats.deviceName, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                            Text("Android ${stats.androidVersion}  •  ${stats.uptime} uptime", color = Muted, fontSize = 12.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${stats.batteryPercent}%", color = Neon, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                            Text(if (stats.charging) "CHARGING" else "BATTERY", color = Muted, fontSize = 10.sp, letterSpacing = 1.sp)
                        }
                    }
                    LinearProgressIndicator(
                        progress = stats.batteryPercent / 100f,
                        modifier = Modifier.fillMaxWidth().height(7.dp),
                        color = Neon,
                        trackColor = PanelSoft
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(if (stats.powerSaver) "POWER SAVER ON" else "POWER SAVER OFF", if (stats.powerSaver) Violet else Neon)
                        StatusPill("THERMAL: ${stats.thermal}", if (stats.thermal == "NORMAL" || stats.thermal == "UNKNOWN") Neon else Violet)
                    }
                }
            }
        }

        item {
            Text("RESOURCE MONITOR", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ResourceCard(
                    title = "MEMORY / RAM",
                    amount = "${stats.ramUsed} / ${stats.ramTotal}",
                    detail = "${stats.ramAvailable} available",
                    progress = stats.ramProgress,
                    accent = Neon
                )
                ResourceCard(
                    title = "INTERNAL STORAGE",
                    amount = "${stats.storageUsed} / ${stats.storageTotal}",
                    detail = "${stats.storageAvailable} free",
                    progress = stats.storageProgress,
                    accent = Violet
                )
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("SYSTEM INSIGHT", color = Neon, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text(stats.insight, color = Color(0xFFE0E8F2), fontSize = 13.sp, lineHeight = 19.sp)
                    Text("Metrics refresh every 5 seconds. Android limits access to some CPU and per-app usage statistics, so unavailable values are not guessed.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                }
            }
        }

        item {
            Text("QUICK CONTROLS", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    ControlButton("Do Not Disturb", "Quiet interruptions", Modifier.weight(1f), onDoNotDisturb)
                    ControlButton("Battery settings", "Power management", Modifier.weight(1f), onBatterySettings)
                }
                OutlinedButton(
                    onClick = onNotifications,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Neon)
                ) {
                    Text("NOTIFICATION ACCESS")
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("APP LAUNCHER", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("${apps.size} apps available", color = Muted, fontSize = 12.sp)
                }
                Text("FOCUS MODE", color = Neon, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search installed apps") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Neon,
                    unfocusedBorderColor = PanelSoft,
                    focusedLabelColor = Neon,
                    cursorColor = Neon
                )
            )
        }
        items(apps, key = { it.packageName }) { app ->
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(app.label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(if (app.packageName == selectedPackage) "LAST OPENED" else app.packageName, color = if (app.packageName == selectedPackage) Neon else Muted, fontSize = 10.sp)
                    }
                    FilledTonalButton(
                        onClick = { onChooseApp(app.intent, app.packageName) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = PanelSoft, contentColor = Neon)
                    ) { Text("OPEN") }
                }
            }
        }
        item {
            Text("PERFORMANCE FOCUS  •  DEVICE DASHBOARD", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        }
    }
}

@Composable
private fun StatusPill(label: String, tint: Color) {
    Surface(color = tint.copy(alpha = 0.12f), shape = RoundedCornerShape(50)) {
        Text(label, color = tint, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
    }
}

@Composable
private fun ResourceCard(title: String, amount: String, detail: String, progress: Float, accent: Color) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
                Text("${(progress * 100).toInt()}% USED", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Text(amount, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            LinearProgressIndicator(progress = progress.coerceIn(0f, 1f), modifier = Modifier.fillMaxWidth().height(6.dp), color = accent, trackColor = PanelSoft)
            Text(detail, color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ControlButton(title: String, subtitle: String, modifier: Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(16.dp),
        onClick = onClick
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(subtitle, color = Muted, fontSize = 10.sp)
            Text("OPEN  ↗", color = Neon, fontWeight = FontWeight.Bold, fontSize = 10.sp)
        }
    }
}

private data class DeviceStats(
    val deviceName: String,
    val androidVersion: String,
    val uptime: String,
    val batteryPercent: Int,
    val charging: Boolean,
    val powerSaver: Boolean,
    val thermal: String,
    val ramUsed: String,
    val ramTotal: String,
    val ramAvailable: String,
    val ramProgress: Float,
    val storageUsed: String,
    val storageTotal: String,
    val storageAvailable: String,
    val storageProgress: Float,
    val insight: String
)

private fun readDeviceStats(context: android.content.Context): DeviceStats {
    val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val battery = if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else 0
    val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

    val activityManager = context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as ActivityManager
    val memory = ActivityManager.MemoryInfo()
    activityManager.getMemoryInfo(memory)
    val ramTotal = memory.totalMem.coerceAtLeast(1L)
    val ramAvailable = memory.availMem.coerceAtLeast(0L)
    val ramUsed = (ramTotal - ramAvailable).coerceAtLeast(0L)
    val ramProgress = (ramUsed.toFloat() / ramTotal).coerceIn(0f, 1f)

    val stat = StatFs(Environment.getDataDirectory().path)
    val storageTotal = stat.totalBytes.coerceAtLeast(1L)
    val storageAvailable = stat.availableBytes.coerceAtLeast(0L)
    val storageUsed = (storageTotal - storageAvailable).coerceAtLeast(0L)
    val storageProgress = (storageUsed.toFloat() / storageTotal).coerceIn(0f, 1f)

    val powerManager = context.getSystemService(android.content.Context.POWER_SERVICE) as PowerManager
    val powerSaver = powerManager.isPowerSaveMode
    val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        when (powerManager.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE, PowerManager.THERMAL_STATUS_LIGHT -> "NORMAL"
            PowerManager.THERMAL_STATUS_MODERATE -> "MODERATE"
            PowerManager.THERMAL_STATUS_SEVERE -> "HIGH"
            PowerManager.THERMAL_STATUS_CRITICAL, PowerManager.THERMAL_STATUS_EMERGENCY, PowerManager.THERMAL_STATUS_SHUTDOWN -> "CRITICAL"
            else -> "UNKNOWN"
        }
    } else "UNAVAILABLE"

    val elapsed = SystemClock.elapsedRealtime() / 1000
    val days = elapsed / 86_400
    val hours = (elapsed % 86_400) / 3_600
    val minutes = (elapsed % 3_600) / 60
    val uptime = if (days > 0) "${days}d ${hours}h" else "${hours}h ${minutes}m"

    val insight = when {
        storageProgress > 0.90f -> "Storage is nearly full. Consider removing downloads or unused apps to keep room for updates and temporary files."
        ramProgress > 0.85f -> "A large share of system memory is currently in use. Close apps you are not using if the phone feels sluggish."
        battery <= 15 && !charging -> "Battery is low. Consider enabling Power Saver and reducing screen brightness."
        powerSaver -> "Power Saver is active. Background activity may be limited to extend battery life."
        else -> "Your device is reporting normally. Keep some storage free, update apps, and avoid unnecessary background activity."
    }

    return DeviceStats(
        deviceName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
        androidVersion = Build.VERSION.RELEASE,
        uptime = uptime,
        batteryPercent = battery,
        charging = charging,
        powerSaver = powerSaver,
        thermal = thermal,
        ramUsed = Formatter.formatShortFileSize(context, ramUsed),
        ramTotal = Formatter.formatShortFileSize(context, ramTotal),
        ramAvailable = Formatter.formatShortFileSize(context, ramAvailable),
        ramProgress = ramProgress,
        storageUsed = Formatter.formatShortFileSize(context, storageUsed),
        storageTotal = Formatter.formatShortFileSize(context, storageTotal),
        storageAvailable = Formatter.formatShortFileSize(context, storageAvailable),
        storageProgress = storageProgress,
        insight = insight
    )
}

data class AppInfo(val label: String, val packageName: String, val intent: Intent)
