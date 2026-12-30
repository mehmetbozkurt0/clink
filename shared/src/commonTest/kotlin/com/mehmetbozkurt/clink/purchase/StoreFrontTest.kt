package com.mehmetbozkurt.clink.purchase

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StoreFrontTest {
    // Set by hand in Firestore; Android builds already on phones read this name.
    @Test
    fun eachStoreHasItsOwnMinimum() {
        assertEquals("minVersionCode", StoreFront.GOOGLE_PLAY.minVersionField)
        assertEquals("minIosBuild", StoreFront.APP_STORE.minVersionField)
    }

    @Test
    fun subscriptionsAreManagedInTheirOwnStore() {
        assertTrue(StoreFront.GOOGLE_PLAY.subscriptionsUrl.startsWith("https://play.google.com/"))
        assertTrue(StoreFront.APP_STORE.subscriptionsUrl.startsWith("https://apps.apple.com/"))
    }
}
