package com.shiftinview.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShiftInViewSearchPolicyTest {
    @Test fun discovery_key_is_prefix_based() {
        assertEquals("p:nvid", ShiftInViewSearchPolicy.discoveryQueryKey("NVID"))
    }

    @Test fun search_is_diacritic_tolerant() {
        assertEquals("yapay zeka turkiye", ShiftInViewSearchPolicy.normalize("Yapay-Zekâ / TÜRKİYE"))
    }

    @Test fun global_match_checks_source_and_entity_metadata() {
        assertTrue(
            ShiftInViewSearchPolicy.matches(
                title = "New platform update",
                eventType = "Product Launch",
                topics = listOf("AI Infrastructure"),
                entities = listOf("NebulaCore"),
                sourceNames = listOf("Synthetic Research Desk"),
                normalizedQuery = ShiftInViewSearchPolicy.normalize("Nebula"),
            )
        )
    }

    @Test fun multi_field_query_requires_all_terms_across_metadata() {
        assertTrue(
            ShiftInViewSearchPolicy.matches(
                title = "Quarterly update",
                eventType = "Funding",
                topics = listOf("AI Infrastructure"),
                entities = listOf("NebulaCore"),
                sourceNames = listOf("Research Desk"),
                normalizedQuery = ShiftInViewSearchPolicy.normalize("NebulaCore funding"),
            )
        )
    }

    @Test fun discovery_key_prefers_more_selective_long_token() {
        assertEquals("p:infrastructure", ShiftInViewSearchPolicy.discoveryQueryKey("AI infrastructure"))
    }

    @Test fun blank_query_never_matches_everything() {
        assertFalse(
            ShiftInViewSearchPolicy.matches(
                title = "Anything",
                eventType = "Development",
                topics = emptyList(),
                entities = emptyList(),
                sourceNames = emptyList(),
                normalizedQuery = "",
            )
        )
    }
}

