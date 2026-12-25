package com.safetyshield.blocker.data

/**
 * Core constants and configuration models.
 * Default DNS on app startup is explicitly set to `dns.adguard.com`
 * to block ads and trackers immediately, combined with local blocking rules.
 */
object AppConfig {
    const val DEFAULT_ADGUARD_DNS_HOST = "dns.adguard.com"
    const val FAMILY_ADGUARD_DNS_HOST = "family.adguard-dns.com"

    const val ADGUARD_DEFAULT_IP_PRIMARY = "94.140.14.14"
    const val ADGUARD_DEFAULT_IP_SECONDARY = "94.140.15.15"
    const val ADGUARD_FAMILY_IP_PRIMARY = "94.140.14.15"
    const val ADGUARD_FAMILY_IP_SECONDARY = "94.140.15.16"

    const val DOT_PORT = 853
    const val DNS_PORT = 53

    // Local virtual interface addresses routed inside the device VPN tunnel
    const val VPN_IPV4_ADDRESS = "10.10.10.2"
    const val VPN_IPV4_DNS = "10.10.10.1"
    const val VPN_IPV6_ADDRESS = "fd00:10:10::2"
    const val VPN_IPV6_DNS = "fd00:10:10::1"
    const val VPN_MTU = 1500
}

enum class FilterMode(val id: String, val labelAr: String, val descriptionAr: String) {
    BLOCKLIST(
        id = "blocklist",
        labelAr = "وضع الحظر الذكي",
        descriptionAr = "يحجب الإباحية والمواقع غير الرسمية والمشبوهة والإعلانات، ويسمح بالمواقع العادية"
    ),
    ALLOWLIST_ONLY(
        id = "allowlist",
        labelAr = "المواقع الرسمية فقط",
        descriptionAr = "يسمح فقط بالمواقع الرسمية الموثوقة والمضافة للقائمة المسموحة، ويحجب كل ما عداها"
    );

    companion object {
        fun fromId(id: String?): FilterMode =
            entries.firstOrNull { it.id == id } ?: BLOCKLIST
    }
}

enum class DnsPreset(val id: String, val host: String, val labelAr: String, val descriptionAr: String) {
    ADGUARD_DEFAULT(
        id = "adguard_default",
        host = AppConfig.DEFAULT_ADGUARD_DNS_HOST,
        labelAr = "AdGuard لمنع الإعلانات",
        descriptionAr = "dns.adguard.com — يمنع الإعلانات والتتبع (مفعّل تلقائياً عند التشغيل)"
    ),
    ADGUARD_FAMILY(
        id = "adguard_family",
        host = AppConfig.FAMILY_ADGUARD_DNS_HOST,
        labelAr = "AdGuard العائلي + SafeSearch",
        descriptionAr = "family.adguard-dns.com — يمنع الإعلانات والإباحية ويفعّل البحث الآمن"
    ),
    CUSTOM(
        id = "custom",
        host = AppConfig.DEFAULT_ADGUARD_DNS_HOST,
        labelAr = "خادم DoT مخصص",
        descriptionAr = "أدخل أي خادم DNS-over-TLS موثوق"
    );

    companion object {
        fun fromId(id: String?): DnsPreset =
            entries.firstOrNull { it.id == id } ?: ADGUARD_DEFAULT
    }
}

enum class BlockReason(val id: String, val labelAr: String) {
    ALLOWED("allowed", "مسموح"),
    ADULT("adult", "محتوى إباحي"),
    UNOFFICIAL("unofficial", "موقع غير رسمي / مشبوه"),
    CUSTOM_BLOCK("custom", "حظر يدوي"),
    NOT_IN_ALLOWLIST("not_allowed", "خارج القائمة الرسمية");

    companion object {
        fun fromId(id: String?): BlockReason =
            entries.firstOrNull { it.id == id } ?: ALLOWED
    }
}

data class FilterSettings(
    val protectionWanted: Boolean = false,
    val filterMode: FilterMode = FilterMode.BLOCKLIST,
    val blockAdult: Boolean = true,
    val blockUnofficial: Boolean = true,
    val dnsPreset: DnsPreset = DnsPreset.ADGUARD_DEFAULT,
    val customDnsHost: String = AppConfig.DEFAULT_ADGUARD_DNS_HOST,
    val autoStartOnBoot: Boolean = true,
    val customBlocklist: Set<String> = emptySet(),
    val customAllowlist: Set<String> = emptySet()
) {
    val activeDnsHost: String
        get() = when (dnsPreset) {
            DnsPreset.ADGUARD_DEFAULT -> AppConfig.DEFAULT_ADGUARD_DNS_HOST
            DnsPreset.ADGUARD_FAMILY -> AppConfig.FAMILY_ADGUARD_DNS_HOST
            DnsPreset.CUSTOM -> customDnsHost.ifBlank { AppConfig.DEFAULT_ADGUARD_DNS_HOST }
        }

    val fallbackIps: List<String>
        get() = when (dnsPreset) {
            DnsPreset.ADGUARD_FAMILY -> listOf(
                AppConfig.ADGUARD_FAMILY_IP_PRIMARY,
                AppConfig.ADGUARD_FAMILY_IP_SECONDARY
            )
            else -> listOf(
                AppConfig.ADGUARD_DEFAULT_IP_PRIMARY,
                AppConfig.ADGUARD_DEFAULT_IP_SECONDARY
            )
        }
}

data class BlockedLogEntry(
    val id: Long,
    val domain: String,
    val reason: BlockReason,
    val timestampMs: Long
)

data class ShieldStats(
    val totalQueries: Long = 0,
    val allowedQueries: Long = 0,
    val blockedAdult: Long = 0,
    val blockedUnofficial: Long = 0,
    val blockedCustom: Long = 0,
    val blockedNotOfficial: Long = 0
) {
    val totalBlocked: Long
        get() = blockedAdult + blockedUnofficial + blockedCustom + blockedNotOfficial
}
