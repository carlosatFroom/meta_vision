package com.metavision.glassreader

import org.junit.Assert.assertEquals
import org.junit.Test

class ContactResolverTest {

    private val contacts = mapOf("+15551234567" to "Mom")
    private val fakeLookup: (String) -> String? = { contacts[it] }

    @Test
    fun knownNumber_returnsContactName() {
        assertEquals("Mom", ContactResolver.resolve("+15551234567", fakeLookup))
    }

    @Test
    fun unknownNumber_fallsBackToPhoneNumber() {
        assertEquals("+15559999999", ContactResolver.resolve("+15559999999", fakeLookup))
    }

    @Test
    fun blankName_fallsBackToPhoneNumber() {
        assertEquals("+15551234567", ContactResolver.resolve("+15551234567") { "  " })
    }

    @Test
    fun noContactsPermission_fallsBackToPhoneNumber() {
        val result = ContactResolver.resolve("+15551234567") { throw SecurityException("no permission") }
        assertEquals("+15551234567", result)
    }

    @Test
    fun senderAlreadyAName_skipsLookup() {
        val result = ContactResolver.resolve("Alice") { error("lookup should not be called") }
        assertEquals("Alice", result)
    }
}
