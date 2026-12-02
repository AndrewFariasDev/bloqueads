package com.bloqueads.network;

import java.util.Arrays;

/**
 * Minimal RFC 791 (IPv4), RFC 8200 (IPv6), and RFC 768 (UDP) parser and response
 * packet builder specialized for UDP port 53 DNS traffic.
 */
public final class IpUdpPacket {

    public static final int PROTOCOL_UDP = 17;
    public static final int DNS_PORT = 53;
    private static final int MIN_IPV4_HEADER_LENGTH = 20;
    private static final int IPV6_HEADER_LENGTH = 40;
    private static final int UDP_HEADER_LENGTH = 8;

    public final int ipVersion;
    public final byte[] sourceIp;
    public final byte[] destIp;
    public final int sourcePort;
    public final int destPort;
    public final byte[] payload;

    private IpUdpPacket(
            int ipVersion,
            byte[] sourceIp,
            byte[] destIp,
            int sourcePort,
            int destPort,
            byte[] payload
    ) {
        this.ipVersion = ipVersion;
        this.sourceIp = sourceIp;
        this.destIp = destIp;
        this.sourcePort = sourcePort;
        this.destPort = destPort;
        this.payload = payload;
    }

    /**
     * Parses an IPv4 or IPv6 packet carrying a UDP datagram destined for port 53.
     * Returns null for non-IPv4/IPv6, non-UDP, non-port-53, or malformed/truncated packets.
     */
    public static IpUdpPacket parseDnsQuery(byte[] raw, int length) {
        if (raw == null || length < 1 || length > raw.length) {
            return null;
        }

        int version = (raw[0] >> 4) & 0x0F;
        if (version == 4) {
            return parseIpv4DnsQuery(raw, length);
        }
        if (version == 6) {
            return parseIpv6DnsQuery(raw, length);
        }
        return null;
    }

    private static IpUdpPacket parseIpv4DnsQuery(byte[] raw, int length) {
        if (length < MIN_IPV4_HEADER_LENGTH + UDP_HEADER_LENGTH) {
            return null;
        }

        int ihl = (raw[0] & 0x0F) * 4;
        if (ihl < MIN_IPV4_HEADER_LENGTH || length < ihl + UDP_HEADER_LENGTH) {
            return null;
        }

        int totalLength = ((raw[2] & 0xFF) << 8) | (raw[3] & 0xFF);
        if (totalLength < ihl + UDP_HEADER_LENGTH || totalLength > length) {
            return null;
        }

        int protocol = raw[9] & 0xFF;
        if (protocol != PROTOCOL_UDP) {
            return null;
        }

        int sourcePort = ((raw[ihl] & 0xFF) << 8) | (raw[ihl + 1] & 0xFF);
        int destPort = ((raw[ihl + 2] & 0xFF) << 8) | (raw[ihl + 3] & 0xFF);
        if (destPort != DNS_PORT) {
            return null;
        }

        int udpLength = ((raw[ihl + 4] & 0xFF) << 8) | (raw[ihl + 5] & 0xFF);
        if (udpLength < UDP_HEADER_LENGTH || ihl + udpLength > totalLength) {
            return null;
        }

        byte[] sourceIp = Arrays.copyOfRange(raw, 12, 16);
        byte[] destIp = Arrays.copyOfRange(raw, 16, 20);
        byte[] payload = Arrays.copyOfRange(raw, ihl + UDP_HEADER_LENGTH, ihl + udpLength);

        return new IpUdpPacket(4, sourceIp, destIp, sourcePort, destPort, payload);
    }

