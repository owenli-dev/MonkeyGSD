package com.team11.monkeygsd

import com.team11.monkeygsd.data.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Implementer's unit tests for issue #18 (FR8/FR9). */
class TaskDayFiltersTest {
    private val zone = ZoneId.of("America/Toronto")
    private val today = LocalDate.of(2026, 11, 12)

    private fun task(id: Int, due: Long, finished: Boolean = false) = Task(
        id = id, description = "Task $id", category = "School",
        startDate = 0L, dueDate = due, isFinished = finished
    )

    private fun midnight(day: LocalDate, zone: ZoneId = this.zone) =
        day.atStartOfDay(zone).toInstant().toEpochMilli()

    private fun filtered(
        tasks: List<Task>, todaySelected: Boolean = true, tomorrowSelected: Boolean = false,
        day: LocalDate = today, zone: ZoneId = this.zone
    ) = filterTasksByDay(tasks, todaySelected, tomorrowSelected, day, zone)

    @Test fun noFiltersIncludesFinishedAndOtherDates() {
        val tasks = listOf(task(1, 0L, true), task(2, midnight(today.plusDays(3))))
        assertEquals(tasks, filtered(tasks, false, false))
    }

    @Test fun allFilterCombinationsHandleEmptyInput() {
        for (a in listOf(false, true)) for (b in listOf(false, true)) {
            assertTrue(filtered(emptyList(), a, b).isEmpty())
        }
    }

    @Test fun todayIncludesMidnightAndLastMillisecondOnly() {
        val start = midnight(today)
        val end = midnight(today.plusDays(1))
        val tasks = listOf(task(1, start - 1), task(2, start), task(3, end - 1), task(4, end))
        assertEquals(listOf(2, 3), filtered(tasks).map { it.id })
    }

    @Test fun tomorrowIncludesMidnightAndLastMillisecondOnly() {
        val start = midnight(today.plusDays(1))
        val end = midnight(today.plusDays(2))
        val tasks = listOf(task(1, start - 1), task(2, start), task(3, end - 1), task(4, end))
        assertEquals(listOf(2, 3), filtered(tasks, false, true).map { it.id })
    }

    @Test fun completedTasksAreExcludedFromEitherDayAndTheirUnion() {
        val tasks = listOf(task(1, midnight(today), true),
            task(2, midnight(today.plusDays(1)), true))
        assertTrue(filtered(tasks).isEmpty())
        assertTrue(filtered(tasks, false, true).isEmpty())
        assertTrue(filtered(tasks, true, true).isEmpty())
    }

    @Test fun bothFiltersFormAUnionWithoutDuplicates() {
        val tasks = listOf(task(1, midnight(today.minusDays(1))), task(2, midnight(today)),
            task(3, midnight(today.plusDays(1))), task(4, midnight(today.plusDays(2))))
        assertEquals(listOf(2, 3), filtered(tasks, true, true).map { it.id })
    }

    @Test fun filteringPreservesOrderAndDoesNotMutateInput() {
        val tasks = mutableListOf(task(3, midnight(today)), task(1, midnight(today)),
            task(2, midnight(today.plusDays(1))))
        val before = tasks.toList()
        assertEquals(listOf(3, 1), filtered(tasks).map { it.id })
        assertEquals(before, tasks)
    }

    @Test fun dueDateIsInterpretedInTheDeviceZoneNotUtc() {
        val due = Instant.parse("2026-11-13T02:00:00Z").toEpochMilli()
        assertEquals(1, filtered(listOf(task(1, due))).size)
        assertTrue(filtered(listOf(task(1, due)), zone = ZoneId.of("UTC")).isEmpty())
    }

    @Test fun timezoneChangesMoveTasksBetweenDayViews() {
        val tasks = listOf(task(1, Instant.parse("2026-11-13T02:00:00Z").toEpochMilli()))
        assertTrue(filtered(tasks, false, true).isEmpty())
        assertEquals(tasks, filtered(tasks, false, true, zone = ZoneId.of("UTC")))
    }

    @Test fun tomorrowCrossesTheYearBoundary() {
        val day = LocalDate.of(2026, 12, 31)
        val tasks = listOf(task(1, midnight(LocalDate.of(2027, 1, 1))))
        assertEquals(tasks, filtered(tasks, false, true, day))
    }

    @Test fun tomorrowIncludesLeapDay() {
        val day = LocalDate.of(2028, 2, 28)
        val tasks = listOf(task(1, midnight(LocalDate.of(2028, 2, 29))))
        assertEquals(tasks, filtered(tasks, false, true, day))
    }

    @Test fun springForwardCalendarDayHas23Hours() {
        assertDstDay(LocalDate.of(2026, 3, 8), 23)
    }

    @Test fun fallBackCalendarDayHas25Hours() {
        assertDstDay(LocalDate.of(2026, 11, 1), 25)
    }

    private fun assertDstDay(day: LocalDate, hours: Int) {
        val start = midnight(day)
        val end = midnight(day.plusDays(1))
        assertEquals(hours * 60 * 60 * 1000L, end - start)
        val tasks = listOf(task(1, start - 1), task(2, start), task(3, end - 1), task(4, end))
        assertEquals(listOf(2, 3), filtered(tasks, day = day).map { it.id })
        assertEquals(listOf(2, 3), filtered(tasks, false, true, day.minusDays(1)).map { it.id })
    }

    @Test fun updatingTheCalendarDayReevaluatesSelectedFilters() {
        val tasks = listOf(task(1, midnight(today)), task(2, midnight(today.plusDays(1))))
        assertEquals(listOf(1), filtered(tasks).map { it.id })
        assertEquals(listOf(2), filtered(tasks, day = today.plusDays(1)).map { it.id })
    }

    @Test fun finishingOrReschedulingTasksUpdatesTheirMembership() {
        val original = task(1, midnight(today))
        assertEquals(listOf(original), filtered(listOf(original)))
        assertTrue(filtered(listOf(original.copy(isFinished = true))).isEmpty())
        assertTrue(filtered(listOf(original.copy(dueDate = midnight(today.plusDays(1))))).isEmpty())
    }

    @Test fun dueDateDeterminesTheDayRegardlessOfStartDate() {
        val dueToday = task(1, midnight(today)).copy(startDate = midnight(today.minusDays(3)))
        val startsToday = task(2, midnight(today.plusDays(2))).copy(startDate = midnight(today))
        assertEquals(listOf(dueToday), filtered(listOf(dueToday, startsToday)))
    }

    @Test fun duplicateDescriptionsRemainSeparateTasks() {
        val first = task(1, midnight(today)).copy(description = "Assignment")
        val second = task(2, midnight(today.plusDays(1))).copy(description = "Assignment")
        val completed = task(3, midnight(today), true).copy(description = "Assignment")
        assertEquals(listOf(first, second), filtered(listOf(first, second, completed), true, true))
    }

    @Test fun bothOccurrencesOfTheRepeatedFallBackHourBelongToTheSameDay() {
        val day = LocalDate.of(2026, 11, 1)
        val first = task(1, Instant.parse("2026-11-01T05:30:00Z").toEpochMilli())
        val second = task(2, Instant.parse("2026-11-01T06:30:00Z").toEpochMilli())
        assertEquals(listOf(first, second), filtered(listOf(first, second), day = day))
    }
}
