package com.oushadhamitra.app.presentation

import androidx.compose.runtime.*
import androidx.datastore.preferences.core.emptyPreferences
import androidx.lifecycle.*
import com.oushadhamitra.app.data.*
import com.oushadhamitra.app.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.*
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

fun stamp(t: Long) =
    Instant.ofEpochMilli(t)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("dd MMM yyyy • HH:mm"))

fun day(t: Long) = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalDate()

class Draft(m: Medicine? = null, s: Schedule? = null, doc: Prescription? = null) {
    val parsed = parse(doc?.original.orEmpty())
    val f = parsed.fields
    val id = m?.id ?: uid()
    var patient by mutableStateOf(m?.patient.orEmpty())
    var name by mutableStateOf(m?.name ?: f["Medicine"].orEmpty())
    var dose by mutableStateOf(m?.dosage ?: f["Dosage"].orEmpty())
    var notes by
        mutableStateOf(
            m?.instructions ?: listOfNotNull(f["Food"], f["Instructions"]).joinToString("\n")
        )
    var photo by mutableStateOf(m?.photo.orEmpty())
    var voice by mutableStateOf(m?.voice.orEmpty())
    val document = m?.doc ?: doc?.id.orEmpty()
    var mode by mutableStateOf(s?.mode ?: f["Frequency"].orEmpty())
    var start by mutableStateOf(s?.start ?: f["Start"].orEmpty())
    var end by mutableStateOf(s?.end ?: f["End"].orEmpty())
    var times by mutableStateOf(s?.times ?: f["Times"].orEmpty())
    var extra by
        mutableStateOf(
            s?.extra
                ?: f[
                        when (mode) {
                            "Interval" -> "Interval minutes"
                            "Dates" -> "Dates"
                            "Weekdays" -> "Weekdays"
                            else -> "Offset minutes"
                        }]
                    .orEmpty()
        )
    var taken by mutableStateOf(s?.firstTaken ?: false)

    fun medicine() =
        Medicine(id, patient, name.trim(), dose.trim(), notes, photo, document, voice, true)

    fun rule() = Rule(Mode.valueOf(mode), start, end, times, extra, taken)
}

@HiltViewModel
class Model @Inject constructor(val repo: Repository) : ViewModel() {
    val dao = repo.dao

    private fun <T> Flow<List<T>>.state() =
        stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val people = dao.watchPatient().state()
    val docs = dao.watchPrescription().state()
    val meds = dao.watchMedicine().state()
    val plans = dao.watchSchedule().state()
    val events = dao.watchReminderOccurrence().map { it.sortedBy { e -> e.original } }.state()
    val voices = dao.watchVoiceRecording().state()
    val marks = dao.watchPdfHighlight().state()
    val stock = dao.watchMedicineStock().state()
    val prefs =
        repo.context.preferences.data.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            emptyPreferences(),
        )
    var draft by mutableStateOf(Draft())
    var focus by mutableStateOf("")
    var event by mutableStateOf("")
    var message by mutableStateOf("")
    var busy by mutableStateOf(false)
    var preview by mutableStateOf(listOf<Long>())
    var confirmation by mutableStateOf<Pair<String, () -> Unit>?>(null)

    fun confirm(text: String, block: () -> Unit) {
        confirmation = text to block
    }

    fun runJob(done: () -> Unit = {}, work: suspend () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { work() }
                done()
            } catch (e: Exception) {
                message = e.message?.take(160) ?: "Check the file and all required fields"
            } finally {
                busy = false
            }
        }
    }

    fun setting(k: String, v: String) {
        viewModelScope.launch { repo.context.setting(k, v) }
    }

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repo.reconcile() }
                .onFailure { message = "Reminder recovery failed. Check settings." }
        }
    }
}
