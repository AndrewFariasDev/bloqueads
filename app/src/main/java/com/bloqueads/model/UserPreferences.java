package com.bloqueads.model;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Persistent preferences for auto-start, domain whitelist, excluded apps, and filter updates.
 */
public final class UserPreferences {

    private static final String PREFS_NAME = "bloqueads_prefs";
    private static final String KEY_AUTO_START = "auto_start_on_boot";
    private static final String KEY_WHITELIST = "whitelist_domains";
    private static final String KEY_EXCLUDED_APPS = "excluded_apps";
    private static final String KEY_LAST_LIST_UPDATE = "last_list_update_ms";
    private static final String KEY_NOTIFICATIONS_ASKED = "notifications_asked";

    private UserPreferences() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isAutoStartEnabled(Context context) {
        return prefs(context).getBoolean(KEY_AUTO_START, false);
    }

    public static void setAutoStartEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_AUTO_START, enabled).apply();
    }

    public static boolean wasNotificationsAsked(Context context) {
        return prefs(context).getBoolean(KEY_NOTIFICATIONS_ASKED, false);
    }

    public static void markNotificationsAsked(Context context) {
        prefs(context).edit().putBoolean(KEY_NOTIFICATIONS_ASKED, true).apply();
    }

    public static Set<String> getWhitelist(Context context) {
        Set<String> stored = prefs(context).getStringSet(KEY_WHITELIST, Collections.emptySet());
        return stored == null ? new HashSet<>() : new HashSet<>(stored);
    }

    public static boolean addWhitelistDomain(Context context, String domain) {
        String normalized = normalizeDomain(domain);
        if (normalized == null || normalized.isEmpty()) {
            return false;
        }
        Set<String> updated = getWhitelist(context);
        boolean added = updated.add(normalized);
        if (added) {
            prefs(context).edit().putStringSet(KEY_WHITELIST, updated).apply();
        }
        return added;
    }

    public static boolean removeWhitelistDomain(Context context, String domain) {
        String normalized = normalizeDomain(domain);
        if (normalized == null || normalized.isEmpty()) {
            return false;
        }
        Set<String> updated = getWhitelist(context);
        boolean removed = updated.remove(normalized);
        if (removed) {
            prefs(context).edit().putStringSet(KEY_WHITELIST, updated).apply();
        }
        return removed;
    }

    public static Set<String> getExcludedApps(Context context) {
        Set<String> stored = prefs(context).getStringSet(KEY_EXCLUDED_APPS, Collections.emptySet());
        return stored == null ? new HashSet<>() : new HashSet<>(stored);
    }

    public static void setExcludedApps(Context context, Set<String> packages) {
        Set<String> copy = packages == null ? new HashSet<>() : new HashSet<>(packages);
        prefs(context).edit().putStringSet(KEY_EXCLUDED_APPS, copy).apply();
    }

    public static long getLastListUpdate(Context context) {
        return prefs(context).getLong(KEY_LAST_LIST_UPDATE, 0L);
    }

    public static void setLastListUpdate(Context context, long timestampMs) {
        prefs(context).edit().putLong(KEY_LAST_LIST_UPDATE, timestampMs).apply();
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
