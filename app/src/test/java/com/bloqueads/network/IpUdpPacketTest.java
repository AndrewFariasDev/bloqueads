package com.bloqueads.network;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class IpUdpPacketTest {

    private static byte[] buildIpv4Packet(
            byte[] srcIp,
            byte[] dstIp,
            int protocol,
            int srcPort,
            int dstPort,
            byte[] payload
    ) {
        int udpLength = 8 + payload.length;
        int totalLength = 20 + udpLength;
        byte[] packet = new byte[totalLength];

        packet[0] = 0x45;
        packet[2] = (byte) ((totalLength >> 8) & 0xFF);
        packet[3] = (byte) (totalLength & 0xFF);
        packet[8] = 64;
        packet[9] = (byte) protocol;
        System.arraycopy(srcIp, 0, packet, 12, 4);
        System.arraycopy(dstIp, 0, packet, 16, 4);

        int ipChecksum = IpUdpPacket.calculateIpChecksum(packet, 0, 20);
        packet[10] = (byte) ((ipChecksum >> 8) & 0xFF);
        packet[11] = (byte) (ipChecksum & 0xFF);

        packet[20] = (byte) ((srcPort >> 8) & 0xFF);
        packet[21] = (byte) (srcPort & 0xFF);
        packet[22] = (byte) ((dstPort >> 8) & 0xFF);
        packet[23] = (byte) (dstPort & 0xFF);
        packet[24] = (byte) ((udpLength >> 8) & 0xFF);
        packet[25] = (byte) (udpLength & 0xFF);
        System.arraycopy(payload, 0, packet, 28, payload.length);

        return packet;
    }

    private static byte[] buildIpv6Packet(
            byte[] srcIp,
            byte[] dstIp,
            int nextHeader,
            int srcPort,
            int dstPort,
            byte[] payload
    ) {
        int udpLength = 8 + payload.length;
        int totalLength = 40 + udpLength;
        byte[] packet = new byte[totalLength];

        packet[0] = 0x60;
        packet[4] = (byte) ((udpLength >> 8) & 0xFF);
        packet[5] = (byte) (udpLength & 0xFF);
        packet[6] = (byte) nextHeader;
        packet[7] = 64;
        System.arraycopy(srcIp, 0, packet, 8, 16);
        System.arraycopy(dstIp, 0, packet, 24, 16);

        packet[40] = (byte) ((srcPort >> 8) & 0xFF);
        packet[41] = (byte) (srcPort & 0xFF);
        packet[42] = (byte) ((dstPort >> 8) & 0xFF);
        packet[43] = (byte) (dstPort & 0xFF);
        packet[44] = (byte) ((udpLength >> 8) & 0xFF);
        packet[45] = (byte) (udpLength & 0xFF);
        System.arraycopy(payload, 0, packet, 48, payload.length);

        return packet;
    }

    @Test
    public void testParseUdpDnsAndBuildResponse() {
        byte[] srcIp = new byte[]{10, 0, 0, 2};
        byte[] dstIp = new byte[]{10, 0, 0, 1};
        byte[] dnsQueryPayload = new byte[]{0x12, 0x34, 0x01, 0x00, 0x00, 0x01, 0, 0, 0, 0, 0, 0};

        byte[] raw = buildIpv4Packet(srcIp, dstIp, IpUdpPacket.PROTOCOL_UDP, 54321, 53, dnsQueryPayload);
        IpUdpPacket parsed = IpUdpPacket.parseDnsQuery(raw, raw.length);
        assertNotNull(parsed);
        assertEquals(4, parsed.ipVersion);
        assertArrayEquals(srcIp, parsed.sourceIp);
        assertArrayEquals(dstIp, parsed.destIp);
        assertEquals(54321, parsed.sourcePort);
        assertEquals(53, parsed.destPort);
        assertArrayEquals(dnsQueryPayload, parsed.payload);

        byte[] dnsResponsePayload = new byte[]{0x12, 0x34, (byte) 0x81, (byte) 0x80, 0x00, 0x01};
        byte[] responsePacket = IpUdpPacket.buildResponse(parsed, dnsResponsePayload);
        assertNotNull(responsePacket);
        assertEquals(20 + 8 + dnsResponsePayload.length, responsePacket.length);

        assertArrayEquals(dstIp, new byte[]{responsePacket[12], responsePacket[13], responsePacket[14], responsePacket[15]});
        assertArrayEquals(srcIp, new byte[]{responsePacket[16], responsePacket[17], responsePacket[18], responsePacket[19]});
        assertEquals(53, ((responsePacket[20] & 0xFF) << 8) | (responsePacket[21] & 0xFF));
        assertEquals(54321, ((responsePacket[22] & 0xFF) << 8) | (responsePacket[23] & 0xFF));

        assertEquals(0, IpUdpPacket.calculateIpChecksum(responsePacket, 0, 20));

        int udpLength = 8 + dnsResponsePayload.length;
        int verifyUdp = IpUdpPacket.calculateUdpChecksum(dstIp, srcIp, responsePacket, 20, udpLength);
        assertEquals(0xFFFF, verifyUdp);
    }

    @Test
    public void testParseIpv6UdpDnsAndBuildResponse() {
        byte[] srcIp = new byte[]{(byte) 0xfd, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2};
        byte[] dstIp = new byte[]{(byte) 0xfd, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1};
        byte[] dnsQueryPayload = new byte[]{0x56, 0x78, 0x01, 0x00, 0x00, 0x01, 0, 0, 0, 0, 0, 0};

        byte[] raw = buildIpv6Packet(srcIp, dstIp, IpUdpPacket.PROTOCOL_UDP, 49152, 53, dnsQueryPayload);
        IpUdpPacket parsed = IpUdpPacket.parseDnsQuery(raw, raw.length);
        assertNotNull(parsed);
        assertEquals(6, parsed.ipVersion);
        assertArrayEquals(srcIp, parsed.sourceIp);
        assertArrayEquals(dstIp, parsed.destIp);
        assertEquals(49152, parsed.sourcePort);
        assertEquals(53, parsed.destPort);
        assertArrayEquals(dnsQueryPayload, parsed.payload);

        byte[] dnsResponsePayload = new byte[]{0x56, 0x78, (byte) 0x81, (byte) 0x80, 0x00, 0x01};
        byte[] responsePacket = IpUdpPacket.buildResponse(parsed, dnsResponsePayload);
        assertNotNull(responsePacket);
        assertEquals(40 + 8 + dnsResponsePayload.length, responsePacket.length);
        assertEquals(6, (responsePacket[0] >> 4) & 0x0F);

        int udpLength = 8 + dnsResponsePayload.length;
        int verifyUdpV6 = IpUdpPacket.calculateUdpChecksumV6(dstIp, srcIp, responsePacket, 40, udpLength);
        assertEquals(0xFFFF, verifyUdpV6);
    }

    @Test
    public void testIgnoreTcpAndNonDnsPorts() {
        byte[] srcIp = new byte[]{10, 0, 0, 2};
        byte[] dstIp = new byte[]{10, 0, 0, 1};
        byte[] payload = new byte[]{1, 2, 3, 4};

        byte[] tcpPacket = buildIpv4Packet(srcIp, dstIp, 6, 50000, 443, payload);
        assertNull(IpUdpPacket.parseDnsQuery(tcpPacket, tcpPacket.length));

        byte[] udpNonDns = buildIpv4Packet(srcIp, dstIp, IpUdpPacket.PROTOCOL_UDP, 50000, 5353, payload);
        assertNull(IpUdpPacket.parseDnsQuery(udpNonDns, udpNonDns.length));

        byte[] srcV6 = new byte[16];
        byte[] dstV6 = new byte[16];
        byte[] tcpV6 = buildIpv6Packet(srcV6, dstV6, 6, 50000, 443, payload);
        assertNull(IpUdpPacket.parseDnsQuery(tcpV6, tcpV6.length));
    }
}
