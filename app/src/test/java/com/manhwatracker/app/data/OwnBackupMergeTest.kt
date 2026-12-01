package com.manhwatracker.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class OwnBackupMergeTest {
    @Test fun manualRestoreNewestWins() {
        assertEquals(5.0, OwnBackup.mergedChapter(10.0, 5.0, incomingNewer = true, sync = false), 0.0)
        assertEquals(10.0, OwnBackup.mergedChapter(10.0, 5.0, incomingNewer = false, sync = false), 0.0)
    }

    @Test fun syncNeverGoesBack() {
        assertEquals(10.0, OwnBackup.mergedChapter(10.0, 5.0, incomingNewer = true, sync = true), 0.0)
        assertEquals(12.0, OwnBackup.mergedChapter(10.0, 12.0, incomingNewer = false, sync = true), 0.0)
    }
}
