package com.shortcutalter.app.platform.actions

import kotlin.test.Test
import kotlin.test.assertEquals

class UrlNormalizerTest {
    @Test
    fun `leaves a URL with an explicit scheme untouched`() {
        assertEquals("http://example.com", UrlNormalizer.withScheme("http://example.com"))
        assertEquals("https://example.com", UrlNormalizer.withScheme("https://example.com"))
    }

    @Test
    fun `defaults to https when no scheme is given`() {
        assertEquals("https://example.com", UrlNormalizer.withScheme("example.com"))
    }
}
