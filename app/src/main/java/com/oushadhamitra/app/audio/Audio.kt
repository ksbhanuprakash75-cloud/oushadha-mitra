package com.oushadhamitra.app.audio

import android.content.*
import android.media.*
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleStartEffect
import com.oushadhamitra.app.R
import com.oushadhamitra.app.alarm.*
import com.oushadhamitra.app.core.*
import com.oushadhamitra.app.data.*
import com.oushadhamitra.app.domain.*
import com.oushadhamitra.app.pdf.*
import com.oushadhamitra.app.presentation.Model
import java.io.File
import java.time.*
import kotlinx.coroutines.*

private class Session(val context: Context) {
    var recorder: MediaRecorder? = null
    var player: MediaPlayer? = null
    var temp: File? = null

    fun release() {
        recorder?.release()
        recorder = null
        player?.release()
        player = null
        temp?.delete()
        temp = null
    }

    fun start() {
        release()
        temp = File(context.filesDir, uid() + ".m4a")
        recorder = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
        recorder!!.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setOutputFile(temp!!.path)
            prepare()
            start()
        }
    }

    fun play(path: String) {
        player?.release()
        player = MediaPlayer()
        player!!.apply {
            setDataSource(path)
            prepare()
            start()
        }
    }
}

@Composable
fun AudioScreen(v: Model, record: Boolean, go: (String) -> Unit) {
    val c = LocalContext.current
    val session = remember { Session(c) }
    var stage by remember { mutableStateOf("Ready") }
    var name by remember { mutableStateOf("") }
    val voices by v.voices.collectAsState()
    val prefs by v.prefs.collectAsState()
    LifecycleStartEffect(Unit) {
        onStopOrDispose {
            session.release()
            stage = "Ready"
        }
    }
    fun attempt(block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            session.release()
            stage = "Ready"
            v.message = "Audio unavailable. Check microphone and recording length."
        }
    }
    val mic =
        rememberLauncherForActivityResult(RequestPermission()) { granted ->
            if (granted)
                attempt {
                    session.start()
                    stage = "Recording"
                }
            else v.message = "Microphone permission required for recording"
        }
    if (record) {
        Field(stringResource(R.string.action_42), name) { name = it }
        Text(stage)
        if (stage in listOf("Ready", "Stopped"))
            Act(if (stage == "Ready") "Record" else "Record again", true) {
                mic.launch(android.Manifest.permission.RECORD_AUDIO)
            }
        if (stage == "Recording")
            Act(stringResource(R.string.action_44)) {
                attempt {
                    session.recorder!!.pause()
                    stage = "Paused"
                }
            }
        if (stage == "Paused")
            Act(stringResource(R.string.action_45)) {
                attempt {
                    session.recorder!!.resume()
                    stage = "Recording"
                }
            }
        if (stage in listOf("Recording", "Paused"))
            Act(stringResource(R.string.action_46), true) {
                attempt {
                    session.recorder!!.stop()
                    session.recorder!!.release()
                    session.recorder = null
                    stage = "Stopped"
                }
            }
        if (stage == "Stopped") {
            Act(stringResource(R.string.action_11)) {
                attempt { session.play(session.temp!!.path) }
            }
            Act(stringResource(R.string.action_43), true) {
                if (name.isBlank()) v.message = "Enter a name"
                else {
                    val r = VoiceRecording(uid(), name, session.temp!!.path)
                    session.temp = null
                    v.runJob({ go("Voices") }) { v.dao.put(r) }
                }
            }
        }
    } else {
        Act(stringResource(R.string.action_41), true) { go("Record") }
        if (voices.isEmpty()) Text("No recordings yet")
        voices.forEach { r ->
            key(r.id) {
                var label by remember { mutableStateOf(r.name) }
                Panel {
                    Field("Recording", label) { label = it }
                    Act(stringResource(R.string.action_49)) {
                        v.runJob {
                            require(label.isNotBlank())
                            v.dao.put(r.copy(name = label))
                        }
                    }
                    Act(stringResource(R.string.action_50)) { attempt { session.play(r.path) } }
                    Act(if (prefs["voice"] == r.id) "Default • clear" else "Use as default") {
                        v.setting("voice", if (prefs["voice"] == r.id) "" else r.id)
                    }
                    Act(stringResource(R.string.action_47)) {
                        v.confirm(
                            "Delete recording? Assigned reminders fall back to the system alarm."
                        ) {
                            session.release()
                            v.runJob {
                                v.dao.removeVoice(r.id)
                                File(r.path).delete()
                            }
                        }
                    }
                }
            }
        }
    }
    Act("Stop preview") {
        session.player?.release()
        session.player = null
    }
}
