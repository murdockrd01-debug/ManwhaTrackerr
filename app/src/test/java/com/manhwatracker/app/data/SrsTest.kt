package com.manhwatracker.app.data
import org.junit.Assert.*
import org.junit.Test

class SrsTest {
    private val now = 1_000_000_000L
    private val d = 24 * 60 * 60_000L
    @Test fun knownGoesUp() { val w = Srs.next(Word(text = "a", box = 0), true, now); assertEquals(1, w.box); assertEquals(now + d, w.dueAt) }
    @Test fun failResets() { val w = Srs.next(Word(text = "a", box = 4), false, now); assertEquals(0, w.box); assertEquals(now + 600_000, w.dueAt) }
    @Test fun learnedAtTop() { val w = Srs.next(Word(text = "a", box = 5), true, now); assertTrue(w.learned); assertEquals(now, w.learnedAt) }
    @Test fun setLearnedKeepsDate() {
        assertEquals(5L, Srs.setLearned(Word(text = "a", learned = true, learnedAt = 5), true, now).learnedAt)
        assertEquals(0L, Srs.setLearned(Word(text = "a", learned = true, learnedAt = 5), false, now).learnedAt)
    }
    @Test fun queueFilters() {
        val ws = listOf(
            Word(id = 1, text = "due", dueAt = 0, translation = "x", manhwaTitle = "The Boxer"),
            Word(id = 2, text = "later", dueAt = now + 1, translation = "x"),
            Word(id = 3, text = "done", learned = true),
            Word(id = 4, text = "notr", dueAt = 0)
        )
        assertEquals(listOf(1L, 4L), Srs.queue(ws, now, false, null, false).map { it.id })
        assertEquals(listOf(1L), Srs.queue(ws, now, false, null, true).map { it.id })
        assertEquals(listOf(1L), Srs.queue(ws, now, true, titleKeyOf("the boxer"), false).map { it.id })
        assertEquals(3, Srs.queue(ws, now, true, null, false).size)
    }
    @Test fun queueMax() { assertEquals(Srs.SESSION_MAX, Srs.queue(List(50) { Word(id = it.toLong(), text = "w$it") }, now, true, null, false).size) }
    @Test fun usefulFirst() {
        val ws = listOf(
            Word(id = 1, text = "rare", freq = 0.01, dueAt = 0),
            Word(id = 2, text = "good", freq = 50.0, dueAt = 5),
            Word(id = 3, text = "mid", freq = 2.0, dueAt = 0)
        )
        assertEquals(listOf(2L, 3L, 1L), Srs.queue(ws, now, false, null, false, true).map { it.id })
        assertEquals(listOf(1L, 3L, 2L), Srs.queue(ws, now, false, null, false, false).map { it.id })
    }

    private val H = 3_600_000L
    @Test fun hardStaysInBoxAndReturnsSooner() {
        val a = Srs.grade(Word(text = "a", box = 0), Srs.Grade.HARD, now)
        assertEquals(0, a.box); assertEquals(now + 12 * H, a.dueAt)
        val b = Srs.grade(Word(text = "a", box = 4), Srs.Grade.HARD, now)
        assertEquals(4, b.box); assertEquals(now + 7 * d, b.dueAt)
        val c = Srs.grade(Word(text = "a", box = 5), Srs.Grade.HARD, now)
        assertTrue(!c.learned); assertEquals(5, c.box); assertEquals(now + 15 * d, c.dueAt)
    }
    @Test fun easySkipsTwoBoxes() {
        val a = Srs.grade(Word(text = "a", box = 0), Srs.Grade.EASY, now)
        assertEquals(2, a.box); assertEquals(now + 3 * d, a.dueAt)
        val b = Srs.grade(Word(text = "a", box = 4), Srs.Grade.EASY, now)
        assertEquals(5, b.box); assertTrue(!b.learned)
        assertTrue(Srs.grade(Word(text = "a", box = 5), Srs.Grade.EASY, now).learned)
    }
    @Test fun againAndGoodMatchTheOldBehaviour() {
        assertEquals(Srs.next(Word(text = "a", box = 2), true, now), Srs.grade(Word(text = "a", box = 2), Srs.Grade.GOOD, now))
        assertEquals(Srs.next(Word(text = "a", box = 2), false, now), Srs.grade(Word(text = "a", box = 2), Srs.Grade.AGAIN, now))
    }
    @Test fun labels() {
        assertEquals("10 min", Srs.waitLabel(10 * 60_000L))
        assertEquals("1 min", Srs.waitLabel(1_000L))
        assertEquals("12 h", Srs.waitLabel(12 * H))
        assertEquals("3 d", Srs.waitLabel(3 * d))
        assertEquals("Aprendida", Srs.previewLabel(Word(text = "a", box = 5), Srs.Grade.GOOD))
        assertEquals("1 d", Srs.previewLabel(Word(text = "a", box = 0), Srs.Grade.GOOD))
        assertEquals("30 d", Srs.previewLabel(Word(text = "a", box = 4), Srs.Grade.EASY))
    }
}
