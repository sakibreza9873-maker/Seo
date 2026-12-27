package com.example

import com.example.ui.studio.validateAndNormalizeCustomLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CustomLinkValidationTest {

    @Test
    fun autoPrefixesHttpsWhenSchemeMissing() {
        val (link, error) = validateAndNormalizeCustomLink("  My Store  ", "  minesaf.in/shop  ")
        assertNull(error)
        assertNotNull(link)
        assertEquals("My Store", link!!.label)
        assertEquals("https://minesaf.in/shop", link.url)
    }

    @Test
    fun preservesExplicitHttpsAndHttpSchemes() {
        val (httpsLink, httpsErr) = validateAndNormalizeCustomLink("Portfolio", "https://example.com/work")
        assertNull(httpsErr)
        assertEquals("https://example.com/work", httpsLink!!.url)

        val (httpLink, httpErr) = validateAndNormalizeCustomLink("Legacy", "http://example.org")
        assertNull(httpErr)
        assertEquals("http://example.org", httpLink!!.url)
    }

    @Test
    fun rejectsBlankTitleOrBlankUrl() {
        val (noTitle, titleErr) = validateAndNormalizeCustomLink("   ", "https://minesaf.in")
        assertNull(noTitle)
        assertNotNull(titleErr)

        val (noUrl, urlErr) = validateAndNormalizeCustomLink("Website", "   ")
        assertNull(noUrl)
        assertNotNull(urlErr)
    }

    @Test
    fun rejectsInvalidUrlsWithSpacesOrMissingDomain() {
        val (spaces, spacesErr) = validateAndNormalizeCustomLink("Docs", "https://bad url.com")
        assertNull(spaces)
        assertNotNull(spacesErr)

        val (noDot, noDotErr) = validateAndNormalizeCustomLink("Local", "localhost")
        assertNull(noDot)
        assertNotNull(noDotErr)
    }
}
