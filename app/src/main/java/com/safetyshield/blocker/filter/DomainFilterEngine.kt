package com.safetyshield.blocker.filter

import com.safetyshield.blocker.data.AppConfig
import com.safetyshield.blocker.data.BlockReason
import com.safetyshield.blocker.data.FilterMode
import com.safetyshield.blocker.data.FilterSettings

/**
 * Fast, pure-Kotlin domain filtering engine.
 * Evaluates DNS query names in O(labels) using suffix matching and token-boundary heuristics.
 */
class DomainFilterEngine(
    @Volatile private var settings: FilterSettings = FilterSettings()
) {
    @Volatile private var normalizedBlocklist: Set<String> = emptySet()
    @Volatile private var normalizedAllowlist: Set<String> = emptySet()

    init {
        updateSettings(settings)
    }

    fun updateSettings(newSettings: FilterSettings) {
        settings = newSettings
        normalizedBlocklist = newSettings.customBlocklist.mapNotNull(::normalizeDomain).toSet()
        normalizedAllowlist = newSettings.customAllowlist.mapNotNull(::normalizeDomain).toSet()
    }

    fun evaluate(rawDomain: String): BlockReason {
        val domain = normalizeDomain(rawDomain) ?: return BlockReason.ALLOWED

        // Always allow our configured upstream DNS hosts so DoT resolution never deadlocks
        if (domain == AppConfig.DEFAULT_ADGUARD_DNS_HOST ||
            domain == AppConfig.FAMILY_ADGUARD_DNS_HOST ||
            domain == normalizeDomain(settings.activeDnsHost)
        ) {
            return BlockReason.ALLOWED
        }

        // Strict "Official Sites Only" mode: block everything not explicitly in allowlist
        if (settings.filterMode == FilterMode.ALLOWLIST_ONLY) {
            // Even in allowlist mode, respect explicit custom blocklist overrides
            if (matchesAnySuffix(domain, normalizedBlocklist)) {
                return BlockReason.CUSTOM_BLOCK
            }
            return if (matchesAnySuffix(domain, normalizedAllowlist)) {
                BlockReason.ALLOWED
            } else {
                BlockReason.NOT_IN_ALLOWLIST
            }
        }

        // Blocklist mode: custom allowlist overrides built-in rules
        if (matchesAnySuffix(domain, normalizedAllowlist)) {
            return BlockReason.ALLOWED
        }

        // 1. Custom user blocklist
        if (matchesAnySuffix(domain, normalizedBlocklist)) {
            return BlockReason.CUSTOM_BLOCK
        }

        val labels = domain.split('.')
        val tld = labels.lastOrNull().orEmpty()
        val tokens = extractTokens(labels)

        // 2. Adult content blocking
        if (settings.blockAdult) {
            if (matchesAnySuffix(domain, BuiltInRules.adultDomains)) {
                return BlockReason.ADULT
            }
            if (tld in BuiltInRules.adultTlds) {
                return BlockReason.ADULT
            }
            if (tokens.any { it in BuiltInRules.adultTokens }) {
                return BlockReason.ADULT
            }
        }

        // 3. Unofficial / suspicious / phishing / piracy blocking
        if (settings.blockUnofficial) {
            if (matchesAnySuffix(domain, BuiltInRules.unofficialDomains)) {
                return BlockReason.UNOFFICIAL
            }
            if (tld in BuiltInRules.unofficialTlds) {
                return BlockReason.UNOFFICIAL
            }
            // Block punycode IDN homograph domains (commonly used for spoofed official sites)
            if (labels.any { it.startsWith("xn--") }) {
                return BlockReason.UNOFFICIAL
            }
            if (tokens.any { it in BuiltInRules.unofficialTokens }) {
                return BlockReason.UNOFFICIAL
            }
            // Brand lookalike check (e.g. paypal-security-update.com or alrajhi-verify.net)
            if (isSuspiciousBrandLookalike(domain, labels, tokens)) {
                return BlockReason.UNOFFICIAL
            }
        }

        return BlockReason.ALLOWED
    }

    private fun isSuspiciousBrandLookalike(
        domain: String,
        labels: List<String>,
        tokens: Set<String>
    ): Boolean {
        if (matchesAnySuffix(domain, BuiltInRules.officialBrandAllowedDomains)) {
            return false
        }
        // Only flag when a protected brand appears inside a multi-part hyphenated label or subdomain
        // with suspicious verification/unofficial words, minimizing false positives.
        val suspiciousHints = setOf(
            "login", "verify", "secure", "update", "auth", "support", "help",
            "bonus", "free", "gift", "claim", "wallet", "account", "signin",
            "banking", "confirm", "unlock", "official", "apk", "mod", "mirror"
        )
        val hasBrand = tokens.any { it in BuiltInRules.protectedBrandNames }
        val hasSuspiciousHint = tokens.any { it in suspiciousHints }
        if (hasBrand && hasSuspiciousHint) {
            return true
        }
        // Flag subdomains that impersonate a protected brand (e.g. whatsapp.evil-site.com)
        if (labels.size >= 3) {
            val subLabels = labels.dropLast(2)
            if (subLabels.any { it in BuiltInRules.protectedBrandNames }) {
                return true
            }
        }
        return false
    }

    private fun extractTokens(labels: List<String>): Set<String> {
        val result = mutableSetOf<String>()
        for (label in labels) {
            if (label.isBlank()) continue
            result.add(label)
            for (part in label.split('-', '_')) {
                if (part.isNotBlank()) {
                    result.add(part)
                }
            }
        }
        return result
    }

    companion object {
        /**
         * Matches exact domain or any parent suffix (e.g. `sub.evil.com` matches `evil.com`).
         */
        fun matchesAnySuffix(domain: String, domainSet: Set<String>): Boolean {
            if (domainSet.isEmpty()) return false
            var current = domain
            while (true) {
                if (current in domainSet) return true
                val dotIndex = current.indexOf('.')
                if (dotIndex == -1 || dotIndex == current.lastIndex) return false
                current = current.substring(dotIndex + 1)
            }
        }

        /**
         * Normalizes user input or raw DNS names (`https://www.Example.COM/path?a=1` -> `example.com`).
         */
        fun normalizeDomain(input: String): String? {
            var value = input.trim().lowercase()
            if (value.isEmpty()) return null

            // Strip scheme
            val schemeIdx = value.indexOf("://")
            if (schemeIdx != -1) {
                value = value.substring(schemeIdx + 3)
            }
            // Strip wildcard prefix like *.example.com
            if (value.startsWith("*.")) {
                value = value.substring(2)
            }
            // Strip path, query, fragment
            value = value.substringBefore('/').substringBefore('?').substringBefore('#')
            // Strip credentials if any
            if ('@' in value) {
                value = value.substringAfterLast('@')
            }
            // Strip port
            value = value.substringBefore(':')
            // Strip trailing and leading dots
            value = value.trim('.')
            // Strip leading www.
            if (value.startsWith("www.") && value.length > 4) {
                value = value.substring(4)
            }
            // Reject whitespace or invalid characters
            if (value.isEmpty() || value.length > 253 || value.contains(' ')) return null
            if (!value.all { it.isLetterOrDigit() || it == '.' || it == '-' || it == '_' }) return null
            return value
        }
    }
}
