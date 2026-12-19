package com.happypuppy.rootbeerrush

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStoreLinksTest {
    @Test
    fun writeReviewUrlValidatesNumericAppleAppId() {
        assertFalse(AppStoreLinks.isValidAppId(""))
        assertFalse(AppStoreLinks.isValidAppId("abc123"))
        assertTrue(AppStoreLinks.isValidAppId("6441234567"))

        assertNull(AppStoreLinks.writeReviewUrl(""))
        assertNull(AppStoreLinks.writeReviewUrl("not-an-id"))
        assertEquals(
            "https://apps.apple.com/app/id6441234567?action=write-review",
            AppStoreLinks.writeReviewUrl(" 6441234567 "),
        )
    }
}
