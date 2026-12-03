package com.easyhost

import org.junit.Assert.assertTrue
import org.junit.Test

class LiveReloadTest {
    @Test
    fun injectsBeforeClosingBody() {
        val result = String(LiveReload.inject("<html><body>ok</body></html>".toByteArray()), Charsets.ISO_8859_1)
        assertTrue(result.indexOf(LiveReload.ENDPOINT) in 0 until result.indexOf("</body>"))
        assertTrue(result.endsWith("</body></html>"))
    }

    @Test
    fun appendsScriptWhenBodyIsMissing() {
        val result = String(LiveReload.inject("<main>ok</main>".toByteArray()), Charsets.ISO_8859_1)
        assertTrue(result.startsWith("<main>ok</main>"))
        assertTrue(result.contains(LiveReload.ENDPOINT))
    }
}
