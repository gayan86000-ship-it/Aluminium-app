package com.example

import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderNotificationIdentityTest {
    @Test
    fun distinctReminderIdsHaveDistinctPendingIntentDataEvenWhenLongHashesCollide() {
        val firstId = 1L
        val secondId = 4_294_967_296L

        assertEquals(firstId.hashCode(), secondId.hashCode())
        assertNotEquals(
            reminderPendingIntentData(firstId),
            reminderPendingIntentData(secondId)
        )
        assertNotEquals(
            reminderNotificationId(firstId),
            reminderNotificationId(secondId)
        )
    }

    @Test
    fun reminderPendingIntentDataIsStableForCancellation() {
        val reminderId = 987_654_321L

        assertEquals(
            reminderPendingIntentData(reminderId),
            reminderPendingIntentData(reminderId)
        )
    }
}
