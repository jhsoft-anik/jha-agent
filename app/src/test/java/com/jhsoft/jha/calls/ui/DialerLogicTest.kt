package com.jhsoft.jha.calls.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class DialerLogicTest {

    @Test fun dialUriStripsSpacesAndEncodesHash() {
        assertEquals("tel:01712345678", dialUri("01712 345 678").toString())
        assertEquals("tel:%2300", dialUri("#00").toString())
        assertEquals("tel:+8801712", dialUri(" +8801712 ").toString())
    }

    @Test fun zeroLongPressInsertsPlus() {
        assertEquals("+", dialKeyValue("0", longPress = true))
        assertEquals("0", dialKeyValue("0", longPress = false))
        assertEquals("5", dialKeyValue("5", longPress = true))
        assertEquals("#", dialKeyValue("#", longPress = true))
    }
}
