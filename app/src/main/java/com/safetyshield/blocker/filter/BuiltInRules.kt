package com.safetyshield.blocker.filter

/**
 * Curated on-device baseline rules.
 * - Adult domains and token-based adult keywords (checked on label tokens to avoid false positives).
 * - Unofficial/clone/piracy/phishing/scam indicators and risky TLDs.
 * - Essential official allowlist used as starter entries for "Strict Official Only" mode.
 *
 * All ads & tracker filtering is handled seamlessly upstream via `dns.adguard.com`.
 */
object BuiltInRules {

    val adultDomains: Set<String> = setOf(
        "pornhub.com", "pornhubpremium.com", "xvideos.com", "xnxx.com", "xhamster.com",
        "redtube.com", "youporn.com", "tube8.com", "spankbang.com", "beeg.com",
        "brazzers.com", "bangbros.com", "naughtyamerica.com", "realitykings.com",
        "chaturbate.com", "stripchat.com", "bongacams.com", "cam4.com", "livejasmin.com",
        "camsoda.com", "myfreecams.com", "onlyfans.com", "fansly.com", "manyvids.com",
        "eporner.com", "txxx.com", "hqporner.com", "youjizz.com", "tnaflix.com",
        "drtuber.com", "nuvid.com", "sunporno.com", "anysex.com", "sex.com",
        "porn.com", "porn300.com", "porntrex.com", "pornone.com", "porndig.com",
        "motherless.com", "heavy-r.com", "efukt.com", "rule34.xxx", "nhentai.net",
        "hentaihaven.xxx", "hanime.tv", "e-hentai.org", "gelbooru.com", "danbooru.donmai.us",
        "xhamsterlive.com", "erome.com", "fapello.com", "coomer.su", "kemono.su",
        "pornpics.com", "imagefap.com", "literotica.com", "xnxx2.com", "xvideos2.com",
        "xvideos3.com", "xxx.com", "adultfriendfinder.com", "ashleymadison.com",
        "sexarab.com", "arabsex.com", "arabxnxx.com", "aflamsex.com", "sexxarab.com",
        "69arab.com", "neekarab.com", "pornarab.com"
    )

    val adultTlds: Set<String> = setOf(
        "xxx", "porn", "sex", "adult", "cam", "webcam", "sexy", "eros"
    )

    // Matched ONLY as complete hyphen/dot-delimited label tokens (never bare substrings)
    // so legitimate words like "essex", "sussex", "assassin", "classic" are never blocked.
    val adultTokens: Set<String> = setOf(
        "porn", "porno", "pornhub", "xxx", "xnxx", "xvideos", "xhamster",
        "hentai", "nsfw", "erotic", "erotica", "sex", "sexy", "sexchat",
        "sexcam", "camgirl", "livecam", "nudes", "nude", "blowjob", "milf",
        "bdsm", "fetish", "onlyfans", "fap", "chaturbate", "stripchat",
        "redtube", "youporn", "spankbang", "brazzers", "neek", "aflamsex",
        "arabsex", "sexarab", "sexx"
    )

    // Unofficial, cracked APK, piracy, phishing-lure, and shady shortener/mirror domains
    val unofficialDomains: Set<String> = setOf(
        "apkpure.com", "apkcombo.com", "apkmody.io", "moddroid.com", "happymod.com",
        "an1.com", "5play.ru", "rexdl.com", "getmodsapk.com", "liteapks.com",
        "oceanofgames.com", "fitgirl-repacks.site", "cracked-games.org", "igg-games.com",
        "1337x.to", "thepiratebay.org", "yts.mx", "rarbg.to", "kickasstorrents.to",
        "fmovies.to", "123moviesfree.net", "solarmovie.pe", "egybest.com", "faselhd.co",
        "akwam.to", "cimanow.cc", "mycima.to", "wecima.watch", "arabseed.onl",
        "bit.ly", "tinyurl.com", "is.gd", "shorturl.at", "cutt.ly", "ouo.io",
        "adf.ly", "shrinkme.io", "linkvertise.com",
        "grabify.link", "iplogger.org", "2no.co",
        "ngrok.io", "ngrok-free.app", "trycloudflare.com",
        "1xbet.com", "melbet.com", "mostbet.com", "betway.com", "stake.com"
    )

