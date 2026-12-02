package com.bloqueads.model;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AdBlockFilterTest {

    @Test
    public void testExactAndCaseInsensitiveMatch() {
        AdBlockFilter filter = new AdBlockFilter();
        assertTrue(filter.isBlocked("ads.google.com"));
        assertTrue(filter.isBlocked("ADS.GOOGLE.COM"));
        assertTrue(filter.isBlocked("doubleclick.net."));
    }

    @Test
    public void testSubdomainAndMobileAdNetworkBlocking() {
        AdBlockFilter filter = new AdBlockFilter();
        assertTrue(filter.isBlocked("stats.g.doubleclick.net"));
        assertTrue(filter.isBlocked("a.b.taboola.com"));
        assertTrue(filter.isBlocked("applovin.com"));
        assertTrue(filter.isBlocked("rt.applovin.com"));
        assertTrue(filter.isBlocked("criteo.net"));
        assertTrue(filter.isBlocked("unityads.unity3d.com"));
        assertTrue(filter.isBlocked("amazon-adsystem.com"));
    }

    @Test
    public void testLegitimateDomainsAndSuffixCollisionNotBlocked() {
        AdBlockFilter filter = new AdBlockFilter();
        assertFalse(filter.isBlocked("google.com"));
        assertFalse(filter.isBlocked("youtube.com"));
        assertFalse(filter.isBlocked("facebook.com"));
        assertFalse(filter.isBlocked("example.org"));
        assertFalse(filter.isBlocked("notdoubleclick.net"));
        assertFalse(filter.isBlocked(""));
        assertFalse(filter.isBlocked(null));
    }

    @Test
    public void testAddDomain() {
        AdBlockFilter filter = new AdBlockFilter();
        assertFalse(filter.isBlocked("tracker.example.com"));
        filter.addDomain("TRACKER.EXAMPLE.COM.");
        assertTrue(filter.isBlocked("sub.tracker.example.com"));
    }

    @Test
    public void testLoadFromInputStreamAndDohCanary() throws IOException {
        String data = "# comment\n\n  adserver.example.org  \nmetrics.example.net.\n";
        AdBlockFilter filter = new AdBlockFilter(
                new ByteArrayInputStream(data.getBytes(StandardCharsets.UTF_8))
        );
        assertTrue(filter.isBlocked("adserver.example.org"));
        assertTrue(filter.isBlocked("sub.metrics.example.net"));
        assertTrue(filter.isBlocked("ads.google.com"));
        assertTrue(filter.isDohCanary("use-application-dns.net"));
        assertTrue(filter.isDohCanary("USE-APPLICATION-DNS.NET."));
        assertFalse(filter.isDohCanary("google.com"));
    }

    @Test
    public void testAdExchangePrefixesAndCdnDomains() {
        AdBlockFilter filter = new AdBlockFilter();
        assertTrue(filter.isBlocked("adx-t.example.com"));
        assertTrue(filter.isBlocked("pangle.io"));
        assertTrue(filter.isBlocked("p16-ttam-va.ibyteimg.com"));
        assertTrue(filter.isBlocked("p21-ttam-eu.ibyteimg.com"));
        assertTrue(filter.isBlocked("p16-common-sign.tiktokcdn.com"));

        assertFalse(filter.isBlocked("mobile-backend.example.com"));
        assertFalse(filter.isBlocked("prod-ws.example.com"));
        assertFalse(filter.isBlocked("image-cdn.example.com"));
        assertFalse(filter.isBlocked("api.example.org"));
    }

    @Test
    public void testInAppMonetizationSdkPrefixesAndMediationDomains() {
        AdBlockFilter filter = new AdBlockFilter();
        assertTrue(filter.isBlocked("adserver.game.com"));
        assertTrue(filter.isBlocked("ads-sdk.example.com"));
        assertTrue(filter.isBlocked("mobileads.provider.net"));
        assertTrue(filter.isBlocked("openrtb.exchange.io"));
        assertTrue(filter.isBlocked("p16-ads-sg.byteoversea.com"));
        assertTrue(filter.isBlocked("tradplusad.com"));
        assertTrue(filter.isBlocked("toponad.com"));

        assertFalse(filter.isBlocked("google.com"));
        assertFalse(filter.isBlocked("play.google.com"));
        assertFalse(filter.isBlocked("api.github.com"));
        assertFalse(filter.isBlocked("mobile-backend.example.com"));
    }

    @Test
    public void testWhitelistOverridesBlocklistAndPrefixes() {
        AdBlockFilter filter = new AdBlockFilter();
        assertTrue(filter.isBlocked("ads.google.com"));
        assertTrue(filter.isBlocked("adserver.example.org"));

        filter.addWhitelistedDomain("google.com");
        filter.addWhitelistedDomain("adserver.example.org.");
        assertFalse(filter.isBlocked("ads.google.com"));
        assertFalse(filter.isBlocked("adserver.example.org"));

        filter.removeWhitelistedDomain("google.com");
        assertTrue(filter.isBlocked("ads.google.com"));
    }
}
