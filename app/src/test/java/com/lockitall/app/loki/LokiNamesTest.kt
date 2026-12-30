package com.lockitall.app.loki

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LokiNamesTest {
    @Test
    fun namePoolIsNotEmptyAndHasNoDuplicates() {
        assertTrue(LokiNames.all.isNotEmpty())
        assertEquals(LokiNames.all.size, LokiNames.all.toSet().size)
        assertTrue(LokiNames.specials.all { it in LokiNames.all })
        assertTrue(LokiNames.all.all { it.isNotBlank() })
    }

    @Test
    fun pickReturnsANewNameFromThePool() {
        val (name, used) = LokiNames.pick(emptySet(), null, Random(1))
        assertTrue(name in LokiNames.all)
        assertTrue(name in used)
    }

    @Test
    fun pickAvoidsCurrentNameAndReusesAfterExhaustion() {
        val used = LokiNames.all.toSet()
        val (name, _) = LokiNames.pick(used, LokiNames.all.first(), Random(1))
        assertTrue(name in LokiNames.all)
        assertFalse(name == LokiNames.all.first())
    }
}
