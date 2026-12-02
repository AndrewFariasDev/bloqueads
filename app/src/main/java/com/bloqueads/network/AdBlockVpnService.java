package com.bloqueads.network;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.util.Log;

import com.bloqueads.BuildConfig;
import com.bloqueads.MainActivity;
import com.bloqueads.model.AdBlockFilter;
import com.bloqueads.model.UserPreferences;
import com.bloqueads.model.VpnState;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Local VpnService that captures IPv4 and IPv6 DNS traffic routed to virtual DNS servers
 * (10.0.0.1/32 and fd00:1::1/128), sinkholes blacklisted domains, and forwards allowed queries to 8.8.8.8.
 */
public class AdBlockVpnService extends VpnService {

    public static final String ACTION_START = "com.bloqueads.action.START_VPN";
    public static final String ACTION_STOP = "com.bloqueads.action.STOP_VPN";
    public static final String ACTION_RELOAD_RULES = "com.bloqueads.action.RELOAD_RULES";
    public static final String ACTION_RESTART = "com.bloqueads.action.RESTART_VPN";

    private static final String TAG = "BloqueAds";
    private static final String BLOCKLIST_ASSET = "blocklist.txt";
    private static final String VPN_ADDRESS_V4 = "10.0.0.2";
    private static final String VPN_DNS_SERVER_V4 = "10.0.0.1";
    private static final String VPN_ADDRESS_V6 = "fd00:1::2";
    private static final String VPN_DNS_SERVER_V6 = "fd00:1::1";
    private static final String[] BYPASS_DNS_IPS_V4 = {
            "8.8.8.8", "8.8.4.4",
            "1.1.1.1", "1.0.0.1",
            "9.9.9.9", "149.112.112.112",
            "208.67.222.222", "208.67.220.220",
            "94.140.14.14", "94.140.15.15",
            "223.5.5.5", "223.6.6.6",
            "119.29.29.29", "114.114.114.114",
            "45.90.28.0", "45.90.30.0",
            "76.76.2.0", "76.76.10.0",
            "185.228.168.168", "185.228.169.168",
            "194.242.2.2"
    };
    private static final String[] BYPASS_DNS_IPS_V6 = {
            "2001:4860:4860::8888", "2001:4860:4860::8844",
            "2606:4700:4700::1111", "2606:4700:4700::1001",
            "2620:fe::fe", "2620:fe::9",
            "2400:3200::1", "2400:3200:baba::1"
    };
    private static final int VPN_MTU = 1500;
    private static final int PACKET_BUFFER_SIZE = 32767;
    private static final int FORWARD_THREADS = 8;
    private static final int MAX_PENDING_FORWARDS = 128;

    private static final String NOTIFICATION_CHANNEL_ID = "bloqueads_vpn_channel";
    private static final int NOTIFICATION_ID = 1001;

    private final AtomicBoolean running = new AtomicBoolean(false);
    private final Object tunWriteLock = new Object();
    private final DnsUpstreamForwarder upstreamForwarder = new DnsUpstreamForwarder();

    private volatile AdBlockFilter adBlockFilter = new AdBlockFilter();

    private ParcelFileDescriptor vpnInterface;
    private FileOutputStream tunOut;
    private Thread readerThread;
    private ExecutorService forwardExecutor;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : ACTION_START;

        if (ACTION_STOP.equals(action)) {
            stopVpn();
            stopForegroundCompat();
            stopSelf();
            return START_NOT_STICKY;
        }

        if (ACTION_RELOAD_RULES.equals(action)) {
            if (running.get() && forwardExecutor != null && !forwardExecutor.isShutdown()) {
                forwardExecutor.execute(this::loadFullBlocklist);
            }
            return START_STICKY;
        }

        if (ACTION_RESTART.equals(action)) {
            startForegroundCompat();
            if (running.get()) {
                stopVpn();
            }
            startVpn();
            return START_STICKY;
        }

