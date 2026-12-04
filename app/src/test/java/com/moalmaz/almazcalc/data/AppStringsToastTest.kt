package com.moalmaz.almazcalc.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStringsToastTest {

    private val en = stringsFor(AppLanguage.ENGLISH)
    private val ar = stringsFor(AppLanguage.ARABIC)

    @Test
    fun englishToastsMatchOriginalText() {
        assertEquals("Nothing to store", en.nothingToStore)
        assertEquals("Nothing to store in M", en.nothingToStoreInM)
        assertEquals("All variables cleared", en.allVariablesCleared)
        assertEquals("Stored in X & Y", en.storedInXY)
        assertEquals("Exact fraction not available", en.exactFractionUnavailable)
        assertEquals("FACT requires integer ≥ 2", en.factRequiresInteger)
    }

    @Test
    fun arabicToastsAreFilledAndDiffer() {
        val pairs = listOf(
            en.stoHint to ar.stoHint,
            en.rclHint to ar.rclHint,
            en.nothingToStore to ar.nothingToStore,
            en.nothingToStoreInM to ar.nothingToStoreInM,
            en.allVariablesCleared to ar.allVariablesCleared,
            en.storedInXY to ar.storedInXY,
            en.exactFractionUnavailable to ar.exactFractionUnavailable,
            en.factRequiresInteger to ar.factRequiresInteger
        )
        pairs.forEach { (english, arabic) ->
            assertTrue(arabic.isNotBlank())
            assertNotEquals(english, arabic)
        }
    }
}
