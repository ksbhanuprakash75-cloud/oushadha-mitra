package com.oushadhamitra.app.presentation

import android.content.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.oushadhamitra.app.R
import com.oushadhamitra.app.alarm.*
import com.oushadhamitra.app.core.*
import com.oushadhamitra.app.data.*
import com.oushadhamitra.app.domain.*
import com.oushadhamitra.app.pdf.*
import java.time.*
import kotlinx.coroutines.*

@Composable
fun Timeline(screen: String, v: Model, go: (String) -> Unit) {
    val c = LocalContext.current
    val events by v.events.collectAsState()
    val meds by v.meds.collectAsState()
    val plans by v.plans.collectAsState()
    val stocks by v.stock.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(screen) {
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    val today = day(now)
    val visible = remember(events) { events.filter { it.status != "CANCELLED" } }
    val upcoming =
        remember(visible) {
            visible.filter { it.status in listOf("SCHEDULED", "SNOOZED") }.sortedBy { it.due }
        }
    val missed =
        remember(visible) { visible.filter { it.status in listOf("MISSED", "UNCONFIRMED") } }
    val active = visible.filter { it.status == "TRIGGERED" }
    fun open(o: ReminderOccurrence) {
        v.event = o.id
        go("Alarm")
    }
    fun stop() {
        c.stopService(Intent(c, Ring::class.java))
    }
    if (screen == "Alarm") {
        val o = events.find { it.id == v.event }
        Act(stringResource(R.string.action_33)) {
            stop()
            c.notifications().cancel("test", 10)
        }
        if (o == null) {
            Text(if (v.event == "test") "Test reminder" else "Reminder unavailable")
            Act(stringResource(R.string.action_36)) { go("Home") }
            return
        }
        val m = meds.find { it.id == plans.find { p -> p.id == o.plan }?.medicine }
        Panel {
            Title(stamp(o.due))
            m?.let { Photo(it.photo) }
            Text(o.label)
            Text(o.status)
            if (m != null && m.doc.isNotEmpty())
                Act(stringResource(R.string.action_34)) {
                    v.focus = m.id
                    go("Prescription")
                }
        }
        if (o.status == "TRIGGERED") {
            for (status in listOf("TAKEN", "SKIPPED")) {
                val label =
                    stringResource(if (status == "TAKEN") R.string.taken else R.string.skipped)
                Act(label, status == "TAKEN") {
                    v.confirm("Record $label for ${o.label}?") {
                        v.runJob({ go("Home") }) { v.repo.action(o.id, status) }
                    }
                }
            }
            var mins by remember { mutableStateOf("5") }
            Row {
                listOf(5, 10, 15).forEach {
                    TextButton({ mins = it.toString() }) { Text("$it min") }
                }
            }
            Field("Snooze minutes • 1–1440", mins) { mins = it }
            Act(stringResource(R.string.action_35)) {
                v.runJob({ go("Home") }) { v.repo.action(o.id, "SNOOZED", mins.toInt()) }
            }
        }
        Act(stringResource(R.string.action_36)) { go("Home") }
        return
    }
    if (screen == "Home") {
        val daily = remember(visible, today) { visible.filter { day(it.original) == today } }
        val done = daily.count { it.status == "TAKEN" }
        val lost = daily.count { it.status in listOf("MISSED", "UNCONFIRMED") }
        Text("Welcome • " + stamp(now))
        active.forEach { Act("Review · " + it.label, true) { open(it) } }
        Panel {
            Text(stringResource(R.string.next))
            upcoming.firstOrNull()?.let {
                Title(stamp(it.due))
                Text(it.label)
                val remaining = maxOf(0, (it.due - now) / 1000)
                Text("In ${remaining/3600}h ${remaining/60%60}m ${remaining%60}s")
            } ?: Title(stringResource(R.string.action_38))
            LinearProgressIndicator(
                progress = { done.toFloat() / maxOf(1, daily.size) },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "$done confirmed • ${daily.count{it.status in listOf("SCHEDULED","TRIGGERED","SNOOZED")}} pending • $lost missed"
            )
        }
        if (missed.isNotEmpty()) Act("Missed or unconfirmed · ${missed.size}") { go("Missed") }
        stocks
            .filter { it.count <= 5 }
            .forEach { s ->
                meds
                    .find { it.id == s.id && it.active }
                    ?.let { m ->
                        Act("Low stock • ${m.name} · ${s.count}") {
                            v.focus = m.id
                            go("Stock")
                        }
                    }
            }
        Act(stringResource(R.string.import_pdf), true) { go("Import PDF") }
        Act(stringResource(R.string.add)) {
            v.draft = Draft()
            go("Add medicine")
        }
        Act(
            if (c.exact() && c.notifications().areNotificationsEnabled())
                "Alarm permissions enabled"
            else "Check alarm permissions"
        ) {
            go("Diagnostics")
        }
        Title(stringResource(R.string.action_37))
    }
    if (screen == "History") {
        Text("User confirmations do not verify consumption.")
        Act(stringResource(R.string.action_17)) { go("Calendar") }
        Act(stringResource(R.string.action_18)) { go("Reports") }
        Act("Missed · ${missed.size}") { go("Missed") }
    }
    var date by remember { mutableStateOf(today) }
    if (screen == "Calendar") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton({ date = date.minusDays(1) }) { Text(stringResource(R.string.action_52)) }
            Text(date.toString())
            TextButton({ date = date.plusDays(1) }) { Text(stringResource(R.string.action_53)) }
        }
    }
    if (screen == "Missed")
        Text(
            "These reminders have no confirmation. This record does not establish whether a dose was taken."
        )
    var range by remember { mutableStateOf("7") }
    var q by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    if (screen != "Home") {
        Field("Search patient or medicine", q) { q = it }
        Pick(
            "Status",
            filter,
            listOf(
                "All",
                "TAKEN",
                "SKIPPED",
                "SCHEDULED",
                "SNOOZED",
                "TRIGGERED",
                "MISSED",
                "UNCONFIRMED",
            ),
        ) {
            filter = it
        }
    }
    val rows =
        remember(screen, date, range, visible, q, filter, today) {
            when (screen) {
                "Home" -> upcoming.take(3)
                "Schedule" -> active + upcoming
                "Missed" -> missed.reversed()
                "Calendar" -> visible.filter { day(it.original) == date }
                else ->
                    visible.asReversed().filter {
                        it.status !in listOf("SCHEDULED", "SNOOZED", "TRIGGERED") &&
                            (screen != "Reports" ||
                                day(it.original) in today.minusDays(range.toLong() - 1)..today)
                    }
            }.filter { it.label.contains(q, true) && (filter == "All" || it.status == filter) }
        }
    if (screen == "Reports") {
        Pick("Last days", range, listOf("7", "30")) { range = it }
        val summary = rows.groupingBy { it.status }.eachCount().entries.joinToString(" • ")
        Text(summary)
        val export =
            rememberLauncherForActivityResult(CreateDocument("application/pdf")) { uri ->
                if (uri != null)
                    v.runJob({ v.message = "Report saved" }) {
                        c.report(
                            uri,
                            listOf("Last $range days • $summary") +
                                rows.map { stamp(it.original) + " " + it.label + " " + it.status },
                        )
                    }
            }
        Act("Export private report") {
            v.confirm(
                "The chosen location will receive personal health information. Choose a trusted local folder."
            ) {
                export.launch("Mitra-$today.pdf")
            }
        }
    }
    if (rows.isEmpty()) Text("No reminders here")
    var limit by remember { mutableIntStateOf(20) }
    rows.take(limit).forEach { o ->
        Panel {
            Title(stamp(if (screen in listOf("Schedule", "Home")) o.due else o.original))
            Text(o.label)
            Text(o.status)
            if (o.status == "TRIGGERED") Act("Review", true) { open(o) }
            if (screen in listOf("Missed", "History") && o.status != "TRIGGERED") {
                listOf("TAKEN", "SKIPPED")
                    .filter { it != o.status }
                    .forEach { status ->
                        Act("Correct to $status") {
                            v.confirm(
                                "Change this record to $status? Tracked stock will be adjusted."
                            ) {
                                v.runJob { v.repo.action(o.id, status, correction = true) }
                            }
                        }
                    }
            }
        }
    }
    if (rows.size > limit) Act("Show more") { limit += 20 }
}