    private static IpUdpPacket parseIpv6DnsQuery(byte[] raw, int length) {
        if (length < IPV6_HEADER_LENGTH + UDP_HEADER_LENGTH) {
            return null;
        }

        int payloadLength = ((raw[4] & 0xFF) << 8) | (raw[5] & 0xFF);
        if (payloadLength < UDP_HEADER_LENGTH || IPV6_HEADER_LENGTH + payloadLength > length) {
            return null;
        }

        int nextHeader = raw[6] & 0xFF;
        if (nextHeader != PROTOCOL_UDP) {
            return null;
        }

        int udpOffset = IPV6_HEADER_LENGTH;
        int sourcePort = ((raw[udpOffset] & 0xFF) << 8) | (raw[udpOffset + 1] & 0xFF);
        int destPort = ((raw[udpOffset + 2] & 0xFF) << 8) | (raw[udpOffset + 3] & 0xFF);
        if (destPort != DNS_PORT) {
            return null;
        }

        int udpLength = ((raw[udpOffset + 4] & 0xFF) << 8) | (raw[udpOffset + 5] & 0xFF);
        if (udpLength < UDP_HEADER_LENGTH || udpLength > payloadLength) {
            return null;
        }

        byte[] sourceIp = Arrays.copyOfRange(raw, 8, 24);
        byte[] destIp = Arrays.copyOfRange(raw, 24, 40);
        byte[] payload = Arrays.copyOfRange(raw, udpOffset + UDP_HEADER_LENGTH, udpOffset + udpLength);

        return new IpUdpPacket(6, sourceIp, destIp, sourcePort, destPort, payload);
    }

    /**
     * Builds a complete IPv4 or IPv6 + UDP response packet with swapped endpoints and valid checksums.
     */
    public static byte[] buildResponse(IpUdpPacket request, byte[] dnsResponsePayload) {
        if (request == null || dnsResponsePayload == null) {
            return null;
        }
        if (request.ipVersion == 6) {
            return buildIpv6Response(request, dnsResponsePayload);
        }
        if (request.ipVersion == 4) {
            return buildIpv4Response(request, dnsResponsePayload);
        }
        return null;
    }

    private static byte[] buildIpv4Response(IpUdpPacket request, byte[] dnsResponsePayload) {
        int udpLength = UDP_HEADER_LENGTH + dnsResponsePayload.length;
        int totalLength = MIN_IPV4_HEADER_LENGTH + udpLength;
        byte[] packet = new byte[totalLength];

        // IPv4 header (20 bytes)
        packet[0] = 0x45; // Version 4, IHL 5 (20 bytes)
        packet[1] = 0x00; // DSCP / ECN
        packet[2] = (byte) ((totalLength >> 8) & 0xFF);
        packet[3] = (byte) (totalLength & 0xFF);
        packet[4] = 0x00; // Identification
        packet[5] = 0x00;
        packet[6] = 0x40; // Don't Fragment flag
        packet[7] = 0x00; // Fragment offset
        packet[8] = 64;   // TTL
        packet[9] = (byte) PROTOCOL_UDP;
        packet[10] = 0x00; // Header checksum placeholder
        packet[11] = 0x00;

        // Swap source and destination IPs
        System.arraycopy(request.destIp, 0, packet, 12, 4);
        System.arraycopy(request.sourceIp, 0, packet, 16, 4);

        int ipChecksum = calculateIpChecksum(packet, 0, MIN_IPV4_HEADER_LENGTH);
        packet[10] = (byte) ((ipChecksum >> 8) & 0xFF);
        packet[11] = (byte) (ipChecksum & 0xFF);

        // UDP header (8 bytes) with swapped ports
        int udpOffset = MIN_IPV4_HEADER_LENGTH;
        writeUdpHeaderAndPayload(packet, udpOffset, request.destPort, request.sourcePort, udpLength, dnsResponsePayload);

        int udpChecksum = calculateUdpChecksum(
                request.destIp,
                request.sourceIp,
                packet,
                udpOffset,
                udpLength
        );
        packet[udpOffset + 6] = (byte) ((udpChecksum >> 8) & 0xFF);
        packet[udpOffset + 7] = (byte) (udpChecksum & 0xFF);

        return packet;
    }

    private static byte[] buildIpv6Response(IpUdpPacket request, byte[] dnsResponsePayload) {
        int udpLength = UDP_HEADER_LENGTH + dnsResponsePayload.length;
        int totalLength = IPV6_HEADER_LENGTH + udpLength;
        byte[] packet = new byte[totalLength];

        // IPv6 header (40 bytes)
        packet[0] = 0x60; // Version 6, Traffic Class 0
        packet[1] = 0x00;
        packet[2] = 0x00;
        packet[3] = 0x00;
        packet[4] = (byte) ((udpLength >> 8) & 0xFF);
        packet[5] = (byte) (udpLength & 0xFF);
        packet[6] = (byte) PROTOCOL_UDP; // Next Header = UDP
        packet[7] = 64;                  // Hop Limit

        // Swap source and destination 16-byte IPs
        System.arraycopy(request.destIp, 0, packet, 8, 16);
        System.arraycopy(request.sourceIp, 0, packet, 24, 16);

        int udpOffset = IPV6_HEADER_LENGTH;
        writeUdpHeaderAndPayload(packet, udpOffset, request.destPort, request.sourcePort, udpLength, dnsResponsePayload);

        int udpChecksum = calculateUdpChecksumV6(
                request.destIp,
                request.sourceIp,
                packet,
                udpOffset,
                udpLength
        );
        packet[udpOffset + 6] = (byte) ((udpChecksum >> 8) & 0xFF);
        packet[udpOffset + 7] = (byte) (udpChecksum & 0xFF);

        return packet;
    }

