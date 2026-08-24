package com.shiftinview.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShiftInViewMentionTextPolicyTest {
    @Test fun mention_token_works_after_punctuation_but_not_inside_email() {
        assertEquals("alice", ShiftInViewMentionTextPolicy.tokenAtCursor("(@alice", 7)?.query)
        assertNull(ShiftInViewMentionTextPolicy.tokenAtCursor("email a@b.com", 13))
    }

    @Test fun mention_replacement_normalizes_handle_and_moves_cursor() {
        val result = ShiftInViewMentionTextPolicy.replaceCurrentToken("Hello @ali", 10, "@Alice")
        assertEquals("Hello @alice ", result?.text)
        assertEquals(13, result?.cursor)
    }

    @Test fun invalid_short_handle_is_not_inserted() {
        assertNull(ShiftInViewMentionTextPolicy.replaceCurrentToken("Hi @ab", 6, "ab"))
    }
}
