package com.moalmaz.almazcalc

import com.moalmaz.almazcalc.data.EngineErrorText
import org.junit.Assert.assertEquals
import org.junit.Test

class EngineErrorTextTest {

    @Test
    fun testEnglishMessagesAreNotChanged() {
        assertEquals("Syntax Error", EngineErrorText.localize("Syntax Error", arabic = false))
    }

    @Test
    fun testKnownMessageIsTranslatedToArabic() {
        assertEquals("خطأ في الصياغة", EngineErrorText.localize("Syntax Error", arabic = true))
    }

    @Test
    fun testUnknownMessageIsShownUnchanged() {
        assertEquals("Brand new error", EngineErrorText.localize("Brand new error", arabic = true))
    }

    @Test
    fun testDynamicUnknownNameIsTranslated() {
        assertEquals("غير معروف: foo", EngineErrorText.localize("Unknown: foo", arabic = true))
    }

    @Test
    fun testEmptyMessageStaysEmpty() {
        assertEquals("", EngineErrorText.localize("", arabic = true))
    }
}
