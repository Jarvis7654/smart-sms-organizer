package dev.octoshrimpy.quik.util

import dev.octoshrimpy.quik.model.Reminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ReminderExtractorTest {

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 10): Long =
        Calendar.getInstance().apply {
            set(year, month, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun field(millis: Long, field: Int): Int =
        Calendar.getInstance().apply { timeInMillis = millis }.get(field)

    @Test
    fun flightWithPnrIsFlightNotTrain() {
        val now = millis(2026, Calendar.JANUARY, 10)
        val extracted = ReminderExtractor.extract(
            "IndiGo Flight 6E-214 (CCU to DEL) confirmed. PNR: K7X9PQ. Departure in 2 days at 07:40 AM from Terminal 2.",
            "AX-INDIGO-S", now
        )
        assertNotNull(extracted)
        assertEquals(Reminder.TYPE_FLIGHT, extracted!!.type)
    }

    @Test
    fun relativeBillDateInFourDays() {
        val now = millis(2026, Calendar.JANUARY, 10)
        val extracted = ReminderExtractor.extract(
            "Electricity bill of Rs. 1,840.00 for Consumer ID 50291844 is due in 4 days. Pay on time to avoid late fee.",
            "VM-WBSEDC-S", now
        )
        assertNotNull(extracted)
        assertEquals(Reminder.TYPE_BILL, extracted!!.type)
        assertEquals(14, field(extracted.dueDate, Calendar.DAY_OF_MONTH))
        assertEquals(Calendar.JANUARY, field(extracted.dueDate, Calendar.MONTH))
    }

    @Test
    fun twentyFourHourDepartureKeepsHour() {
        val now = millis(2026, Calendar.JANUARY, 10)
        val extracted = ReminderExtractor.extract(
            "IndiGo flight confirmed. Departure on 15 Jan 2026 at 23:45. PNR ABC123.",
            "AX-INDIGO-S", now
        )
        assertNotNull(extracted)
        assertEquals(23, field(extracted!!.dueDate, Calendar.HOUR_OF_DAY))
        assertEquals(45, field(extracted.dueDate, Calendar.MINUTE))
        assertEquals(15, field(extracted.dueDate, Calendar.DAY_OF_MONTH))
    }

    @Test
    fun yearLessDateInDecemberRollsToNextJanuary() {
        val now = millis(2026, Calendar.DECEMBER, 28)
        val extracted = ReminderExtractor.extract(
            "Your electricity bill of Rs 900 is due on 05 Jan. Pay by the due date.",
            "VM-WBSEDC-S", now
        )
        assertNotNull(extracted)
        assertEquals(2027, field(extracted!!.dueDate, Calendar.YEAR))
        assertEquals(Calendar.JANUARY, field(extracted.dueDate, Calendar.MONTH))
        assertEquals(5, field(extracted.dueDate, Calendar.DAY_OF_MONTH))
    }

    @Test
    fun dayClampUsesTargetMonthNotCurrentMonth() {
        // Seen in February (28 days): "31 Mar" must stay 31 Mar, not clamp to 28.
        val now = millis(2026, Calendar.FEBRUARY, 10)
        val extracted = ReminderExtractor.extract(
            "IRCTC train confirmed. Journey on 31 Mar 2026, coach S4, seat 42.",
            "VM-IRCTC-S", now
        )
        assertNotNull(extracted)
        assertEquals(31, field(extracted!!.dueDate, Calendar.DAY_OF_MONTH))
        assertEquals(Calendar.MARCH, field(extracted.dueDate, Calendar.MONTH))
    }

    @Test
    fun relativeDepartureInTwoDaysWithAmTime() {
        val now = millis(2026, Calendar.JANUARY, 10, 9)
        val extracted = ReminderExtractor.extract(
            "IndiGo Flight 6E-214 confirmed. PNR: K7X9PQ. Departure in 2 days at 07:40 AM from Terminal 2.",
            "AX-INDIGO-S", now
        )
        assertNotNull(extracted)
        assertEquals(12, field(extracted!!.dueDate, Calendar.DAY_OF_MONTH))
        assertEquals(7, field(extracted.dueDate, Calendar.HOUR_OF_DAY))
        assertEquals(40, field(extracted.dueDate, Calendar.MINUTE))
    }

    @Test
    fun unrelatedMessageProducesNoReminder() {
        val now = millis(2026, Calendar.JANUARY, 10)
        assertNull(ReminderExtractor.extract("Hey, are we still meeting for coffee tomorrow?", "+9198", now))
        assertTrue(true)
    }
}
