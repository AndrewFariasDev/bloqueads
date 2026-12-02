package com.bloqueads.network;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;

/**
 * Minimal RFC 793 / RFC 8200 TCP packet parser and RST generator used exclusively
 * to reject direct-IP DoH/DoT bypass attempts (e.g. 8.8.8.8:443 or 8.8.8.8:853).
 */
public final class TcpResetPacket {

    public static final int PROTOCOL_TCP = 6;
    private static final int MIN_IPV4_HEADER_LENGTH = 20;
    private static final int IPV6_HEADER_LENGTH = 40;
    private static final int MIN_TCP_HEADER_LENGTH = 20;

    private static final int FLAG_RST = 0x04;
    private static final int FLAG_SYN = 0x02;
    private static final int FLAG_RST_ACK = 0x14;

    private TcpResetPacket() {
    }

    public static final class TcpInfo {
        public final int ipVersion;
        public final byte[] sourceIp;
        public final byte[] destIp;
        public final int sourcePort;
        public final int destPort;
        public final long seqNum;
        public final long ackNum;
        public final int flags;
        public final String destEndpoint;

        private TcpInfo(
                int ipVersion,
                byte[] sourceIp,
                byte[] destIp,
                int sourcePort,
                int destPort,
                long seqNum,
                long ackNum,
                int flags
        ) {
            this.ipVersion = ipVersion;
            this.sourceIp = sourceIp;
            this.destIp = destIp;
            this.sourcePort = sourcePort;
            this.destPort = destPort;
            this.seqNum = seqNum;
            this.ackNum = ackNum;
            this.flags = flags;
            this.destEndpoint = formatAddress(destIp) + ":" + destPort;
        }
    }

    /**
     * Parses an IPv4 or IPv6 TCP packet. Returns null if not TCP, truncated,
     * or if the RST flag is already set.
     */
    public static TcpInfo parseTcpPacket(byte[] raw, int length) {
        if (raw == null || length < 1 || length > raw.length) {
            return null;
        }

        int version = (raw[0] >> 4) & 0x0F;
        if (version == 4) {
            return parseIpv4Tcp(raw, length);
        }
        if (version == 6) {
            return parseIpv6Tcp(raw, length);
        }
        return null;
    }

    private static TcpInfo parseIpv4Tcp(byte[] raw, int length) {
        if (length < MIN_IPV4_HEADER_LENGTH + MIN_TCP_HEADER_LENGTH) {
            return null;
        }

        int ihl = (raw[0] & 0x0F) * 4;
        if (ihl < MIN_IPV4_HEADER_LENGTH || length < ihl + MIN_TCP_HEADER_LENGTH) {
            return null;
        }

        int totalLength = ((raw[2] & 0xFF) << 8) | (raw[3] & 0xFF);
        if (totalLength < ihl + MIN_TCP_HEADER_LENGTH || totalLength > length) {
            return null;
        }

        if ((raw[9] & 0xFF) != PROTOCOL_TCP) {
            return null;
        }

        return extractTcpHeader(4, Arrays.copyOfRange(raw, 12, 16), Arrays.copyOfRange(raw, 16, 20), raw, ihl);
    }

    private static TcpInfo parseIpv6Tcp(byte[] raw, int length) {
        if (length < IPV6_HEADER_LENGTH + MIN_TCP_HEADER_LENGTH) {
            return null;
        }

        int payloadLength = ((raw[4] & 0xFF) << 8) | (raw[5] & 0xFF);
        if (payloadLength < MIN_TCP_HEADER_LENGTH || IPV6_HEADER_LENGTH + payloadLength > length) {
            return null;
        }

        if ((raw[6] & 0xFF) != PROTOCOL_TCP) {
            return null;
        }

        return extractTcpHeader(
                6,
                Arrays.copyOfRange(raw, 8, 24),
                Arrays.copyOfRange(raw, 24, 40),
                raw,
                IPV6_HEADER_LENGTH
        );
    }

    private static TcpInfo extractTcpHeader(
            int ipVersion,
            byte[] sourceIp,
            byte[] destIp,
            byte[] raw,
            int tcpOffset
    ) {
        int flags = raw[tcpOffset + 13] & 0xFF;
        if ((flags & FLAG_RST) != 0) {
            return null;
        }

        int sourcePort = ((raw[tcpOffset] & 0xFF) << 8) | (raw[tcpOffset + 1] & 0xFF);
        int destPort = ((raw[tcpOffset + 2] & 0xFF) << 8) | (raw[tcpOffset + 3] & 0xFF);
        long seqNum = readUint32(raw, tcpOffset + 4);
        long ackNum = readUint32(raw, tcpOffset + 8);

        return new TcpInfo(ipVersion, sourceIp, destIp, sourcePort, destPort, seqNum, ackNum, flags);
    }

    /**
     * Builds an IPv4 or IPv6 TCP RST (or RST+ACK for SYN) response packet with valid checksums.
     */
    public static byte[] buildResetResponse(TcpInfo req) {
        if (req == null) {
            return null;
        }
        if (req.ipVersion == 4) {
            return buildIpv4Reset(req);
        }
        if (req.ipVersion == 6) {
            return buildIpv6Reset(req);
        }
        return null;
    }

