package com.bloqueads.network;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BlocklistUpdaterTest {

    @Test
    public void testMergeAndPruneDomains() {
        List<String> adguard = Arrays.asList(
                "! comment",
                "||doubleclick.net^",
                "||ads.doubleclick.net^$important",
                "||allowed-exception.net^",
                "@@||allowed-exception.net^",
                "||google.com^"
        );
        List<String> plain = Arrays.asList(
                "# HaGeZi comment",
                "*.applovin.com",
                "*.rt.applovin.com",
                "example-tracker.org.",
                "127.0.0.1"
        );

        List<String> result = BlocklistUpdater.mergeAndPruneDomains(adguard, plain);
        assertEquals(3, result.size());
        assertTrue(result.contains("applovin.com"));
        assertTrue(result.contains("doubleclick.net"));
        assertTrue(result.contains("example-tracker.org"));

        // Pruned redundant subdomains & protected/allowed domains
        assertFalse(result.contains("ads.doubleclick.net"));
        assertFalse(result.contains("rt.applovin.com"));
        assertFalse(result.contains("allowed-exception.net"));
        assertFalse(result.contains("google.com"));
    }
}
