package com.metavision.glassreader

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationSourceStoreTest {

    @Test
    fun enabledSource_isForwarded() {
        val enabled = setOf("com.whatsapp", "com.android.mms")
        assertTrue(NotificationSourceFilter.shouldForward(enabled, "com.whatsapp"))
    }

    @Test
    fun disabledSource_isFilteredOut() {
        val enabled = setOf("com.android.mms")
        assertFalse(NotificationSourceFilter.shouldForward(enabled, "com.whatsapp"))
    }

    @Test
    fun freshInstallDefaults_allowSystemSmsApp() {
        val enabled = NotificationSourceFilter.withDefaults(null)
        assertTrue(NotificationSourceFilter.shouldForward(enabled, "com.android.mms"))
        assertTrue(NotificationSourceFilter.shouldForward(enabled, "com.google.android.apps.messaging"))
        assertFalse(NotificationSourceFilter.shouldForward(enabled, "com.whatsapp"))
    }

    @Test
    fun defaultsAreKept_evenIfStoredSetOmitsThem() {
        val enabled = NotificationSourceFilter.withDefaults(setOf("com.whatsapp"))
        assertTrue(NotificationSourceFilter.shouldForward(enabled, "com.whatsapp"))
        assertTrue(NotificationSourceFilter.shouldForward(enabled, "com.android.mms"))
    }
}