    private static byte[] buildIpv4Reset(TcpInfo req) {
        int totalLength = MIN_IPV4_HEADER_LENGTH + MIN_TCP_HEADER_LENGTH;
        byte[] packet = new byte[totalLength];

        packet[0] = 0x45;
        packet[2] = (byte) ((totalLength >> 8) & 0xFF);
        packet[3] = (byte) (totalLength & 0xFF);
        packet[6] = 0x40;
        packet[8] = 64;
        packet[9] = (byte) PROTOCOL_TCP;

        System.arraycopy(req.destIp, 0, packet, 12, 4);
        System.arraycopy(req.sourceIp, 0, packet, 16, 4);

        int ipChecksum = IpUdpPacket.calculateIpChecksum(packet, 0, MIN_IPV4_HEADER_LENGTH);
        packet[10] = (byte) ((ipChecksum >> 8) & 0xFF);
        packet[11] = (byte) (ipChecksum & 0xFF);

        int tcpOffset = MIN_IPV4_HEADER_LENGTH;
        writeTcpResetHeader(packet, tcpOffset, req);

        int tcpChecksum = calculateTcpChecksumV4(req.destIp, req.sourceIp, packet, tcpOffset, MIN_TCP_HEADER_LENGTH);
        packet[tcpOffset + 16] = (byte) ((tcpChecksum >> 8) & 0xFF);
        packet[tcpOffset + 17] = (byte) (tcpChecksum & 0xFF);

        return packet;
    }

    private static byte[] buildIpv6Reset(TcpInfo req) {
        int totalLength = IPV6_HEADER_LENGTH + MIN_TCP_HEADER_LENGTH;
        byte[] packet = new byte[totalLength];

        packet[0] = 0x60;
        packet[4] = (byte) ((MIN_TCP_HEADER_LENGTH >> 8) & 0xFF);
        packet[5] = (byte) (MIN_TCP_HEADER_LENGTH & 0xFF);
        packet[6] = (byte) PROTOCOL_TCP;
        packet[7] = 64;

        System.arraycopy(req.destIp, 0, packet, 8, 16);
        System.arraycopy(req.sourceIp, 0, packet, 24, 16);

        int tcpOffset = IPV6_HEADER_LENGTH;
        writeTcpResetHeader(packet, tcpOffset, req);

        int tcpChecksum = calculateTcpChecksumV6(req.destIp, req.sourceIp, packet, tcpOffset, MIN_TCP_HEADER_LENGTH);
        packet[tcpOffset + 16] = (byte) ((tcpChecksum >> 8) & 0xFF);
        packet[tcpOffset + 17] = (byte) (tcpChecksum & 0xFF);

        return packet;
    }

    private static void writeTcpResetHeader(byte[] packet, int tcpOffset, TcpInfo req) {
        packet[tcpOffset] = (byte) ((req.destPort >> 8) & 0xFF);
        packet[tcpOffset + 1] = (byte) (req.destPort & 0xFF);
        packet[tcpOffset + 2] = (byte) ((req.sourcePort >> 8) & 0xFF);
        packet[tcpOffset + 3] = (byte) (req.sourcePort & 0xFF);

        long seq;
        long ack;
        int flags;
        if ((req.flags & FLAG_SYN) != 0) {
            seq = 0L;
            ack = (req.seqNum + 1L) & 0xFFFFFFFFL;
            flags = FLAG_RST_ACK;
        } else {
            seq = req.ackNum;
            ack = 0L;
            flags = FLAG_RST;
        }

        writeUint32(packet, tcpOffset + 4, seq);
        writeUint32(packet, tcpOffset + 8, ack);

        packet[tcpOffset + 12] = 0x50; // Data offset = 5 (20 bytes)
        packet[tcpOffset + 13] = (byte) flags;
    }

    public static int calculateTcpChecksumV4(byte[] srcIp, byte[] dstIp, byte[] packet, int tcpOffset, int tcpLength) {
        long sum = 0;
        sum += ((srcIp[0] & 0xFF) << 8) | (srcIp[1] & 0xFF);
        sum += ((srcIp[2] & 0xFF) << 8) | (srcIp[3] & 0xFF);
        sum += ((dstIp[0] & 0xFF) << 8) | (dstIp[1] & 0xFF);
        sum += ((dstIp[2] & 0xFF) << 8) | (dstIp[3] & 0xFF);
        sum += PROTOCOL_TCP;
        sum += tcpLength;
        return finishChecksum(sum, packet, tcpOffset, tcpLength);
    }

    public static int calculateTcpChecksumV6(byte[] srcIp, byte[] dstIp, byte[] packet, int tcpOffset, int tcpLength) {
        long sum = 0;
        for (int i = 0; i < 16; i += 2) {
            sum += ((srcIp[i] & 0xFF) << 8) | (srcIp[i + 1] & 0xFF);
        }
        for (int i = 0; i < 16; i += 2) {
            sum += ((dstIp[i] & 0xFF) << 8) | (dstIp[i + 1] & 0xFF);
        }
        sum += (tcpLength >>> 16) & 0xFFFF;
        sum += tcpLength & 0xFFFF;
        sum += PROTOCOL_TCP;
        return finishChecksum(sum, packet, tcpOffset, tcpLength);
    }

    private static int finishChecksum(long sum, byte[] packet, int offset, int length) {
        int i = offset;
        int end = offset + length;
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
        return (int) (~sum & 0xFFFF);
    }

    private static long readUint32(byte[] data, int offset) {
        return ((data[offset] & 0xFFL) << 24)
                | ((data[offset + 1] & 0xFFL) << 16)
                | ((data[offset + 2] & 0xFFL) << 8)
                | (data[offset + 3] & 0xFFL);
    }

    private static void writeUint32(byte[] data, int offset, long value) {
        data[offset] = (byte) ((value >>> 24) & 0xFF);
        data[offset + 1] = (byte) ((value >>> 16) & 0xFF);
        data[offset + 2] = (byte) ((value >>> 8) & 0xFF);
        data[offset + 3] = (byte) (value & 0xFF);
    }

    private static String formatAddress(byte[] ip) {
        try {
            return InetAddress.getByAddress(ip).getHostAddress();
        } catch (UnknownHostException e) {
            return "unknown";
        }
    }
}
