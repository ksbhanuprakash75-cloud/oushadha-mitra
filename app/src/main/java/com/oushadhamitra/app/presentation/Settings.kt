package com.oushadhamitra.app.presentation

import android.app.Activity
import android.content.*
import android.media.AudioManager
import android.net.Uri
import android.os.*
import android.provider.Settings as SystemSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.oushadhamitra.app.R
import com.oushadhamitra.app.alarm.*
import com.oushadhamitra.app.core.*
import com.oushadhamitra.app.data.*
import com.oushadhamitra.app.domain.*
import com.oushadhamitra.app.pdf.*
import java.time.*
import kotlinx.coroutines.*

@Composable
fun Settings(screen: String, v: Model, go: (String) -> Unit, activity: Activity) {
    val c = LocalContext.current
    val p by v.prefs.collectAsState()
    val people by v.people.collectAsState()
    val events by v.events.collectAsState()
    val tone =
        rememberLauncherForActivityResult(OpenDocument()) { u ->
            if (u != null) v.runJob { c.setting("tone", c.copyLocal(u).path) }
        }
    when (screen) {
        "Language" -> {
            listOf("English" to "en", "ಕನ್ನಡ" to "kn", "हिन्दी" to "hi").forEach { (label, id) ->
                Act(label, true) {
                    v.setting("language", id)
                    go(if (p["ready"] == "yes") "Settings" else "Welcome")
                }
            }
            Text("Some detailed instructions are in English.")
        }
        "Welcome" -> {
            Title("Oushadha Mitra")
            Text(
                "Keep prescriptions and reminders on this device. Check each detail before scheduling. This tool cannot provide medical advice or verify intake."
            )
            Text(
                "Power off, force stop and system restrictions can prevent alerts. Reopen after force stop and unlock after reboot. Keep a backup reminder."
            )
            Act(stringResource(R.string.proceed), true) { go("Permissions") }
        }
        "Patient" -> {
            var name by remember { mutableStateOf("") }
            var id by remember { mutableStateOf("") }
            Field(stringResource(R.string.action_22), name) { name = it }
            Act(stringResource(R.string.save), true) {
                val person = Patient(id.ifBlank { uid() }, name.trim())
                v.runJob({
                    v.draft.patient = person.id
                    if (p["ready"] != "yes") {
                        v.setting("ready", "yes")
                        go("Home")
                    } else activity.onBackPressedDispatcherCompat()
                }) {
                    require(person.name.isNotEmpty())
                    v.dao.put(person)
                }
            }
            people.forEach { person ->
                Act("Edit · " + person.name) {
                    name = person.name
                    id = person.id
                }
            }
        }
        "Settings" -> {
            if (Build.VERSION.SDK_INT >= 30 && activity.canLock())
                Act(
                    if (p["lock"] == "yes") "Disable app lock"
                    else "Enable biometric or device lock"
                ) {
                    activity.unlock { v.setting("lock", if (p["lock"] == "yes") "no" else "yes") }
                }
            Act(stringResource(R.string.action_4)) { go("Patient") }
            Act("Language • ಭಾಷೆ • भाषा") { go("Language") }
            Pick("Appearance", p["theme"].ifBlank { "System" }, listOf("System", "Light", "Dark")) {
                v.setting("theme", it)
            }
            Act(stringResource(R.string.action_39)) { go("Diagnostics") }
            Act(stringResource(R.string.action_40)) { go("Voices") }
            Pick("Playback", p["sound"].ifBlank { "Alarm" }, listOf("Alarm", "Voice", "Both")) {
                v.setting("sound", it)
            }
            Pick(
                "Volume factor",
                p["volume"].ifBlank { "1.0" },
                listOf("0.25", "0.5", "0.75", "1.0"),
            ) {
                v.setting("volume", it)
            }
            Pick("Vibration", p["vibration"].ifBlank { "On" }, listOf("On", "Off")) {
                v.setting("vibration", it)
            }
            Pick(
                "Repeats every 5 minutes",
                p["repeat"].ifBlank { "0" },
                listOf("0", "1", "2", "3"),
            ) {
                v.setting("repeat", it)
                v.refresh()
            }
            Act("Choose local alarm sound") { tone.launch(arrayOf("audio/*")) }
            Act("Restore system sound") { v.setting("tone", "") }
            Text(
                "Use a device screen lock. Files are kept in app-private storage. Reports you export remain outside the app."
            )
            Act(stringResource(R.string.action_57)) {
                v.confirm(
                    "Permanently erase all profiles, schedules, documents, recordings and history?"
                ) {
                    register(c, Long.MAX_VALUE)
                    c.notifications().cancelAll()
                    c.getSystemService(android.app.ActivityManager::class.java)!!
                        .clearApplicationUserData()
                }
            }
        }
        else -> {
            var tick by remember { mutableIntStateOf(0) }
            LifecycleResumeEffect(Unit) {
                tick++
                onPauseOrDispose {}
            }
            val permission = rememberLauncherForActivityResult(RequestPermission()) { tick++ }
            val pkg = Uri.parse("package:" + c.packageName)
            fun launch(action: String) {
                runCatching { activity.startActivity(Intent(action, pkg)) }
                    .onFailure { v.message = "Open Android app settings manually." }
            }
            key(tick) {
                Panel {
                    Text(
                        "Notifications • " +
                            if (c.notifications().areNotificationsEnabled()) "Enabled"
                            else "Disabled"
                    )
                    Act(stringResource(R.string.action_55)) {
                        if (
                            Build.VERSION.SDK_INT >= 33 &&
                                !c.notifications().areNotificationsEnabled()
                        )
                            permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        else launch(SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    }
                    Text("Exact alarms • " + if (c.exact()) "Allowed" else "Timing may be delayed")
                    if (Build.VERSION.SDK_INT >= 31 && !c.exact())
                        Act(stringResource(R.string.action_56)) {
                            launch(SystemSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                        }
                    if (Build.VERSION.SDK_INT >= 34 && !c.notifications().canUseFullScreenIntent())
                        Act("Full-screen alarm access") {
                            launch(SystemSettings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                        }
                    val power = c.getSystemService(PowerManager::class.java)!!
                    Text(
                        "Battery saver • ${power.isPowerSaveMode}\nBattery optimized • ${!power.isIgnoringBatteryOptimizations(c.packageName)}"
                    )
                    Text(
                        "Alarm volume • " +
                            c.getSystemService(AudioManager::class.java)!!.getStreamVolume(
                                AudioManager.STREAM_ALARM
                            )
                    )
                    Text(
                        "Next • " +
                            (events
                                .filter { it.status in listOf("SCHEDULED", "SNOOZED") }
                                .minOfOrNull { it.due }
                                ?.let { stamp(it) } ?: "None")
                    )
                }
            }
            Text(
                "Doze, muted channels, Do Not Disturb, force stop or power loss may delay or suppress alerts. Reopen to recover. Missed reminders are never automatic intake instructions."
            )
            Act(stringResource(R.string.action_54)) {
                alert(c, "test", v.voices.value.find { it.id == p["voice"] }?.path, p)
                v.event = "test"
                go("Alarm")
            }
            if (screen == "Permissions")
                Act(stringResource(R.string.proceed), true) { go("Patient") }
        }
    }
}

private fun Activity.onBackPressedDispatcherCompat() {
    (this as androidx.activity.ComponentActivity).onBackPressedDispatcher.onBackPressed()
}
