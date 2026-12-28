import com.oushadhamitra.app.domain.*
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class RulesTest {
    val utc = ZoneId.of("UTC")
    val a = Instant.parse("2024-02-28T00:00:00Z")
    val b = a.plusSeconds(86400 * 3)
    val daily = Rule(Mode.Daily, "2024-02-28", "2024-03-01", "06:00")

    @Test
    fun leap() {
        assertEquals(3, daily.between(a, b, utc).size)
    }

    @Test
    fun duplicate() {
        assertEquals(3, daily.copy(times = "06:00,06:00").between(a, b, utc).size)
    }

    @Test
    fun interval() {
        val times = daily.copy(mode = Mode.Interval, extra = "480").between(a, b, utc)
        assertEquals(9, times.size)
        assertEquals(
            listOf(6, 14, 22),
            times.take(3).map { Instant.ofEpochMilli(it).atZone(utc).hour },
        )
    }

    @Test
    fun edit() {
        assertNotEquals(daily.between(a, b, utc), daily.copy(times = "07:00").between(a, b, utc))
    }

    @Test
    fun firstTaken() {
        assertEquals(2, daily.copy(firstTaken = true).between(a, b, utc).size)
    }

    @Test
    fun dst() {
        val zone = ZoneId.of("America/New_York")
        val r = daily.copy(start = "2024-03-09", end = "2024-03-11")
        val t = a.plusSeconds(86400 * 20)
        val wall = r.between(a, t, zone)
        assertEquals(23 * 3600000L, wall[1] - wall[0])
        val elapsed = r.copy(mode = Mode.Interval, extra = "1440").between(a, t, zone)
        assertEquals(24 * 3600000L, elapsed[1] - elapsed[0])
    }

    @Test
    fun year() {
        val r = daily.copy(start = "2024-12-31", end = "2025-01-01")
        assertEquals(2, r.between(a, Instant.parse("2025-01-02T00:00:00Z"), utc).size)
    }

    @Test
    fun custom() {
        assertEquals(1, daily.copy(mode = Mode.Weekdays, extra = "4").between(a, b, utc).size)
    }

    @Test
    fun event() {
        assertEquals(
            a.plusSeconds(20700).toEpochMilli(),
            daily.copy(mode = Mode.Event, extra = "-15").between(a, b, utc).first(),
        )
    }

    @Test
    fun dates() {
        assertEquals(1, daily.copy(mode = Mode.Dates, extra = "2024-02-29").between(a, b, utc).size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalid() {
        daily.copy(mode = Mode.Interval, extra = "0").between(a, b, utc)
    }

    @Test
    fun ambiguous() {
        val p = parse("Medicine: A\nMedicine: B\nFrequency: twice daily")
        assertNull(p.fields["Medicine"])
        assertNull(p.fields["Times"])
        assertTrue(p.warnings.isNotEmpty())
    }

    @Test
    fun parsed() {
        assertEquals("A", parse("Patient: A").fields["Patient"])
    }

    @Test
    fun recovered() {
        assertEquals("MISSED", recovery(0, 1800000, "SCHEDULED"))
        assertEquals("UNCONFIRMED", recovery(0, 1800000, "TRIGGERED"))
        assertEquals("TRIGGERED", recovery(0, 0, "SCHEDULED"))
        assertEquals("TAKEN", recovery(0, 2000000, "TAKEN"))
    }

    @Test
    fun stock() {
        assertEquals(0, stockDelta("TAKEN", "TAKEN"))
        assertEquals(-1, stockDelta("SKIPPED", "TAKEN"))
        assertEquals(1, stockDelta("TAKEN", "SKIPPED"))
    }

    @Test
    fun snoozing() {
        assertEquals(600001L, snooze(1, 10))
    }

    @Test
    fun summerGapAndAutumnOverlap() {
        val zone = ZoneId.of("Europe/Berlin")
        for (day in listOf("2024-03-31", "2024-10-27")) {
            val rule = Rule(Mode.Once, day, day, "02:30")
            val local = LocalDate.parse(day)
            val first = local.atStartOfDay(zone).toInstant()
            val occurrence = rule.between(first, first.plusSeconds(90000), zone).single()
            val wall = Instant.ofEpochMilli(occurrence).atZone(zone)
            assertEquals(if (local.monthValue == 3) 3 else 2, wall.hour)
            assertEquals(30, wall.minute)
            assertEquals(ZoneOffset.ofHours(2), wall.offset)
        }
    }

    @Test
    fun localClockFollowsTimezone() {
        val india = ZoneId.of("Asia/Kolkata")
        val local = daily.between(a, b, india).first()
        assertEquals(6, Instant.ofEpochMilli(local).atZone(india).hour)
        assertEquals(19800000L, daily.between(a, b, utc).first() - local)
    }

    @Test
    fun expiredPlanReturnsNothing() {
        assertTrue(daily.between(b, b.plusSeconds(86400), utc).isEmpty())
    }

    @Test
    fun snoozeDoesNotModifyRule() {
        val original = daily.between(a, b, utc)
        assertEquals(original.first() + 900000, snooze(original.first(), 15))
        assertEquals(original, daily.between(a, b, utc))
        assertEquals("SNOOZED", recovery(5000, 4999, "SNOOZED"))
        assertEquals("TRIGGERED", recovery(5000, 5000, "SNOOZED"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidWeekday() {
        daily.copy(mode = Mode.Weekdays, extra = "0").between(a, b, utc)
    }
}
