package com.lockitall.app.loki

import org.junit.Assert.assertTrue
import org.junit.Test

class LokiCatalogTest {
    @Test
    fun hasMoreThanOneHundredExpressions() {
        assertTrue(LokiCatalog.COUNT >= 100)
        assertTrue(LokiCatalog.all.size >= 100)
    }

    @Test
    fun getFallsBackForUnknown() {
        val expr = LokiCatalog.get("definitely-missing")
        assertTrue(expr.id.isNotBlank())
    }
}
