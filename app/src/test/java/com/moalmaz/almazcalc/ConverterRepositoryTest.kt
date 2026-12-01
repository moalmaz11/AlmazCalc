package com.moalmaz.almazcalc

import com.moalmaz.almazcalc.data.ConverterRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ConverterRepositoryTest {

    private fun unitOf(category: String, id: String) =
        ConverterRepository.categories.first { it.id == category }.units.first { it.id == id }

    @Test
    fun testCategoryAndConstantCountsMatchTheReadme() {
        assertEquals(12, ConverterRepository.categories.size)
        assertEquals(21, ConverterRepository.scientificConstants.size)
    }

    @Test
    fun testEveryCategoryHasUnitsWithUniqueIds() {
        for (category in ConverterRepository.categories) {
            assertTrue("${category.id} has no units", category.units.isNotEmpty())
            assertEquals(
                "${category.id} has duplicate unit ids",
                category.units.size,
                category.units.map { it.id }.toSet().size
            )
        }
    }

    @Test
    fun testEveryUnitRoundTripsThroughItsBaseUnit() {
        val samples = listOf(0.0, 1.0, 37.5, 1234.5)
        for (category in ConverterRepository.categories) {
            for (unit in category.units) {
                for (x in samples) {
                    val back = unit.fromBase(unit.toBase(x))
                    val allowed = 1e-9 * maxOf(1.0, abs(x))
                    assertTrue("${category.id}/${unit.id}: $x came back as $back", abs(back - x) <= allowed)
                }
            }
        }
    }

    @Test
    fun testKnownLengthConversions() {
        assertEquals(1000.0, unitOf("length", "km").toBase(1.0), 1e-9)
        assertEquals(1.0, unitOf("length", "cm").toBase(100.0), 1e-12)
    }

    @Test
    fun testTemperatureConversions() {
        // 100 °C = 212 °F = 373.15 K
        assertEquals(212.0, unitOf("temp", "f").fromBase(100.0), 1e-9)
        assertEquals(373.15, unitOf("temp", "k").fromBase(100.0), 1e-9)
        assertEquals(100.0, unitOf("temp", "f").toBase(212.0), 1e-9)
    }

    @Test
    fun testSpeedOfLightConstantIsExact() {
        val c = ConverterRepository.scientificConstants.first { it.symbol == "c" }
        assertEquals(299792458.0, c.value, 0.0)
    }
}