    // Risky/abused free or spam-heavy TLDs commonly used by unofficial phishing/scam sites
    val unofficialTlds: Set<String> = setOf(
        "tk", "ml", "ga", "cf", "gq", "zip", "mov", "kim", "loan", "click",
        "racing", "download", "work", "party", "gdn", "bid", "win", "bet", "casino"
    )

    // Label tokens indicative of pirated APKs, credential phishing, or unofficial mirrors
    val unofficialTokens: Set<String> = setOf(
        "modapk", "apkmod", "hacked", "keygen", "warez", "cracked", "nulled",
        "freerobux", "freemoney", "giveaway", "phishing", "loginverify",
        "verifyaccount", "securelogin", "walletverify", "airdrop", "1xbet",
        "betting", "casino", "gambling", "egybest", "akwam", "mycima", "wecima"
    )

    // Popular brands watched for obvious unofficial lookalike domains (e.g. paypal-verify-secure.top)
    val protectedBrandNames: Set<String> = setOf(
        "paypal", "apple", "icloud", "microsoft", "google", "whatsapp",
        "telegram", "instagram", "facebook", "binance", "absher", "nafath",
        "tawakkalna", "alrajhi", "alahli", "snb", "stc", "stcpay", "urpay",
        "aramco", "qiwa", "madrasati"
    )

    val officialBrandAllowedDomains: Set<String> = setOf(
        "paypal.com", "apple.com", "icloud.com", "microsoft.com", "live.com",
        "google.com", "googleapis.com", "gstatic.com", "googleusercontent.com",
        "googlevideo.com", "youtube.com", "ytimg.com", "android.com", "gvt1.com", "gvt2.com",
        "whatsapp.com", "whatsapp.net", "telegram.org", "t.me",
        "instagram.com", "cdninstagram.com", "facebook.com", "fbcdn.net", "meta.com",
        "binance.com", "absher.sa", "nafath.sa", "tawakkalna.sdaia.gov.sa",
        "sdaia.gov.sa", "alrajhibank.com.sa", "alahli.com", "snb.sa",
        "stc.com.sa", "stcpay.com.sa", "urpay.com.sa", "aramco.com",
        "qiwa.sa", "madrasati.sa", "schools.madrasati.sa", "gov.sa", "edu.sa"
    )

    // Starter official allowlist when user activates "Strict Official Sites Only" mode
    val defaultOfficialAllowlist: Set<String> = setOf(
        // Required DNS / AdGuard / Android system connectivity
        "dns.adguard.com",
        "family.adguard-dns.com",
        "adguard.com",
        "adguard-dns.com",
        "connectivitycheck.gstatic.com",
        "play.googleapis.com",
        "android.clients.google.com",
        "time.android.com",
        // Official Government & Education suffixes (suffix matching allows all *.gov.sa etc.)
        "gov.sa",
        "edu.sa",
        "gov",
        "edu",
        "absher.sa",
        "nafath.sa",
        "my.gov.sa",
        "qiwa.sa",
        "madrasati.sa",
        "moh.gov.sa",
        "moe.gov.sa",
        // Essential official platforms & communication
        "google.com",
        "gstatic.com",
        "googleapis.com",
        "googleusercontent.com",
        "whatsapp.com",
        "whatsapp.net",
        "microsoft.com",
        "apple.com",
        "wikipedia.org",
        "islamqa.info",
        "quran.com",
        "github.com",
        // Saudi major official banks & telecom
        "alrajhibank.com.sa",
        "alahli.com",
        "stc.com.sa",
        "stcpay.com.sa",
        "urpay.com.sa",
        "aramco.com"
    )

    val ruleCountSummary: Int
        get() = adultDomains.size + adultTlds.size + adultTokens.size +
            unofficialDomains.size + unofficialTlds.size + unofficialTokens.size +
            protectedBrandNames.size
}
