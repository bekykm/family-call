package com.familycall.launcher

import com.familycall.launcher.domain.GridRules
import com.familycall.launcher.domain.PhoneNumbers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RulesTest {
    @Test fun cleansPhoneNumbers() {
        assertEquals("+353871234567", PhoneNumbers.clean("+353 (87) 123-4567"))
        assertEquals("0871234567", PhoneNumbers.clean("087 123 4567"))
        assertEquals("112", PhoneNumbers.clean(" 112 "))
        assertEquals("123", PhoneNumbers.clean("12+3"))
        assertNull(PhoneNumbers.clean(""))
        assertNull(PhoneNumbers.clean("abc + "))
    }

    @Test fun gridWorksForAnyNumberOfChildren() {
        assertEquals(1, GridRules.columns(0, 400))
        assertEquals(1, GridRules.columns(1, 400))
        assertEquals(2, GridRules.columns(2, 800))
        assertEquals(3, GridRules.columns(7, 800))
        listOf(2, 6, 7, 50, 500).forEach { assertEquals(2, GridRules.columns(it, 400)) }
    }
}
