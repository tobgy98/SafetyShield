package com.safetyshield.blocker

import com.safetyshield.blocker.data.AppConfig
import com.safetyshield.blocker.data.BlockReason
import com.safetyshield.blocker.data.FilterMode
import com.safetyshield.blocker.data.FilterSettings
import com.safetyshield.blocker.filter.BuiltInRules
import com.safetyshield.blocker.filter.DomainFilterEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DomainFilterEngineTest {

    @Test
    fun `blocks known adult domains and subdomains`() {
        val engine = DomainFilterEngine(FilterSettings())
        assertEquals(BlockReason.ADULT, engine.evaluate("pornhub.com"))
        assertEquals(BlockReason.ADULT, engine.evaluate("www.pornhub.com"))
        assertEquals(BlockReason.ADULT, engine.evaluate("cdn.xvideos.com"))
        assertEquals(BlockReason.ADULT, engine.evaluate("example.xxx"))
        assertEquals(BlockReason.ADULT, engine.evaluate("free-nsfw-gallery.org"))
    }

    @Test
    fun `does not false-positive on legitimate words containing substrings`() {
        val engine = DomainFilterEngine(FilterSettings())
        assertEquals(BlockReason.ALLOWED, engine.evaluate("essex.ac.uk"))
        assertEquals(BlockReason.ALLOWED, engine.evaluate("sussex.edu"))
        assertEquals(BlockReason.ALLOWED, engine.evaluate("classic-news.com"))
        assertEquals(BlockReason.ALLOWED, engine.evaluate("wikipedia.org"))
        assertEquals(BlockReason.ALLOWED, engine.evaluate("absher.sa"))
        assertEquals(BlockReason.ALLOWED, engine.evaluate("alrajhibank.com.sa"))
    }

    @Test
    fun `always allows configured dns_adguard_com upstream host`() {
        val engine = DomainFilterEngine(FilterSettings(filterMode = FilterMode.ALLOWLIST_ONLY))
        assertEquals(BlockReason.ALLOWED, engine.evaluate(AppConfig.DEFAULT_ADGUARD_DNS_HOST))
        assertEquals(BlockReason.ALLOWED, engine.evaluate(AppConfig.FAMILY_ADGUARD_DNS_HOST))
    }

    @Test
    fun `blocks unofficial cracked apk phishing and punycode sites`() {
        val engine = DomainFilterEngine(FilterSettings())
        assertEquals(BlockReason.UNOFFICIAL, engine.evaluate("apkpure.com"))
        assertEquals(BlockReason.UNOFFICIAL, engine.evaluate("dl.moddroid.com"))
        assertEquals(BlockReason.UNOFFICIAL, engine.evaluate("free-gift.tk"))
        assertEquals(BlockReason.UNOFFICIAL, engine.evaluate("xn--pple-43d.com"))
        assertEquals(BlockReason.UNOFFICIAL, engine.evaluate("paypal-verify-login.org"))
        assertEquals(BlockReason.UNOFFICIAL, engine.evaluate("absher.evil-mirror.net"))
        assertEquals(BlockReason.ALLOWED, engine.evaluate("www.absher.sa"))
        assertEquals(BlockReason.ALLOWED, engine.evaluate("paypal.com"))
    }

    @Test
    fun `strict official allowlist mode blocks everything outside approved list`() {
        val engine = DomainFilterEngine(
            FilterSettings(
                filterMode = FilterMode.ALLOWLIST_ONLY,
                customAllowlist = BuiltInRules.defaultOfficialAllowlist
            )
        )
        assertEquals(BlockReason.ALLOWED, engine.evaluate("www.absher.sa"))
        assertEquals(BlockReason.ALLOWED, engine.evaluate("portal.moh.gov.sa"))
        assertEquals(BlockReason.ALLOWED, engine.evaluate("stc.com.sa"))
        assertEquals(BlockReason.NOT_IN_ALLOWLIST, engine.evaluate("random-blog.net"))
        assertEquals(BlockReason.NOT_IN_ALLOWLIST, engine.evaluate("unknown-site.io"))
    }

    @Test
    fun `normalizes urls wildcards and rejects invalid input`() {
        assertEquals(
            "example.com",
            DomainFilterEngine.normalizeDomain("https://www.Example.COM:443/path?x=1#top")
        )
        assertEquals("sub.site.org", DomainFilterEngine.normalizeDomain("*.sub.site.org."))
        assertNull(DomainFilterEngine.normalizeDomain("   "))
        assertNull(DomainFilterEngine.normalizeDomain("not a domain!"))
    }
}
