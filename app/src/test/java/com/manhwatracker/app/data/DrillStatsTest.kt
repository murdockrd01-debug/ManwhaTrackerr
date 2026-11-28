package com.manhwatracker.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DrillStatsTest {
    @Test fun recordAndRoundTrip() {
        var m: Map<String, DrillStats.Stat> = emptyMap()
        m = DrillStats.record(m, "passive", false, 100)
        m = DrillStats.record(m, "passive", true, 200)
        m = DrillStats.record(m, "wish", true, 300)
        assertEquals(1, m["passive"]!!.right); assertEquals(1, m["passive"]!!.wrong); assertEquals(200L, m["passive"]!!.last)
        val back = DrillStats.parse(DrillStats.encode(m))
        assertEquals(m.keys, back.keys)
        assertEquals(2, back["passive"]!!.total)
    }

    @Test fun parseIgnoresGarbage() {
        val m = DrillStats.parse("a:1:2:3;roto;b:x:1:1;:1:1:1;c:-1:0:0;d:2:0:9")
        assertEquals(setOf("a", "d"), m.keys)
        assertTrue(DrillStats.parse("").isEmpty())
    }

    @Test fun weightPrefersWeakAndOld() {
        val now = 100L * 86_400_000
        val weak = DrillStats.Stat(0, 4, now)
        val strong = DrillStats.Stat(4, 0, now)
        val strongOld = DrillStats.Stat(4, 0, 0)
        assertTrue(DrillStats.weight(weak, now) > DrillStats.weight(strong, now))
        assertTrue(DrillStats.weight(strongOld, now) > DrillStats.weight(strong, now))
        assertTrue(DrillStats.weight(null, now) > DrillStats.weight(strong, now))
        assertTrue(DrillStats.weight(strong, now) > 0)
    }

    @Test fun weakestListsOnlyFailedOnesWorstFirst() {
        val m = mapOf("a" to DrillStats.Stat(1, 3, 0), "b" to DrillStats.Stat(5, 0, 0), "c" to DrillStats.Stat(2, 2, 0))
        assertEquals(listOf("a", "c"), DrillStats.weakest(m, 5).map { it.first })
        assertEquals(1, DrillStats.weakest(m, 1).size)
    }

    @Test fun weightedBuildFavorsWeakStructure() {
        var hits = 0
        repeat(40) { seed ->
            val qs = GrammarDrill.build(5, GrammarDrill.Mode.FILL, Random(seed)) { if (it == "wish") 50.0 else 0.2 }
            if (qs.any { it.structureId == "wish" }) hits++
        }
        assertTrue("hits=$hits", hits >= 35)
    }
}
