package com.oushadhamitra.app.alarm

import android.app.*
import android.content.*
import android.media.RingtoneManager
import android.net.Uri
import android.os.*
import androidx.core.app.NotificationCompat
import androidx.datastore.preferences.core.Preferences
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import com.oushadhamitra.app.*
import com.oushadhamitra.app.R
import com.oushadhamitra.app.data.*
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.*

fun Context.clock() = getSystemService(AlarmManager::class.java)!!

fun Context.notifications() = getSystemService(NotificationManager::class.java)!!

fun Context.exact() = Build.VERSION.SDK_INT < 31 || clock().canScheduleExactAlarms()

private const val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

fun register(c: Context, time: Long) {
    val p = PendingIntent.getBroadcast(c, 1, Intent(c, Wake::class.java), flags)
    if (time == Long.MAX_VALUE) {
        c.clock().cancel(p)
        return
    }
    if (c.exact())
        try {
            c.clock().setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, p)
            return
        } catch (_: SecurityException) {}
    c.clock().setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, p)
}

@AndroidEntryPoint
class Wake : BroadcastReceiver() {
    @Inject lateinit var repo: Repository

    override fun onReceive(c: Context, i: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                repo.reconcile(i.action == Intent.ACTION_BOOT_COMPLETED)
            } finally {
                pending.finish()
            }
        }
    }
}

class Silence : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        c.stopService(Intent(c, Ring::class.java))
    }
}

fun dismiss(c: Context, id: String) {
    c.notifications().cancel(id, 10)
    if (Ring.current == id) c.stopService(Intent(c, Ring::class.java))
}

fun alert(c: Context, id: String, voice: String?, prefs: Preferences) {
    val manager = c.notifications()
    val buzz = prefs["vibration"] != "Off"
    val channel = if (buzz) "reminders" else "quiet"
    manager.createNotificationChannel(
        NotificationChannel(
                channel,
                "Medicine reminders • " + if (buzz) "vibrate" else "silent vibration",
                NotificationManager.IMPORTANCE_HIGH,
            )
            .apply {
                setSound(null, null)
                enableVibration(buzz)
            }
    )
    fun open(action: String) =
        PendingIntent.getActivity(
            c,
            0,
            Intent(c, MainActivity::class.java).apply {
                data = Uri.parse("mitra://alarm/$id/$action")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            flags,
        )
    val n =
        NotificationCompat.Builder(c, channel)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(c.getString(R.string.reminder))
            .setContentText("Open to review privately")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setContentIntent(open("Alarm"))
            .setAutoCancel(true)
            .addAction(0, c.getString(R.string.taken), open("TAKEN"))
            .addAction(0, c.getString(R.string.action_35), open("SNOOZED"))
            .addAction(
                0,
                c.getString(R.string.action_33),
                PendingIntent.getBroadcast(c, 0, Intent(c, Silence::class.java), flags),
            )
    if (Build.VERSION.SDK_INT < 34 || manager.canUseFullScreenIntent())
        n.setFullScreenIntent(open("Alarm"), true)
    val note = n.build()
    runCatching { manager.notify(id, 10, note) }
    val service =
        Intent(c, Ring::class.java)
            .putExtra("id", id)
            .putExtra("note", note)
            .putExtra("voice", voice)
            .putExtra("mode", prefs["sound"])
            .putExtra("tone", prefs["tone"])
            .putExtra("volume", prefs["volume"].toFloatOrNull() ?: 1f)
    runCatching { c.startForegroundService(service) }
        .onFailure {
            val fallback =
                NotificationChannel(
                    "fallback",
                    "System alarm fallback",
                    NotificationManager.IMPORTANCE_HIGH,
                )
            manager.createNotificationChannel(fallback)
            runCatching { manager.notify(id, 10, n.setChannelId("fallback").build()) }
        }
}

class Ring : Service() {
    companion object {
        @Volatile var current = ""
    }

    private var player: ExoPlayer? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onBind(i: Intent?) = null

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        val note = i?.getParcelableExtra<Notification>("note") ?: return START_NOT_STICKY
        startForeground(11, note)
        current = i.getStringExtra("id").orEmpty()
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ stopSelf() }, 60000)
        player?.release()
        val voice = i.getStringExtra("voice")?.let { File(it) }?.takeIf { it.exists() }
        val mode = i.getStringExtra("mode")
        val standard = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val tone =
            i.getStringExtra("tone")?.takeIf { it.isNotBlank() }?.let { Uri.fromFile(File(it)) }
                ?: standard
        player =
            ExoPlayer.Builder(this).build().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_ALARM).build(), false)
                volume = i.getFloatExtra("volume", 1f).coerceIn(0f, 1f)
                var failed = false
                addListener(
                    object : Player.Listener {
                        override fun onPlayerError(error: PlaybackException) {
                            if (failed) {
                                stopSelf()
                                return
                            }
                            failed = true
                            setMediaItem(MediaItem.fromUri(standard))
                            prepare()
                            play()
                        }
                    }
                )
                if (voice != null && mode in listOf("Voice", "Both"))
                    addMediaItem(MediaItem.fromUri(Uri.fromFile(voice)))
                if (voice == null || mode != "Voice") addMediaItem(MediaItem.fromUri(tone))
                repeatMode = Player.REPEAT_MODE_ALL
                prepare()
                play()
            }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        player?.release()
        current = ""
        super.onDestroy()
    }
}
