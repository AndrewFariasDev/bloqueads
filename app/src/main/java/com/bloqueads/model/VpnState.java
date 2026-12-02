package com.bloqueads.model;

import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Thread-safe observable state holder for the VPN lifecycle and live DNS counters.
 */
public final class VpnState {

    public enum Status {
        STOPPED,
        STARTING,
        RUNNING
    }

    public interface Listener {
        void onStateChanged(Status status, long totalQueries, long blockedQueries, String lastBlockedDomain);
    }

    private static volatile Status currentStatus = Status.STOPPED;
    private static final AtomicLong totalQueriesCount = new AtomicLong(0L);
    private static final AtomicLong blockedQueriesCount = new AtomicLong(0L);
    private static volatile String lastBlockedDomain = null;
    private static final CopyOnWriteArraySet<Listener> listeners = new CopyOnWriteArraySet<>();

    private VpnState() {
    }

    public static Status getStatus() {
        return currentStatus;
    }

    public static void setStatus(Status status) {
        if (status == null) {
            return;
        }
        currentStatus = status;
        notifyListeners();
    }

    public static long incrementTotalQueries() {
        long count = totalQueriesCount.incrementAndGet();
        notifyListeners();
        return count;
    }

    public static long recordBlockedDomain(String domain) {
        lastBlockedDomain = domain;
        long count = blockedQueriesCount.incrementAndGet();
        notifyListeners();
        return count;
    }

    public static void resetCounters() {
        totalQueriesCount.set(0L);
        blockedQueriesCount.set(0L);
        lastBlockedDomain = null;
        notifyListeners();
    }

    public static long getTotalQueriesCount() {
        return totalQueriesCount.get();
    }

    public static long getBlockedCount() {
        return blockedQueriesCount.get();
    }

    public static String getLastBlockedDomain() {
        return lastBlockedDomain;
    }

    public static void addListener(Listener listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    public static void removeListener(Listener listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }

    private static void notifyListeners() {
        Status status = currentStatus;
        long total = totalQueriesCount.get();
        long blocked = blockedQueriesCount.get();
        String lastBlocked = lastBlockedDomain;
        for (Listener listener : listeners) {
            listener.onStateChanged(status, total, blocked, lastBlocked);
        }
    }
}