        startForegroundCompat();
        startVpn();
        return START_STICKY;
    }

    private void startForegroundCompat() {
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            );
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private void stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_REMOVE);
    }

    private Notification buildNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    NOTIFICATION_CHANNEL_ID,
                    "BloqueAds VPN",
                    NotificationManager.IMPORTANCE_LOW
            );
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }

        Intent launchIntent = new Intent(this, MainActivity.class);
        int pendingFlags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                ? PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
                : PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent contentIntent = PendingIntent.getActivity(this, 0, launchIntent, pendingFlags);

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, NOTIFICATION_CHANNEL_ID)
                : new Notification.Builder(this);

        return builder
                .setContentTitle("BloqueAds activo")
                .setContentText("Filtrando consultas DNS")
                .setSmallIcon(android.R.drawable.ic_lock_lock)
                .setContentIntent(contentIntent)
                .setOngoing(true)
                .build();
    }

    private synchronized void startVpn() {
        if (running.get()) {
            return;
        }

        VpnState.setStatus(VpnState.Status.STARTING);
        VpnState.resetCounters();

        Builder builder = new Builder()
                .setSession("BloqueAds DNS")
                .setMtu(VPN_MTU)
                .addAddress(VPN_ADDRESS_V4, 32)
                .addDnsServer(VPN_DNS_SERVER_V4)
                .addRoute(VPN_DNS_SERVER_V4, 32);

        for (String dnsIp : BYPASS_DNS_IPS_V4) {
            builder.addRoute(dnsIp, 32);
        }

        try {
            builder.addAddress(VPN_ADDRESS_V6, 128)
                    .addDnsServer(VPN_DNS_SERVER_V6)
                    .addRoute(VPN_DNS_SERVER_V6, 128);
            for (String dnsIpV6 : BYPASS_DNS_IPS_V6) {
                builder.addRoute(dnsIpV6, 128);
            }
        } catch (IllegalArgumentException ignored) {
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false);
        }

        try {
            builder.addDisallowedApplication(getPackageName());
        } catch (PackageManager.NameNotFoundException ignored) {
        }

        Set<String> excludedApps = UserPreferences.getExcludedApps(this);
        for (String excludedPkg : excludedApps) {
            try {
                builder.addDisallowedApplication(excludedPkg);
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }

        vpnInterface = builder.establish();
        if (vpnInterface == null) {
            VpnState.setStatus(VpnState.Status.STOPPED);
            stopForegroundCompat();
            stopSelf();
            return;
        }

        tunOut = new FileOutputStream(vpnInterface.getFileDescriptor());
        forwardExecutor = new ThreadPoolExecutor(
                FORWARD_THREADS,
                FORWARD_THREADS,
                0L,
                TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(MAX_PENDING_FORWARDS),
                new ThreadPoolExecutor.DiscardOldestPolicy()
        );
        running.set(true);
        VpnState.setStatus(VpnState.Status.RUNNING);

        readerThread = new Thread(this::runPacketLoop, "AdBlockVpnReaderThread");
        readerThread.start();
    }

    private void runPacketLoop() {
        loadFullBlocklist();

        byte[] buffer = new byte[PACKET_BUFFER_SIZE];
        ParcelFileDescriptor pfd = vpnInterface;
        if (pfd == null) {
            return;
        }

        FileInputStream tunIn = new FileInputStream(pfd.getFileDescriptor());
        try {
            while (running.get()) {
                int length = tunIn.read(buffer);
                if (length < 0) {
                    break;
                }
                if (length == 0) {
                    continue;
                }

                IpUdpPacket udpPacket = IpUdpPacket.parseDnsQuery(buffer, length);
                if (udpPacket == null) {
                    TcpResetPacket.TcpInfo tcpInfo = TcpResetPacket.parseTcpPacket(buffer, length);
                    if (tcpInfo != null) {
                        logDebug("BLOCKED_DOH_BYPASS: " + tcpInfo.destEndpoint);
                        writePacketToTun(TcpResetPacket.buildResetResponse(tcpInfo));
                    }
                    continue;
                }

                DnsPacket dnsQuery = DnsPacket.parseQuery(udpPacket.payload);
                if (dnsQuery == null) {
                    continue;
                }

                VpnState.incrementTotalQueries();
                AdBlockFilter filter = adBlockFilter;
                if (filter.isDohCanary(dnsQuery.domainName)) {
                    logDebug("DOH_CANARY NXDOMAIN: " + dnsQuery.domainName);
                    byte[] nxDomainDns = DnsPacket.buildNxDomainResponse(dnsQuery);
                    byte[] responsePacket = IpUdpPacket.buildResponse(udpPacket, nxDomainDns);
                    writePacketToTun(responsePacket);
                } else if (filter.isBlocked(dnsQuery.domainName)) {
                    logDebug("BLOCKED: " + dnsQuery.domainName);
                    byte[] sinkholeDns = DnsPacket.buildSinkholeResponse(dnsQuery);
                    byte[] responsePacket = IpUdpPacket.buildResponse(udpPacket, sinkholeDns);
                    writePacketToTun(responsePacket);
                    VpnState.recordBlockedDomain(dnsQuery.domainName);
                } else {
                    logDebug("ALLOW: " + dnsQuery.domainName);
                    forwardAsync(udpPacket, dnsQuery);
                }
            }
        } catch (IOException ignored) {
            // Expected when vpnInterface is closed on stop/revoke
        } finally {
            running.set(false);
            VpnState.setStatus(VpnState.Status.STOPPED);
        }
    }

    private void loadFullBlocklist() {
        Set<String> whitelist = UserPreferences.getWhitelist(this);
        File updatedFile = BlocklistUpdater.getUpdatedBlocklistFile(this);

        if (updatedFile.exists() && updatedFile.length() > 1024L) {
            try (InputStream stream = new FileInputStream(updatedFile)) {
                AdBlockFilter loaded = new AdBlockFilter(stream, whitelist);
                adBlockFilter = loaded;
                logDebug("Updated blocklist loaded: " + loaded.getBlockedCount() + " domains");
                return;
            } catch (IOException e) {
                logDebug("Failed reading updated blocklist, falling back to bundled asset", e);
            }
        }

        try (InputStream stream = getAssets().open(BLOCKLIST_ASSET)) {
            AdBlockFilter loaded = new AdBlockFilter(stream, whitelist);
            adBlockFilter = loaded;
            logDebug("Bundled blocklist loaded: " + loaded.getBlockedCount() + " domains");
        } catch (IOException e) {
            adBlockFilter.setWhitelistedDomains(whitelist);
            logDebug("Using built-in fallback blocklist", e);
        }
    }

    private void forwardAsync(final IpUdpPacket udpPacket, final DnsPacket dnsQuery) {
        ExecutorService executor = forwardExecutor;
        if (executor == null || executor.isShutdown() || !running.get()) {
            return;
        }

        executor.execute(() -> {
            if (!running.get()) {
                return;
            }
            byte[] upstreamDns = upstreamForwarder.forward(AdBlockVpnService.this, udpPacket.payload);
            if (upstreamDns == null || !running.get()) {
                return;
            }

            AdBlockFilter filter = adBlockFilter;
            List<String> cnameTargets = DnsPacket.extractCnameTargets(upstreamDns);
            for (String target : cnameTargets) {
                if (filter.isBlocked(target)) {
                    logDebug("CNAME_BLOCKED: " + dnsQuery.domainName + " -> " + target);
                    upstreamDns = DnsPacket.buildSinkholeResponse(dnsQuery);
                    VpnState.recordBlockedDomain(dnsQuery.domainName);
                    break;
                }
            }

            byte[] responsePacket = IpUdpPacket.buildResponse(udpPacket, upstreamDns);
            writePacketToTun(responsePacket);
        });
    }

    private static void logDebug(String message) {
        if (BuildConfig.DEBUG) {
            Log.d(TAG, message);
        }
    }

    private static void logDebug(String message, Throwable error) {
        if (BuildConfig.DEBUG) {
            Log.w(TAG, message, error);
        }
    }

    private void writePacketToTun(byte[] packet) {
        if (packet == null || !running.get()) {
            return;
        }
        synchronized (tunWriteLock) {
            if (tunOut == null || !running.get()) {
                return;
            }
            try {
                tunOut.write(packet);
            } catch (IOException ignored) {
            }
        }
    }

    private synchronized void stopVpn() {
        running.set(false);

        if (forwardExecutor != null) {
            forwardExecutor.shutdownNow();
            forwardExecutor = null;
        }

        synchronized (tunWriteLock) {
            tunOut = null;
        }

        if (vpnInterface != null) {
            try {
                vpnInterface.close();
            } catch (IOException ignored) {
            }
            vpnInterface = null;
        }

        if (readerThread != null) {
            readerThread.interrupt();
            readerThread = null;
        }

        VpnState.setStatus(VpnState.Status.STOPPED);
    }

    @Override
    public void onRevoke() {
        stopVpn();
        stopForegroundCompat();
        stopSelf();
        super.onRevoke();
    }

    @Override
    public void onDestroy() {
        stopVpn();
        super.onDestroy();
    }
}
