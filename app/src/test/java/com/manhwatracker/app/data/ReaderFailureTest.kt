package com.manhwatracker.app.data

import java.net.ConnectException
import java.net.UnknownHostException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderFailureTest {
    @Test fun unknownHostIsOffline() {
        assertTrue(ReaderFailure.offline(UnknownHostException("Unable to resolve host \"inmanga.com\"")))
    }

    @Test fun wrappedCauseIsDetected() {
        assertTrue(ReaderFailure.offline(RuntimeException("Refresh Chapter List", ConnectException("x"))))
    }

    @Test fun cronetMessageIsOffline() {
        assertTrue(ReaderFailure.offline(Exception("Exception in CronetUrlRequest: net::ERR_INTERNET_DISCONNECTED")))
    }

    @Test fun otherErrorsAreNot() {
        assertFalse(ReaderFailure.offline(IllegalStateException("Refresh Chapter List")))
        assertFalse(ReaderFailure.offline(RuntimeException("HTTP error 403")))
    }
}
