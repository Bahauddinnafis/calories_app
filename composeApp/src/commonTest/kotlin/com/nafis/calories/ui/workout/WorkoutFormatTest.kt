package com.nafis.calories.ui.workout

import com.nafis.calories.domain.model.SpeedFormula
import com.nafis.calories.domain.model.WorkoutTracking
import com.nafis.calories.domain.model.WorkoutType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WorkoutFormatTest {

    @Test
    fun clockShowsHoursOnlyWhenNeeded() {
        assertEquals("00:00", WorkoutFormat.clock(0))
        assertEquals("05:07", WorkoutFormat.clock(307))
        assertEquals("1:02:03", WorkoutFormat.clock(3723))
    }

    @Test
    fun durationIsShortAndReadable() {
        assertEquals("0 mnt", WorkoutFormat.duration(59))
        assertEquals("45 mnt", WorkoutFormat.duration(2730))
        assertEquals("1 j", WorkoutFormat.duration(3600))
        assertEquals("1 j 5 mnt", WorkoutFormat.duration(3900))
    }

    @Test
    fun distanceSwitchesToKilometersWithIndonesianDecimal() {
        assertEquals("820 m", WorkoutFormat.distance(820.4))
        assertEquals("2,45 km", WorkoutFormat.distance(2449.6))
    }

    @Test
    fun paceIsMinutesPerKilometer() {
        assertEquals("6:00 /km", WorkoutFormat.pace(10.0))
        assertEquals("7:30 /km", WorkoutFormat.pace(8.0))
        assertEquals("–", WorkoutFormat.pace(0.5))
    }

    @Test
    fun runningShowsPaceOtherActivitiesShowSpeed() {
        val running = WorkoutType("running", "Lari", WorkoutTracking.STEPS_GPS, 9.3, speedFormula = SpeedFormula.RUNNING)
        val cycling = WorkoutType("cycling", "Bersepeda", WorkoutTracking.GPS, 7.0)

        assertEquals("6:00 /km", WorkoutFormat.movement(running, 10.0))
        assertEquals("18,5 km/jam", WorkoutFormat.movement(cycling, 18.46))
    }

    @Test
    fun treadmillDistanceAcceptsCommaOrDot() {
        assertEquals(2700.0, WorkoutFormat.parseKmToMeters("2,7")!!, 0.0001)
        assertEquals(4350.0, WorkoutFormat.parseKmToMeters(" 4.35 ")!!, 0.0001)
        assertNull(WorkoutFormat.parseKmToMeters(""))
        assertNull(WorkoutFormat.parseKmToMeters("0"))
        assertNull(WorkoutFormat.parseKmToMeters("abc"))
    }

    @Test
    fun averageSpeedUsesActiveTime() {
        assertEquals(8.0, WorkoutFormat.averageSpeedKmh(4000.0, 1800), 0.0001)
        assertEquals(0.0, WorkoutFormat.averageSpeedKmh(4000.0, 0))
    }
}
