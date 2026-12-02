package com.bloqueads.network;

import android.net.VpnService;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.Arrays;

/**
 * Forwards allowed DNS queries to upstream public resolvers (8.8.8.8 with failover to 1.1.1.1)
 * over a protected UDP socket.
 */
public final class DnsUpstreamForwarder {

    public static final String PRIMARY_UPSTREAM_DNS = "8.8.8.8";
    public static final String SECONDARY_UPSTREAM_DNS = "1.1.1.1";
    public static final String UPSTREAM_DNS = PRIMARY_UPSTREAM_DNS;
    public static final int UPSTREAM_PORT = 53;
    private static final int TIMEOUT_MS = 2000;
    private static final int MAX_DNS_RESPONSE_SIZE = 4096;

    /**
     * Sends the raw DNS query to the primary upstream resolver, failing over to the secondary
     * resolver on timeout or I/O error. Returns null if socket protection fails or both fail.
     */
    public byte[] forward(VpnService vpnService, byte[] dnsQuery) {
        if (vpnService == null || dnsQuery == null || dnsQuery.length == 0) {
            return null;
        }

        byte[] response = sendQuery(vpnService, dnsQuery, PRIMARY_UPSTREAM_DNS);
        if (response != null) {
            return response;
        }
        return sendQuery(vpnService, dnsQuery, SECONDARY_UPSTREAM_DNS);
    }

    private static byte[] sendQuery(VpnService vpnService, byte[] dnsQuery, String resolverHost) {
        try (DatagramSocket socket = new DatagramSocket()) {
            if (!vpnService.protect(socket)) {
                return null;
            }
            socket.setSoTimeout(TIMEOUT_MS);

            InetAddress upstreamAddress = InetAddress.getByName(resolverHost);
            DatagramPacket outPacket = new DatagramPacket(
                    dnsQuery,
                    dnsQuery.length,
                    upstreamAddress,
                    UPSTREAM_PORT
            );
            socket.send(outPacket);

            byte[] responseBuffer = new byte[MAX_DNS_RESPONSE_SIZE];
            DatagramPacket inPacket = new DatagramPacket(responseBuffer, responseBuffer.length);
            socket.receive(inPacket);

            return Arrays.copyOf(responseBuffer, inPacket.getLength());
        } catch (IOException ignored) {
            return null;
        }
    }
}
