package com.bloqueads.model;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * In-memory domain blocklist backed by a HashSet for DNS sinkholing.
 */
public final class AdBlockFilter {

    private static final String DOH_CANARY_DOMAIN = "use-application-dns.net";

    private static final String[] BUILTIN_DOMAINS = {
            "ads.google.com",
            "doubleclick.net",
            "ad.doubleclick.net",
            "googleadservices.com",
            "googlesyndication.com",
            "pagead2.googlesyndication.com",
            "adservice.google.com",
            "analytics.google.com",
            "google-analytics.com",
            "2mdn.net",
            "admob.com",
            "adtrafficquality.google",
            "fundingchoicesmessages.google.com",
            "imasdk.googleapis.com",
            "app-measurement.com",
            "applovin.com",
            "applvn.com",
            "unityads.unity3d.com",
            "ads.unity3d.com",
            "ironsrc.com",
            "supersonicads.com",
            "vungle.com",
            "liftoff.io",
            "inmobi.com",
            "inmobicdn.net",
            "chartboost.com",
            "adcolony.com",
            "fyber.com",
            "inner-active.mobi",
            "smaato.net",
            "tapjoy.com",
            "tapjoyads.com",
            "startappservice.com",
            "startappexchange.com",
            "startapp.com",
            "pangle-global.com",
            "pangolin-sdk-toutiao.com",
            "pglstatp-toutiao.com",
            "mbridge.com",
            "mintegral.com",
            "rayjump.com",
            "bigo.sg",
            "moloco.com",
            "molocoads.com",
            "digitalturbine.com",
            "kidoz.net",
            "ogury.com",
            "ogury.io",
            "hyprmx.com",
            "verve.com",
            "pubnative.net",
            "bidmachine.io",
            "appodeal.com",
            "appodealx.com",
            "ads.facebook.com",
            "an.facebook.com",
            "audiencenetwork.facebook.com",
            "ads.instagram.com",
            "ads.tiktok.com",
            "analytics.tiktok.com",
            "ads-api.tiktok.com",
            "ads.twitter.com",
            "ads.x.com",
            "ads.reddit.com",
            "ads.pinterest.com",
            "ads.linkedin.com",
            "ads.snapchat.com",
            "adnxs.com",
            "criteo.com",
            "criteo.net",
            "amazon-adsystem.com",
            "pubmatic.com",
            "openx.net",
            "rubiconproject.com",
            "smartadserver.com",
            "casalemedia.com",
            "indexww.com",
            "moatads.com",
            "scorecardresearch.com",
            "quantserve.com",
            "taboola.com",
            "outbrain.com",
            "mgid.com",
            "revcontent.com",
            "media.net",
            "adskeeper.com",
            "propellerads.com",
            "popads.net",
            "popcash.net",
            "exoclick.com",
            "trafficjunky.net",
            "adsterra.com",
            "adsterra.net",
            "bidswitch.net",
            "teads.tv",
            "triplelift.com",
            "yieldmo.com",
            "sharethrough.com",
            "sovrn.com",
            "lijit.com",
            "33across.com",
            "adform.net",
            "advertising.com",
            "adroll.com",
            "adsrvr.org",
            "demdex.net",
            "krxd.net",
            "rlcdn.com",
            "bluekai.com",
            "exelator.com",
            "eyeota.net",
            "tapad.com",
            "turn.com",
            "contextweb.com",
            "gumgum.com",
            "kargo.com",
            "undertone.com",
            "spotxchange.com",
            "springserve.com",
            "freewheel.tv",
            "connatix.com",
            "zemanta.com",
            "nativo.com",
            "doubleverify.com",
            "adsafeprotected.com",
            "flurry.com",
            "adjust.com",
            "appsflyer.com",
            "branch.io",
            "kochava.com",
            "singular.net",
            "onesignal.com",
            "yandexadexchange.net",
            "an.yandex.ru",
            "ads.yahoo.com",
            "adtech.de",
            "adtechus.com",
            "zedo.com",
            "adblade.com",
            "buysellads.com",
            "carbonads.com",
            "ethicalads.io",
            "clickadu.com",
            "hilltopads.net",
            "monetag.com",
            "a-ads.com",
            "juicyads.com",
            "plugrush.com",
            "admaven.com",
            "onclkds.com",
            "pushground.com",
            "richpush.co",
            "galaksion.com",
            "evadav.com",
            "rollerads.com",
            "adcash.com",
            "acscdn.com",
            "acint.net",
            "serving-sys.com",
            "sizmek.com",
            "flashtalking.com",
            "innovid.com",
            "celtra.com",
            "extremereach.io",
            "jivox.com",
            "p16-ttam-va.ibyteimg.com",
            "p16-ttam-sg.ibyteimg.com",
            "p19-ttam-va.ibyteimg.com",
            "p19-ttam-sg.ibyteimg.com",
            "p16-common-sign.tiktokcdn.com",
            "pangle.io",
            "pangle-b.io",
            "dns.google",
            "dns.google.com",
            "cloudflare-dns.com",
            "mozilla.cloudflare-dns.com",
            "dns.quad9.net",
            "doh.opendns.com",
            "dns.alidns.com",
            "doh.pub",
            "admob.googleapis.com",
            "mediation.admob.com",
            "doubleclick-cn.net",
            "googleadsserving.cn",
            "ads.youtube.com",
            "csi.gstatic.com",
            "ad-delivery.net",
            "kwai-pro.com",
            "sigmob.cn",
            "sigmob.com",
            "tradplusad.com",
            "toponad.com",
            "anythinktech.com",
            "max.applovin.com"
    };

