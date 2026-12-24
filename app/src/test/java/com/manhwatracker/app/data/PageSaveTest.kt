package com.manhwatracker.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PageSaveTest {
    @Test fun extensions() {
        assertEquals("png", PageSave.extFor("image/png"))
        assertEquals("webp", PageSave.extFor("IMAGE/WEBP"))
        assertEquals("jpg", PageSave.extFor("image/jpeg"))
        assertEquals("jpg", PageSave.extFor(null))
    }
    @Test fun mimes() {
        assertEquals("image/png", PageSave.mimeFor("image/png"))
        assertEquals("image/jpeg", PageSave.mimeFor("text/html"))
        assertEquals("image/jpeg", PageSave.mimeFor(null))
    }
    @Test fun fileNameIsSafe() {
        assertEquals("Solo Leveling - Capitulo 3 - p07.jpg", PageSave.fileName("Solo Leveling", "Capitulo 3", 7, "jpg"))
        assertEquals("A B - C D - p12.png", PageSave.fileName("A/B:", "C*D?", 12, "png"))
        assertEquals("Lectoon - p01.jpg", PageSave.fileName("", " ", 1, "jpg"))
    }
}
