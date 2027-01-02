package com.manhwatracker.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ClozeTest {
    @Test fun findsTheWordInAnExample() {
        val c = Cloze.build("sword", "He drew his sword and charged.")!!
        assertEquals("He drew his ", c.before)
        assertEquals(" and charged.", c.after)
        assertEquals("sword", c.answer)
        assertEquals("He drew his _____ and charged.", c.prompt)
        assertEquals("He drew his sword and charged.", c.full)
    }

    @Test fun ignoresCaseAndKeepsTheFormInTheSentence() {
        val c = Cloze.build("run", "They were Running through the forest.")!!
        assertEquals("Running", c.answer)
        assertEquals("They were _____ through the forest.", c.prompt)
    }

    @Test fun doesNotMatchInsideOtherWords() {
        assertNull(Cloze.build("art", "The party started late tonight."))
        assertNull(Cloze.build("cat", "A catalog of every possible thing."))
    }

    @Test fun usesTheFirstLineThatContainsIt() {
        val c = Cloze.build("storm", "Nothing here at all, sorry.\nA storm is coming to the village.")!!
        assertEquals("A _____ is coming to the village.", c.prompt)
    }

    @Test fun phrasesNeedTheExactPhrase() {
        assertNotNull(Cloze.build("let it go", "You have to let it go someday."))
        assertNull(Cloze.build("let it go", "Let them go, please, right now."))
    }

    @Test fun noExampleOrTooShortMeansNoCard() {
        assertNull(Cloze.build("sword", null))
        assertNull(Cloze.build("sword", "  "))
        assertNull(Cloze.build("a", "A very long sentence with a in it."))
        assertNull(Cloze.build("sword", "sword"))
    }

    @Test fun acceptsTheBaseWordOrTheSentenceForm() {
        val c = Cloze.build("run", "They were running through the forest.")!!
        assertEquals(Typing.Result.EXACT, Cloze.accepts("running", c, "run"))
        assertEquals(Typing.Result.EXACT, Cloze.accepts("run", c, "run"))
        assertEquals(Typing.Result.WRONG, Cloze.accepts("walk", c, "run"))
    }

    @Test fun eligibleUsesTheWordFields() {
        assertEquals(true, Cloze.eligible(Word(text = "sword", example = "He drew his sword and charged.")))
        assertEquals(false, Cloze.eligible(Word(text = "sword")))
    }
}
