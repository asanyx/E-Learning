package com.example.elearning.notifications

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class MessagingTopicsTest {
    @Test fun updatesTopicOnLoginAccountChangeAndLogout() = runTest {
        val actions = mutableListOf<Boolean>()
        val fake = TopicSubscription { actions.add(it) }
        syncMaterialTopic(flowOf(null, "anna", "anna", "jan", null, null, "jan"), fake)
        assertEquals(listOf(true, true, false, true), actions)
    }
}
