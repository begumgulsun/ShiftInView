package com.shiftinview.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShiftInViewFollowingPolicyTest {
    @Test fun followed_topic_matches_before_ranking() {
        assertTrue(
            ShiftInViewFollowingPolicy.matches(
                topics = listOf("Robotics"),
                entities = emptyList(),
                sources = emptyList(),
                followedTopics = setOf("robotics"),
                followedEntities = emptySet(),
                followedSources = emptySet(),
            )
        )
    }

    @Test fun unrelated_cluster_does_not_enter_following() {
        assertFalse(
            ShiftInViewFollowingPolicy.matches(
                topics = listOf("Artificial Intelligence"),
                entities = listOf("OpenAI"),
                sources = listOf("OpenAI Blog"),
                followedTopics = setOf("robotics"),
                followedEntities = setOf("nvidia"),
                followedSources = emptySet(),
            )
        )
    }
    @Test fun followed_source_matches() {
        assertTrue(
            ShiftInViewFollowingPolicy.matches(
                topics = emptyList(),
                entities = emptyList(),
                sources = listOf("OpenAI Blog"),
                followedTopics = emptySet(),
                followedEntities = emptySet(),
                followedSources = setOf("openai blog"),
            )
        )
    }

}
