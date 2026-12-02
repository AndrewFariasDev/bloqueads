package com.bloqueads.network;

import android.content.Context;

import com.bloqueads.model.UserPreferences;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Downloads, parses, deduplicates, and prunes online DNS blocklists into internal app storage.
 */
public final class BlocklistUpdater {

    public static final String UPDATED_BLOCKLIST_FILENAME = "blocklist_updated.txt";

    private static final String ADGUARD_URL =
            "https://adguardteam.github.io/AdGuardSDNSFilter/Filters/filter.txt";
    private static final String HAGEZI_PRO_PLUS_URL =
            "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/wildcard/pro.plus-onlydomains.txt";
    private static final String HAGEZI_DOH_URL =
            "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/wildcard/doh-onlydomains.txt";

    private static final int CONNECT_TIMEOUT_MS = 15000;
    private static final int READ_TIMEOUT_MS = 30000;

    private static final Pattern ADGUARD_BLOCK_PATTERN =
            Pattern.compile("^\\|\\|([a-z0-9.-]+)\\^(?:\\$important)?$");
    private static final Pattern ADGUARD_ALLOW_PATTERN =
            Pattern.compile("^@@\\|\\|([a-z0-9.-]+)\\^");
    private static final Pattern DOMAIN_PATTERN = Pattern.compile("^[a-z0-9.-]+$");
    private static final Pattern IPV4_PATTERN = Pattern.compile("^\\d+\\.\\d+\\.\\d+\\.\\d+$");

    private static final Set<String> SAFE_CORE_DOMAINS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "localhost", "localhost.localdomain",
            "google.com", "googleapis.com", "gstatic.com", "youtube.com",
            "facebook.com", "instagram.com", "whatsapp.com", "whatsapp.net",
            "github.com", "microsoft.com", "apple.com", "android.com", "play.google.com"
    )));

    private BlocklistUpdater() {
    }

    public static File getUpdatedBlocklistFile(Context context) {
        return new File(context.getApplicationContext().getFilesDir(), UPDATED_BLOCKLIST_FILENAME);
    }

    /**
     * Fetches the upstream blocklists, merges/prunes them, writes atomically to internal storage,
     * and returns the final domain count.
     */
    public static int updateBlocklist(Context context) throws IOException {
        List<String> adguardLines = downloadLines(ADGUARD_URL);
        List<String> plainLines = new ArrayList<>();
        plainLines.addAll(downloadLines(HAGEZI_PRO_PLUS_URL));
        plainLines.addAll(downloadLines(HAGEZI_DOH_URL));

        List<String> finalDomains = mergeAndPruneDomains(adguardLines, plainLines);
        if (finalDomains.isEmpty()) {
            throw new IOException("La lista descargada est\u00e1 vac\u00eda");
        }

        File target = getUpdatedBlocklistFile(context);
        File temp = new File(target.getParentFile(), UPDATED_BLOCKLIST_FILENAME + ".tmp");

        try (BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(temp), StandardCharsets.UTF_8))) {
            for (String domain : finalDomains) {
                writer.write(domain);
                writer.newLine();
            }
        }

        if (target.exists() && !target.delete()) {
            // Fall through to rename/overwrite check
        }
        if (!temp.renameTo(target)) {
            try (BufferedWriter writer = new BufferedWriter(
                    new OutputStreamWriter(new FileOutputStream(target, false), StandardCharsets.UTF_8))) {
                for (String domain : finalDomains) {
                    writer.write(domain);
                    writer.newLine();
                }
            } finally {
                //noinspection ResultOfMethodCallIgnored
                temp.delete();
            }
        }

        UserPreferences.setLastListUpdate(context, System.currentTimeMillis());
        return finalDomains.size();
    }

    /**
     * Parses AdGuard-syntax rules and plain/wildcard domain lines, applies allow exceptions,
     * and removes redundant subdomains whose parent domain is already blocked.
     */
    public static List<String> mergeAndPruneDomains(
            List<String> adguardLines,
            List<String> plainDomainLines
    ) {
        HashSet<String> blocked = new HashSet<>(450000);
        HashSet<String> allowed = new HashSet<>(SAFE_CORE_DOMAINS);

        if (adguardLines != null) {
            for (String raw : adguardLines) {
                if (raw == null) {
                    continue;
                }
                String trimmed = raw.trim().toLowerCase(Locale.ROOT);
                if (trimmed.isEmpty()) {
                    continue;
                }
                Matcher allowMatch = ADGUARD_ALLOW_PATTERN.matcher(trimmed);
                if (allowMatch.find()) {
                    allowed.add(stripTrailingDots(allowMatch.group(1)));
                    continue;
                }
                Matcher blockMatch = ADGUARD_BLOCK_PATTERN.matcher(trimmed);
                if (blockMatch.matches()) {
                    String dom = stripTrailingDots(blockMatch.group(1));
                    if (isValidDomain(dom)) {
                        blocked.add(dom);
                    }
                }
            }
        }

        if (plainDomainLines != null) {
            for (String raw : plainDomainLines) {
                if (raw == null) {
                    continue;
                }
                String trimmed = raw.trim().toLowerCase(Locale.ROOT);
                if (trimmed.isEmpty() || trimmed.charAt(0) == '#' || trimmed.charAt(0) == '!') {
                    continue;
                }
                if (trimmed.startsWith("*.")) {
                    trimmed = trimmed.substring(2);
                }
                String dom = stripTrailingDots(trimmed);
                if (DOMAIN_PATTERN.matcher(dom).matches() && isValidDomain(dom)) {
                    blocked.add(dom);
                }
            }
        }

        blocked.removeAll(allowed);

        List<String> pruned = new ArrayList<>(blocked.size());
        for (String dom : blocked) {
            if (!hasBlockedParent(blocked, dom)) {
                pruned.add(dom);
            }
        }
        Collections.sort(pruned);
        return pruned;
    }

    private static boolean hasBlockedParent(Set<String> blocked, String domain) {
        int idx = domain.indexOf('.');
        while (idx >= 0) {
            String parent = domain.substring(idx + 1);
            if (blocked.contains(parent)) {
                return true;
            }
            idx = domain.indexOf('.', idx + 1);
        }
        return false;
    }

    private static boolean isValidDomain(String dom) {
        return !dom.isEmpty() && dom.indexOf('.') >= 0 && !IPV4_PATTERN.matcher(dom).matches();
    }

    private static String stripTrailingDots(String domain) {
        String s = domain;
        while (s.endsWith(".")) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }

    private static List<String> downloadLines(String urlString) throws IOException {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlString);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "BloqueAds-Android/1.1");

            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new IOException("HTTP " + code + " al descargar " + urlString);
            }

            List<String> lines = new ArrayList<>();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    lines.add(line);
                }
            }
            return lines;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }
}
