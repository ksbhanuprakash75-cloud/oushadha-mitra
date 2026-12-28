package com.oushadhamitra.app.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.withTransaction
import com.oushadhamitra.app.alarm.*
import com.oushadhamitra.app.domain.*
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.*
import javax.inject.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.*

val Context.preferences by preferencesDataStore("preferences")

operator fun Preferences.get(name: String) = this[stringPreferencesKey(name)].orEmpty()

suspend fun Context.setting(name: String, value: String) {
    preferences.edit { it[stringPreferencesKey(name)] = value }
}

fun Schedule.rule() = Rule(Mode.valueOf(mode), start, end, times, extra, firstTaken)

fun Rule.preview(zone: ZoneId = ZoneId.systemDefault()): List<Long> {
    val a = LocalDate.parse(start)
    val b = LocalDate.parse(end)
    require(b <= a.plusYears(5) && times.length <= 120 && a.year in 1900..2200)
    val list =
        between(
            a.minusDays(2).atStartOfDay(zone).toInstant(),
            b.plusDays(3).atStartOfDay(zone).toInstant(),
            zone,
        )
    require(list.size < 10000)
    return list
}

@Singleton
class Repository @Inject constructor(val db: Db, @ApplicationContext val context: Context) {
    val dao = db.store()
    private val mutex = Mutex()

    private suspend fun retire(id: String) {
        for (s in dao.active().filter { it.medicine == id }) {
            dao.put(s.copy(active = false))
            dao.pending()
                .filter { it.plan == s.id }
                .forEach {
                    if (it.status == "TRIGGERED") dismiss(context, it.id)
                    dao.put(
                        it.copy(
                            status = if (it.status == "SCHEDULED") "CANCELLED" else "UNCONFIRMED"
                        )
                    )
                }
        }
    }

    suspend fun archive(m: Medicine) {
        db.withTransaction {
            retire(m.id)
            dao.put(m.copy(active = false))
        }
        reconcile()
    }

    suspend fun save(m: Medicine, r: Rule) {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val list = r.preview(zone).filter { it >= now }
        require(list.isNotEmpty()) { "No future reminders" }
        val plan =
            Schedule(
                uid(),
                m.id,
                r.mode.name,
                r.start,
                r.end,
                r.times,
                r.extra,
                r.firstTaken,
                zone.id,
                now,
                true,
            )
        db.withTransaction {
            require(dao.getPatient(m.patient) != null)
            retire(m.id)
            dao.put(m)
            dao.put(plan)
            r.times
                .split(",")
                .map { it.trim() }
                .distinct()
                .forEach { dao.put(ScheduleTime(uid(), plan.id, it)) }
            generate(plan, m, list)
            dao.put(AuditLog(uid(), "Confirmed plan " + plan.id, now))
        }
        reconcile()
    }

    private suspend fun generate(s: Schedule, m: Medicine, list: List<Long>) {
        val label =
            listOf(dao.getPatient(m.patient)!!.name, m.name, m.dosage, m.instructions)
                .joinToString(" • ")
        dao.insertAll(
            list.map { ReminderOccurrence(s.id + "_" + it, s.id, it, it, "SCHEDULED", label, 0) }
        )
    }

    suspend fun adjust(id: String, count: Int) =
        db.withTransaction {
            require(count >= 0)
            val old = dao.getMedicineStock(id)?.count ?: 0
            dao.put(MedicineStock(id, id, count))
            dao.put(StockTransaction(uid(), id, count - old, System.currentTimeMillis()))
        }

    suspend fun action(id: String, status: String, minutes: Int = 5, correction: Boolean = false) {
        db.withTransaction {
            val o = dao.getReminderOccurrence(id) ?: return@withTransaction
            if (o.status == status || (!correction && o.status != "TRIGGERED"))
                return@withTransaction
            require(status in listOf("TAKEN", "SKIPPED", "SNOOZED"))
            val now = System.currentTimeMillis()
            val m = dao.getSchedule(o.plan)!!.medicine
            val delta = stockDelta(o.status, status)
            dao.getMedicineStock(m)?.let {
                if (delta != 0) {
                    dao.put(it.copy(count = it.count + delta))
                    dao.put(StockTransaction(uid(), m, delta, now))
                }
            }
            dao.put(
                o.copy(
                    status = status,
                    due = if (status == "SNOOZED") snooze(now, minutes) else o.due,
                    repeats = 0,
                )
            )
            dao.put(MedicationLog(uid(), id, status, now))
            dao.put(AuditLog(uid(), "$id ${o.status} → $status", now))
        }
        dismiss(context, id)
        reconcile()
    }

    suspend fun reconcile(reboot: Boolean = false) =
        mutex.withLock {
            val prefs = context.preferences.data.first()
            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            val alerts = mutableListOf<ReminderOccurrence>()
            var next = Long.MAX_VALUE
            db.withTransaction {
                val plans = dao.active().filter { it.zone != zone.id && it.mode != "Interval" }
                for (s in plans) {
                    val list = s.rule().preview(zone).filter { it > now }
                    val wanted = list.toSet()
                    dao.pending()
                        .filter {
                            it.plan == s.id &&
                                it.original > now &&
                                it.status == "SCHEDULED" &&
                                it.original !in wanted
                        }
                        .forEach { dao.put(it.copy(status = "CANCELLED")) }
                    for (t in list) {
                        val old = dao.getReminderOccurrence(s.id + "_" + t)
                        if (old?.status == "CANCELLED") dao.put(old.copy(status = "SCHEDULED"))
                    }
                    generate(s, dao.getMedicine(s.medicine)!!, list)
                    dao.put(s.copy(zone = zone.id))
                }
                for (o in dao.due(now)) {
                    val state = recovery(o.due, now, o.status)
                    var item = o.copy(status = state)
                    if (state == "TRIGGERED") {
                        val limit = prefs["repeat"].toIntOrNull()?.coerceIn(0, 3) ?: 0
                        val elapsed = ((now - o.due) / 300000).toInt().coerceIn(0, limit)
                        if (reboot || o.status != "TRIGGERED" || elapsed > o.repeats) {
                            item = item.copy(repeats = elapsed)
                            alerts.add(item)
                        }
                        next =
                            minOf(
                                next,
                                o.due + if (elapsed < limit) (elapsed + 1) * 300000L else 1800000L,
                            )
                    } else if (state == "SCHEDULED" || state == "SNOOZED") next = minOf(next, o.due)
                    else dismiss(context, o.id)
                    if (o != item) dao.put(item)
                }
                next = minOf(next, dao.nextTime() ?: Long.MAX_VALUE)
            }
            register(context, next)
            for (o in alerts) {
                if (dao.getReminderOccurrence(o.id)?.status != "TRIGGERED") continue
                val m = dao.getMedicine(dao.getSchedule(o.plan)!!.medicine)!!
                val voice = dao.getVoiceRecording(m.voice.ifBlank { prefs["voice"] })?.path
                alert(context, o.id, voice, prefs)
            }
        }
}
