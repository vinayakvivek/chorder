package com.vinayak.chorder

import com.vinayak.chorder.data.Release
import com.vinayak.chorder.data.isNewer
import com.vinayak.chorder.data.releaseFrom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {
    /** The parts of GitHub's answer to /releases/latest that matter, as it sends them. */
    private val latest = """
        {"url":"https://api.github.com/repos/o/chorder/releases/1","tag_name":"android-v1.3","name":"Chorder for Android 1.3",
         "assets":[{"name":"notes.txt","browser_download_url":"https://github.com/o/chorder/releases/download/android-v1.3/notes.txt"},
                   {"name":"chorder.apk","size":16423628,"browser_download_url":"https://github.com/o/chorder/releases/download/android-v1.3/chorder.apk"}]}
    """.trimIndent()

    @Test fun `reads the version and the app's download from the latest release`() {
        assertEquals(Release("1.3", "https://github.com/o/chorder/releases/download/android-v1.3/chorder.apk"), releaseFrom(latest))
    }

    @Test fun `ignores releases that are not the Android app or have no app attached`() {
        assertNull(releaseFrom(latest.replace("android-v1.3", "web-2")))
        assertNull(releaseFrom(latest.replace("chorder.apk", "other.zip")))
        assertNull(releaseFrom("not json"))
    }

    @Test fun `compares versions number by number`() {
        assertTrue(isNewer("1.3", "1.2"))
        assertTrue(isNewer("1.10", "1.9"))
        assertTrue(isNewer("2", "1.9"))
        assertTrue(isNewer("1.2.1", "1.2"))
        assertFalse(isNewer("1.2", "1.2"))
        assertFalse(isNewer("1.1", "1.2"))
        assertFalse(isNewer("1.2", "1.2.0"))
    }
}
