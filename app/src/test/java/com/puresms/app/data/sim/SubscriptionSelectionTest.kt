package com.puresms.app.data.sim

import org.junit.Assert.assertEquals
import org.junit.Test

class SubscriptionSelectionTest {
    private val sim1 = SimSubscription(1, 0, "Personal", "Carrier A")
    private val sim2 = SimSubscription(2, 1, "Work", "Carrier B")

    @Test
    fun savedConversationChoiceTakesPriorityWhenStillAvailable() {
        assertEquals(2, resolveSubscriptionSelection(listOf(sim1, sim2), 1, 2))
    }

    @Test
    fun conversationSubscriptionIsReusedWhenSavedChoiceWasRemoved() {
        assertEquals(1, resolveSubscriptionSelection(listOf(sim1, sim2), 1, 8))
    }

    @Test
    fun aSingleActiveSimIsSelectedAndRemovedChoicesAreNotReturned() {
        assertEquals(1, resolveSubscriptionSelection(listOf(sim1), 8, 2))
    }

    @Test
    fun multipleSubscriptionsWithoutAChoiceUseAndroidDefault() {
        assertEquals(null, resolveSubscriptionSelection(listOf(sim1, sim2), null, null))
    }
}
