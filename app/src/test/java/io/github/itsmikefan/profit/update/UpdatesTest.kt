package io.github.itsmikefan.profit.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdatesTest {
    @Test
    fun versionCodeIsLastNumberOfTag() {
        assertEquals(12, Updates.versionCodeFromTag("v0.1.12"))
        assertEquals(7, Updates.versionCodeFromTag("v1.0.7"))
    }

    @Test
    fun unexpectedTagsAreIgnored() {
        assertNull(Updates.versionCodeFromTag("latest"))
        assertNull(Updates.versionCodeFromTag("v0.1.12-beta"))
    }
}
