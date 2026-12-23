package com.mehmetbozkurt.clink.update

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ForcedUpdateTest {
    @Test
    fun onlyAnOlderVersionMustUpdate() {
        assertFalse(mustUpdate(6, null))
        assertFalse(mustUpdate(6, 0))
        assertFalse(mustUpdate(6, 6))
        assertFalse(mustUpdate(7, 6))
        assertTrue(mustUpdate(6, 7))
    }
}
