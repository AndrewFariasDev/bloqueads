package com.bloqueads.network;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class TcpResetPacketTest {

    private static byte[] buildIpv4TcpSyn(byte[] srcIp, byte[] dstIp, int srcPort, int dstPort, long seq, int flags) {
        byte[] packet = new byte[40];
        packet[0] = 0x45;
        packet[2] = 0x00;
        packet[3] = 40;
        packet[8] = 64;
        packet[9] = (byte) TcpResetPacket.PROTOCOL_TCP;
        System.arraycopy(srcIp, 0, packet, 12, 4);
        System.arraycopy(dstIp, 0, packet, 16, 4);

        packet[20] = (byte) ((srcPort >> 8) & 0xFF);
        packet[21] = (byte) (srcPort & 0xFF);
        packet[22] = (byte) ((dstPort >> 8) & 0xFF);
        packet[23] = (byte) (dstPort & 0xFF);
        packet[24] = (byte) ((seq >>> 24) & 0xFF);
        packet[25] = (byte) ((seq >>> 16) & 0xFF);
        packet[26] = (byte) ((seq >>> 8) & 0xFF);
        packet[27] = (byte) (seq & 0xFF);
        packet[32] = 0x50;
        packet[33] = (byte) flags;
        return packet;
    }

    private static byte[] buildIpv6TcpSyn(byte[] srcIp, byte[] dstIp, int srcPort, int dstPort, long seq, int flags) {
        byte[] packet = new byte[60];
        packet[0] = 0x60;
        packet[4] = 0x00;
        packet[5] = 20;
        packet[6] = (byte) TcpResetPacket.PROTOCOL_TCP;
        packet[7] = 64;
        System.arraycopy(srcIp, 0, packet, 8, 16);
        System.arraycopy(dstIp, 0, packet, 24, 16);

        packet[40] = (byte) ((srcPort >> 8) & 0xFF);
        packet[41] = (byte) (srcPort & 0xFF);
        packet[42] = (byte) ((dstPort >> 8) & 0xFF);
        packet[43] = (byte) (dstPort & 0xFF);
        packet[44] = (byte) ((seq >>> 24) & 0xFF);
        packet[45] = (byte) ((seq >>> 16) & 0xFF);
        packet[46] = (byte) ((seq >>> 8) & 0xFF);
        packet[47] = (byte) (seq & 0xFF);
        packet[52] = 0x50;
        packet[53] = (byte) flags;
        return packet;
    }

    @Test
    public void testIpv4TcpSynResetResponse() {
        byte[] srcIp = new byte[]{10, 0, 0, 2};
        byte[] dstIp = new byte[]{8, 8, 8, 8};
        byte[] syn = buildIpv4TcpSyn(srcIp, dstIp, 51234, 443, 1000L, 0x02);

        TcpResetPacket.TcpInfo info = TcpResetPacket.parseTcpPacket(syn, syn.length);
        assertNotNull(info);
        assertEquals(4, info.ipVersion);
        assertEquals("8.8.8.8:443", info.destEndpoint);

        byte[] rst = TcpResetPacket.buildResetResponse(info);
        assertNotNull(rst);
        assertEquals(40, rst.length);
        assertArrayEquals(dstIp, new byte[]{rst[12], rst[13], rst[14], rst[15]});
        assertArrayEquals(srcIp, new byte[]{rst[16], rst[17], rst[18], rst[19]});
        assertEquals(443, ((rst[20] & 0xFF) << 8) | (rst[21] & 0xFF));
        assertEquals(51234, ((rst[22] & 0xFF) << 8) | (rst[23] & 0xFF));
        assertEquals(0x14, rst[33] & 0xFF); // RST | ACK
        assertEquals(1001L, ((rst[28] & 0xFFL) << 24) | ((rst[29] & 0xFFL) << 16)
                | ((rst[30] & 0xFFL) << 8) | (rst[31] & 0xFFL));
        assertEquals(0, IpUdpPacket.calculateIpChecksum(rst, 0, 20));
        assertEquals(0, TcpResetPacket.calculateTcpChecksumV4(dstIp, srcIp, rst, 20, 20));
    }

    @Test
    public void testIpv6TcpSynResetResponse() {
        byte[] srcIp = new byte[]{(byte) 0xfd, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2};
        byte[] dstIp = new byte[]{0x20, 0x01, 0x48, 0x60, 0x48, 0x60, 0, 0, 0, 0, 0, 0, 0, 0, (byte) 0x88, (byte) 0x88};
        byte[] syn = buildIpv6TcpSyn(srcIp, dstIp, 45678, 443, 5000L, 0x02);

        TcpResetPacket.TcpInfo info = TcpResetPacket.parseTcpPacket(syn, syn.length);
        assertNotNull(info);
        assertEquals(6, info.ipVersion);

        byte[] rst = TcpResetPacket.buildResetResponse(info);
        assertNotNull(rst);
        assertEquals(60, rst.length);
        assertEquals(0x14, rst[53] & 0xFF); // RST | ACK
        assertEquals(0, TcpResetPacket.calculateTcpChecksumV6(dstIp, srcIp, rst, 40, 20));
    }

    @Test
    public void testIgnoreAlreadyRstAndNonTcpPackets() {
        byte[] srcIp = new byte[]{10, 0, 0, 2};
        byte[] dstIp = new byte[]{8, 8, 8, 8};
        byte[] alreadyRst = buildIpv4TcpSyn(srcIp, dstIp, 51234, 443, 1000L, 0x04);
        assertNull(TcpResetPacket.parseTcpPacket(alreadyRst, alreadyRst.length));

        byte[] udpPacket = buildIpv4TcpSyn(srcIp, dstIp, 51234, 53, 1000L, 0x00);
        udpPacket[9] = 17;
        assertNull(TcpResetPacket.parseTcpPacket(udpPacket, udpPacket.length));
    }
}
