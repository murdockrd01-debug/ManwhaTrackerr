package com.manhwatracker.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateStateTest {
    @Test fun labelShowsPercent() {
        assertEquals("Descargando… 0%", UpdateState.label(0f))
        assertEquals("Descargando… 37%", UpdateState.label(0.375f))
        assertEquals("Descargando… 100%", UpdateState.label(1f))
    }

    @Test fun labelWithoutSizeHasNoPercent() {
        assertEquals("Descargando…", UpdateState.label(-1f))
    }

    @Test fun percentIsClamped() {
        assertEquals(100, UpdateState.percent(1.7f))
        assertEquals(0, UpdateState.percent(-0.2f))
    }

    @Test fun stateStartsIdleAndCanChange() {
        UpdateState.status.value = UpdateStatus.Idle
        UpdateState.status.value = UpdateStatus.Downloading(0.5f)
        assertEquals(0.5f, (UpdateState.status.value as UpdateStatus.Downloading).progress, 0f)
        UpdateState.status.value = UpdateStatus.Idle
    }
}
