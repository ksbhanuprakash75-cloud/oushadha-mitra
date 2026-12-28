package com.oushadhamitra.app.presentation

import android.content.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.oushadhamitra.app.R
import com.oushadhamitra.app.alarm.*
import com.oushadhamitra.app.core.*
import com.oushadhamitra.app.data.*
import com.oushadhamitra.app.domain.*
import com.oushadhamitra.app.pdf.*
import java.time.*
import kotlinx.coroutines.*

@Composable
fun Photo(path: String) {
    if (path.isBlank()) return
    val bitmap by
        produceState<android.graphics.Bitmap?>(null, path) {
            value =
                withContext(Dispatchers.IO) {
                    val opt = android.graphics.BitmapFactory.Options()
                    opt.inJustDecodeBounds = true
                    android.graphics.BitmapFactory.decodeFile(path, opt)
                    opt.inJustDecodeBounds = false
                    opt.inSampleSize = maxOf(1, maxOf(opt.outWidth, opt.outHeight) / 400)
                    android.graphics.BitmapFactory.decodeFile(path, opt)
                }
        }
    bitmap?.let { Image(it.asImageBitmap(), "Medicine photo", Modifier.height(130.dp)) }
}

@Composable
fun Editor(screen: String, v: Model, go: (String) -> Unit) {
    val d = v.draft
    val c = LocalContext.current
    val people by v.people.collectAsState()
    val meds by v.meds.collectAsState()
    val plans by v.plans.collectAsState()
    val docs by v.docs.collectAsState()
    val voices by v.voices.collectAsState()
    val stocks by v.stock.collectAsState()
    val doc = docs.find { it.id == d.document }
    val pdf =
        rememberLauncherForActivityResult(OpenDocument()) { uri ->
            if (uri != null)
                v.runJob({ go("Verify") }) {
                    val file = c.readPdf(uri)
                    v.dao.put(file)
                    v.draft = Draft(doc = file)
                }
        }
    val photo =
        rememberLauncherForActivityResult(OpenDocument()) { u ->
            if (u != null) v.runJob { d.photo = c.copyLocal(u).path }
        }
    when (screen) {
        "Medicines" -> {
            Act(stringResource(R.string.add), true) {
                v.draft = Draft()
                go("Add medicine")
            }
            Act(stringResource(R.string.import_pdf)) { go("Import PDF") }
            var q by remember { mutableStateOf("") }
            Field("Search medicines", q) { q = it }
            if (meds.none { it.active }) Text("No active medicines")
            meds
                .filter { it.active && it.name.contains(q, true) }
                .forEach { m ->
                    val plan = plans.find { it.medicine == m.id && it.active }
                    Panel {
                        Photo(m.photo)
                        Title(m.name)
                        Text("${people.find{it.id==m.patient}?.name} • ${m.dosage}")
                        Text("${plan?.mode} • ${plan?.times} • through ${plan?.end}")
                        if (plan != null && LocalDate.parse(plan.end) < LocalDate.now())
                            Text("Schedule ended")
                        Act(stringResource(R.string.action_7)) {
                            v.draft = Draft(m, plan)
                            go("Edit medicine")
                        }
                        Act("Stock · ${stocks.find{it.id==m.id}?.count?:"Untracked"}") {
                            v.focus = m.id
                            go("Stock")
                        }
                        if (m.doc != "")
                            Act(stringResource(R.string.action_34)) {
                                v.focus = m.id
                                go("Prescription")
                            }
                        Act(stringResource(R.string.action_48)) {
                            v.confirm(
                                "Archive ${m.name} and cancel future reminders? History stays on this device."
                            ) {
                                v.runJob { v.repo.archive(m) }
                            }
                        }
                    }
                }
        }
        "Stock" -> {
            val m = meds.find { it.id == v.focus } ?: return
            Title(m.name)
            var n by remember {
                mutableStateOf(stocks.find { it.id == m.id }?.count?.toString().orEmpty())
            }
            Field("Remaining dose units", n) { n = it }
            Text("Each Taken confirmation uses one dose unit. A correction reverses it.")
            Act(stringResource(R.string.save), true) {
                v.runJob({ go("Medicines") }) { v.repo.adjust(m.id, n.toInt()) }
            }
        }
        "Import PDF" -> {
            Text(
                "Select a local PDF up to 12 MB and 80 pages. Check every field against the original. Scans require manual entry."
            )
            Act(stringResource(R.string.action_28), true) { pdf.launch(arrayOf("application/pdf")) }
            Act(stringResource(R.string.action_29)) {
                v.draft = Draft()
                go("Add medicine")
            }
            docs.forEachIndexed { i, file ->
                Act("Document ${i+1} · ${file.original.take(35)}") {
                    v.draft = Draft(doc = file)
                    go("Verify")
                }
            }
        }
        "Configure" -> {
            Title(d.name + " • " + d.dose)
            Pick("Recurrence", d.mode, Mode.entries.map { it.name }) {
                d.mode = it
                d.extra = ""
            }
            Field("Start • YYYY-MM-DD", d.start) { d.start = it }
            Field("End inclusive • YYYY-MM-DD", d.end) { d.end = it }
            Field(
                when (d.mode) {
                    "Interval",
                    "Once" -> "First time • HH:mm"
                    "Event" -> "Daily event times • HH:mm"
                    else -> "Times • HH:mm, HH:mm"
                },
                d.times,
            ) {
                d.times = it
            }
            val label =
                when (d.mode) {
                    "Interval" -> "Elapsed minutes between reminders"
                    "Dates" -> "Dates • YYYY-MM-DD, YYYY-MM-DD"
                    "Weekdays" -> "Days • Mon 1 to Sun 7, comma separated"
                    "Event" -> "Minutes from event • signed offset"
                    else -> ""
                }
            if (label != "") Field(label, d.extra) { d.extra = it }
            Text(
                "Weekly repeats on the start weekday. Verify exact times. Never derive an interval from a daily frequency."
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(d.taken, { d.taken = it })
                Text("First dose already taken • omit first reminder")
            }
            Act(stringResource(R.string.action_31), true) {
                v.runJob({ go("Preview") }) {
                    val list = d.rule().preview().filter { it > System.currentTimeMillis() }
                    require(list.isNotEmpty()) { "No upcoming times. Check dates and rule." }
                    v.preview = list
                }
            }
        }
        "Preview" -> {
            val m = d.medicine()
            Title(people.find { it.id == d.patient }?.name.orEmpty() + " • " + m.name)
            Text(m.dosage + "\n" + m.instructions)
            Text("${d.mode} • ${d.start} to ${d.end} • ${ZoneId.systemDefault()}")
            Text("${v.preview.size} upcoming • first 20 shown")
            v.preview.take(20).forEach { Text(stamp(it)) }
            Act(stringResource(R.string.action_32), true) {
                v.confirm(
                    "I checked the patient, medicine, dosage, instructions and times against the original. Replace this medicine’s future schedule?"
                ) {
                    v.runJob({
                        v.focus = m.id
                        go("Medicines")
                    }) {
                        v.repo.save(m, d.rule())
                    }
                }
            }
        }
        else -> {
            if (doc != null) {
                if (doc.original.isEmpty()) Text("No readable text. Enter all details manually.")
                d.parsed.warnings.forEach { Text(it, color = MaterialTheme.colorScheme.error) }
                Text(
                    "Patient on form · " +
                        d.f["Patient"].orEmpty() +
                        "   Duration · " +
                        d.f["Duration"].orEmpty()
                )
                var show by remember { mutableStateOf(false) }
                Act(stringResource(R.string.action_30)) { show = !show }
                if (show) Text(doc.original.take(30000))
            }
            val form: @Composable () -> Unit = {
                val names = people.mapIndexed { i, p -> "${i+1}. ${p.name}" }
                Pick(
                    stringResource(R.string.patient),
                    names.getOrNull(people.indexOfFirst { it.id == d.patient }).orEmpty(),
                    names,
                ) {
                    d.patient = people[names.indexOf(it)].id
                }
                Act(stringResource(R.string.action_21)) { go("Patient") }
                Field(stringResource(R.string.action_23), d.name) { d.name = it }
                Field(stringResource(R.string.action_24), d.dose) { d.dose = it }
                Field(stringResource(R.string.action_25), d.notes) { d.notes = it }
                Photo(d.photo)
                Act(stringResource(R.string.action_26)) { photo.launch(arrayOf("image/*")) }
                val choices = listOf("Default") + voices.mapIndexed { i, r -> "${i+1}. ${r.name}" }
                Pick("Voice", choices[voices.indexOfFirst { it.id == d.voice } + 1], choices) {
                    d.voice = voices.getOrNull(choices.indexOf(it) - 1)?.id.orEmpty()
                }
                Act(stringResource(R.string.action_27), true) {
                    if (d.patient.isBlank() || d.name.isBlank() || d.dose.isBlank())
                        v.message = "Select a patient, name and verified dosage."
                    else go("Configure")
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth >= 600.dp && doc != null)
                    Row {
                        Column(Modifier.weight(1f)) { DocumentPage(doc, v, null, false) }
                        Column(Modifier.weight(1f)) { form() }
                    }
                else
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (doc != null) DocumentPage(doc, v, null, false)
                        form()
                    }
            }
        }
    }
}