    private static final String[] AD_HOST_PREFIXES = {
            "adx.", "adx-",
            "adserver.", "adservice.", "adsystem.",
            "pagead.", "pagead2.", "pubads.", "securepubads.", "openrtb.",
            "adclick.", "adtrack.", "adimg.", "adcdn.", "advideo.", "adstatic.",
            "ads-api.", "ad-api.", "ads-sdk.", "ad-sdk.", "sdk-ads.", "adsdk.",
            "mobileads.", "inappads."
    };

    private final Set<String> blockedDomains;
    private final Set<String> whitelistedDomains;

    public AdBlockFilter() {
        this.blockedDomains = Collections.synchronizedSet(new HashSet<>(Arrays.asList(BUILTIN_DOMAINS)));
        this.whitelistedDomains = Collections.synchronizedSet(new HashSet<>());
    }

    /**
     * Builds an AdBlockFilter pre-populated with built-in domains plus all domains
     * read line-by-line from the provided stream (ignoring blank lines and '#' comments).
     */
    public AdBlockFilter(InputStream blocklistStream) throws IOException {
        this(blocklistStream, null);
    }

    /**
     * Builds an AdBlockFilter with an optional user whitelist that overrides all block rules.
     */
    public AdBlockFilter(InputStream blocklistStream, Collection<String> whitelist) throws IOException {
        HashSet<String> domainSet = new HashSet<>(500000);
        domainSet.addAll(Arrays.asList(BUILTIN_DOMAINS));

        if (blocklistStream != null) {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(blocklistStream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isEmpty() || line.charAt(0) == '#') {
                        continue;
                    }
                    String normalized = normalizeDomain(line);
                    if (normalized != null && !normalized.isEmpty()) {
                        domainSet.add(normalized);
                    }
                }
            }
        }

        this.blockedDomains = Collections.synchronizedSet(domainSet);
        this.whitelistedDomains = Collections.synchronizedSet(new HashSet<>());
        setWhitelistedDomains(whitelist);
    }

    public void setWhitelistedDomains(Collection<String> whitelist) {
        whitelistedDomains.clear();
        if (whitelist == null) {
            return;
        }
        for (String domain : whitelist) {
            addWhitelistedDomain(domain);
        }
    }

    public void addWhitelistedDomain(String domain) {
        String normalized = normalizeDomain(domain);
        if (normalized != null && !normalized.isEmpty()) {
            whitelistedDomains.add(normalized);
        }
    }

    public void removeWhitelistedDomain(String domain) {
        String normalized = normalizeDomain(domain);
        if (normalized != null && !normalized.isEmpty()) {
            whitelistedDomains.remove(normalized);
        }
    }

    public boolean isWhitelisted(String domain) {
        String normalized = normalizeDomain(domain);
        if (normalized == null || normalized.isEmpty()) {
            return false;
        }
        return matchesDomainOrParent(whitelistedDomains, normalized);
    }

    /**
     * Checks whether the queried domain is Firefox's DoH canary domain.
     */
    public boolean isDohCanary(String domain) {
        String normalized = normalizeDomain(domain);
        return DOH_CANARY_DOMAIN.equals(normalized);
    }

    /**
     * Checks whether the queried domain or any of its parent domain labels is blocked
     * (unless explicitly whitelisted).
     */
    public boolean isBlocked(String domain) {
        String normalized = normalizeDomain(domain);
        if (normalized == null || normalized.isEmpty()) {
            return false;
        }
        if (matchesDomainOrParent(whitelistedDomains, normalized)) {
            return false;
        }
        if (matchesDomainOrParent(blockedDomains, normalized)) {
            return true;
        }
        return matchesAdCdnPattern(normalized);
    }

    private static boolean matchesDomainOrParent(Set<String> set, String normalized) {
        if (set.isEmpty()) {
            return false;
        }
        String candidate = normalized;
        while (!candidate.isEmpty()) {
            if (set.contains(candidate)) {
                return true;
            }
            int dotIndex = candidate.indexOf('.');
            if (dotIndex < 0) {
                break;
            }
            candidate = candidate.substring(dotIndex + 1);
        }
        return false;
    }

    private static boolean matchesAdCdnPattern(String normalized) {
        if ((normalized.endsWith(".ibyteimg.com")
                || normalized.endsWith(".tiktokcdn.com")
                || normalized.endsWith(".byteoversea.com"))
                && (normalized.contains("-ttam-")
                || normalized.contains("-ad-")
                || normalized.contains("-ads-"))) {
            return true;
        }
        for (String prefix : AD_HOST_PREFIXES) {
            if (normalized.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Adds a domain to the in-memory blocklist after normalizing it.
     */
    public void addDomain(String domain) {
        String normalized = normalizeDomain(domain);
        if (normalized != null && !normalized.isEmpty()) {
            blockedDomains.add(normalized);
        }
    }

    public int getBlockedCount() {
        return blockedDomains.size();
    }

    private static String normalizeDomain(String domain) {
        if (domain == null) {
            return null;
        }
        String normalized = domain.trim().toLowerCase(Locale.ROOT);
        while (normalized.endsWith(".")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }
}
