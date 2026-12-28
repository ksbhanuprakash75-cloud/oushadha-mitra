package com.oushadhamitra.app.domain

import java.time.*

enum class Mode {
    Once,
    Daily,
    Interval,
    Weekly,
    Weekdays,
    Dates,
    Event,
}

data class Rule(
    val mode: Mode,
    val start: String,
    val end: String,
    val times: String,
    val extra: String = "",
    val firstTaken: Boolean = false,
) {
    // A known recurring event needs an explicit local clock time and signed offset.
    fun between(from: Instant, to: Instant, zone: ZoneId): List<Long> {
        val a = LocalDate.parse(start)
        val b = LocalDate.parse(end)
        require(!b.isBefore(a))
        val clocks =
            times
                .split(",")
                .map {
                    LocalTime.parse(it.trim()).also { t -> require(t.second == 0 && t.nano == 0) }
                }
                .distinct()
                .sorted()
        val anchor = a.atTime(clocks.first()).atZone(zone).toInstant()
        if (mode == Mode.Interval) {
            require(clocks.size == 1)
            val step = extra.toLong().also { require(it in 1..525600) } * 60
            val n = maxOf(if (firstTaken) 1L else 0L, Duration.between(anchor, from).seconds / step)
            return generateSequence(anchor.plusSeconds(n * step)) { it.plusSeconds(step) }
                .takeWhile { it <= to && it < b.plusDays(1).atStartOfDay(zone).toInstant() }
                .filter { it >= from }
                .take(50000)
                .map { it.toEpochMilli() }
                .toList()
        }
        val days =
            if (mode == Mode.Weekdays)
                extra.split(",").map { it.trim().toInt().also { d -> require(d in 1..7) } }
            else emptyList()
        val dates =
            if (mode == Mode.Dates)
                extra.split(",").map { LocalDate.parse(it.trim()).also { d -> require(d in a..b) } }
            else emptyList()
        val shift =
            if (mode == Mode.Event) extra.toLong().also { require(it in -1440..1440) } else 0L
        if (mode == Mode.Once) require(clocks.size == 1)
        val first =
            when (mode) {
                Mode.Dates -> dates.min()
                Mode.Weekdays ->
                    (0L..6L).map { a.plusDays(it) }.first { it.dayOfWeek.value in days }
                else -> a
            }
        val result = sortedSetOf<Long>()
        var d = maxOf(a, from.atZone(zone).toLocalDate().minusDays(2))
        while (d <= b && d <= to.atZone(zone).toLocalDate().plusDays(2)) {
            if (
                when (mode) {
                    Mode.Once -> d == a
                    Mode.Weekly -> d.dayOfWeek == a.dayOfWeek
                    Mode.Weekdays -> d.dayOfWeek.value in days
                    Mode.Dates -> d in dates
                    else -> true
                }
            )
                for (t in clocks) {
                    val i = d.atTime(t).atZone(zone).plusMinutes(shift).toInstant()
                    if (i in from..to && !(firstTaken && d == first && t == clocks.first()))
                        result.add(i.toEpochMilli())
                }
            d = d.plusDays(1)
        }
        return result.toList()
    }
}

fun recovery(due: Long, now: Long, status: String) =
    when {
        due > now -> status
        status == "TRIGGERED" -> if (now - due >= 1800000) "UNCONFIRMED" else status
        status !in listOf("SCHEDULED", "SNOOZED") -> status
        now - due >= 1800000 -> "MISSED"
        else -> "TRIGGERED"
    }

fun stockDelta(old: String, new: String) =
    (if (old == "TAKEN") 1 else 0) - (if (new == "TAKEN") 1 else 0)

fun snooze(now: Long, minutes: Int) = now + minutes.also { require(it in 1..1440) } * 60000L
