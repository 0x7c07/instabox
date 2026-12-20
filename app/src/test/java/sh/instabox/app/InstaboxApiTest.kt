package sh.instabox.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import sh.instabox.app.data.InstaboxApi
import sh.instabox.app.data.isRetryableHttpStatus

class InstaboxApiTest {
    @Test
    fun `rejects non https base urls`() {
        assertThrows(IllegalArgumentException::class.java) {
            InstaboxApi(baseUrl = "http://api.instabox.sh")
        }
    }

    @Test
    fun `accepts https base urls`() {
        InstaboxApi(baseUrl = "https://api.instabox.sh")
    }

    @Test
    fun `classifies retryable http statuses`() {
        listOf(408, 425, 429, 500, 502, 503, 504).forEach { status ->
            assertTrue("expected $status to be retryable", isRetryableHttpStatus(status))
        }
        listOf(400, 401, 403, 404, 422).forEach { status ->
            assertFalse("expected $status not to be retryable", isRetryableHttpStatus(status))
        }
    }
}