    private static void writeUdpHeaderAndPayload(
            byte[] packet,
            int udpOffset,
            int srcPort,
            int dstPort,
            int udpLength,
            byte[] payload
    ) {
        packet[udpOffset] = (byte) ((srcPort >> 8) & 0xFF);
        packet[udpOffset + 1] = (byte) (srcPort & 0xFF);
        packet[udpOffset + 2] = (byte) ((dstPort >> 8) & 0xFF);
        packet[udpOffset + 3] = (byte) (dstPort & 0xFF);
        packet[udpOffset + 4] = (byte) ((udpLength >> 8) & 0xFF);
        packet[udpOffset + 5] = (byte) (udpLength & 0xFF);
        packet[udpOffset + 6] = 0x00;
        packet[udpOffset + 7] = 0x00;
        System.arraycopy(payload, 0, packet, udpOffset + UDP_HEADER_LENGTH, payload.length);
    }

    public static int calculateIpChecksum(byte[] buf, int offset, int length) {
        long sum = 0;
        int i = offset;
        int end = offset + length;
        while (i + 1 < end) {
            sum += ((buf[i] & 0xFF) << 8) | (buf[i + 1] & 0xFF);
            i += 2;
        }
        if (i < end) {
            sum += (buf[i] & 0xFF) << 8;
        }
        while ((sum >> 16) != 0) {
            sum = (sum & 0xFFFF) + (sum >> 16);
        }
        return (int) (~sum & 0xFFFF);
    }

    public static int calculateUdpChecksum(byte[] srcIp, byte[] dstIp, byte[] packet, int udpOffset, int udpLength) {
        long sum = 0;

        // IPv4 pseudo-header
        sum += ((srcIp[0] & 0xFF) << 8) | (srcIp[1] & 0xFF);
        sum += ((srcIp[2] & 0xFF) << 8) | (srcIp[3] & 0xFF);
        sum += ((dstIp[0] & 0xFF) << 8) | (dstIp[1] & 0xFF);
        sum += ((dstIp[2] & 0xFF) << 8) | (dstIp[3] & 0xFF);
        sum += PROTOCOL_UDP;
        sum += udpLength;

        return finishUdpChecksum(sum, packet, udpOffset, udpLength);
    }

    public static int calculateUdpChecksumV6(byte[] srcIp, byte[] dstIp, byte[] packet, int udpOffset, int udpLength) {
        long sum = 0;

        // RFC 8200 IPv6 pseudo-header: 16-byte src + 16-byte dst + 32-bit length + next header
        for (int i = 0; i < 16; i += 2) {
            sum += ((srcIp[i] & 0xFF) << 8) | (srcIp[i + 1] & 0xFF);
        }
        for (int i = 0; i < 16; i += 2) {
            sum += ((dstIp[i] & 0xFF) << 8) | (dstIp[i + 1] & 0xFF);
        }
        sum += (udpLength >>> 16) & 0xFFFF;
        sum += udpLength & 0xFFFF;
        sum += PROTOCOL_UDP;

        return finishUdpChecksum(sum, packet, udpOffset, udpLength);
    }

    private static int finishUdpChecksum(long sum, byte[] packet, int udpOffset, int udpLength) {
        int i = udpOffset;
        int end = udpOffset + udpLength;
        while (i + 1 < end) {
            sum += ((packet[i] & 0xFF) << 8) | (packet[i + 1] & 0xFF);
            i += 2;
        }
        if (i < end) {
            sum += (packet[i] & 0xFF) << 8;
        }

        while ((sum >> 16) != 0) {
            sum = (sum & 0xFFFF) + (sum >> 16);
        }

        int checksum = (int) (~sum & 0xFFFF);
        return checksum == 0 ? 0xFFFF : checksum;
    }
}
