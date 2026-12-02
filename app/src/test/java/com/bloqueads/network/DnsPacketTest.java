package com.bloqueads.network;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class DnsPacketTest {

    private static byte[] buildRawDnsQuery(int txId, String domain, int qType) {
        String[] labels = domain.split("\\.");
        int qnameLength = 1; // trailing zero byte
        for (String label : labels) {
            qnameLength += 1 + label.length();
        }
        byte[] packet = new byte[12 + qnameLength + 4];
        packet[0] = (byte) ((txId >> 8) & 0xFF);
        packet[1] = (byte) (txId & 0xFF);
        packet[2] = 0x01; // RD=1
        packet[3] = 0x00;
        packet[4] = 0x00;
        packet[5] = 0x01; // QDCOUNT = 1

        int pos = 12;
        for (String label : labels) {
            packet[pos++] = (byte) label.length();
            for (int i = 0; i < label.length(); i++) {
                packet[pos++] = (byte) label.charAt(i);
            }
        }
        packet[pos++] = 0x00;
        packet[pos++] = (byte) ((qType >> 8) & 0xFF);
        packet[pos++] = (byte) (qType & 0xFF);
        packet[pos++] = 0x00;
        packet[pos] = 0x01; // IN
        return packet;
    }

    @Test
    public void testParseAndSinkholeTypeA() {
        byte[] rawQuery = buildRawDnsQuery(0x1234, "ADS.Google.com", DnsPacket.TYPE_A);
        DnsPacket parsed = DnsPacket.parseQuery(rawQuery);
        assertNotNull(parsed);
        assertEquals(0x1234, parsed.transactionId);
        assertEquals("ads.google.com", parsed.domainName);
        assertEquals(DnsPacket.TYPE_A, parsed.queryType);
        assertEquals(DnsPacket.CLASS_IN, parsed.queryClass);

        byte[] response = DnsPacket.buildSinkholeResponse(parsed);
        assertNotNull(response);
        assertEquals(0x12, response[0] & 0xFF);
        assertEquals(0x34, response[1] & 0xFF);
        assertEquals(0x81, response[2] & 0xFF); // QR=1, RD=1
        assertEquals(0x80, response[3] & 0xFF); // RA=1, NOERROR
        assertEquals(1, ((response[6] & 0xFF) << 8) | (response[7] & 0xFF)); // ANCOUNT = 1

        // Last 4 bytes must be 0.0.0.0
        int len = response.length;
        assertArrayEquals(new byte[]{0, 0, 0, 0}, new byte[]{
                response[len - 4], response[len - 3], response[len - 2], response[len - 1]
        });
    }

    @Test
    public void testParseAndSinkholeTypeAAAA() {
        byte[] rawQuery = buildRawDnsQuery(0xABCD, "doubleclick.net", DnsPacket.TYPE_AAAA);
        DnsPacket parsed = DnsPacket.parseQuery(rawQuery);
        assertNotNull(parsed);
        assertEquals("doubleclick.net", parsed.domainName);
        assertEquals(DnsPacket.TYPE_AAAA, parsed.queryType);

        byte[] response = DnsPacket.buildSinkholeResponse(parsed);
        assertNotNull(response);
        assertEquals(1, ((response[6] & 0xFF) << 8) | (response[7] & 0xFF));
        // Last 16 bytes must be :: (all zeros)
        for (int i = response.length - 16; i < response.length; i++) {
            assertEquals(0, response[i]);
        }
    }

    @Test
    public void testRejectTruncatedOrResponsePacket() {
        assertNull(DnsPacket.parseQuery(new byte[5]));

        byte[] responseFlagPacket = buildRawDnsQuery(0x1111, "example.com", DnsPacket.TYPE_A);
        responseFlagPacket[2] = (byte) 0x81; // QR=1
        assertNull(DnsPacket.parseQuery(responseFlagPacket));
    }

    @Test
    public void testBuildNxDomainResponse() {
        byte[] rawQuery = buildRawDnsQuery(0x2468, "use-application-dns.net", DnsPacket.TYPE_A);
        DnsPacket parsed = DnsPacket.parseQuery(rawQuery);
        assertNotNull(parsed);

        byte[] response = DnsPacket.buildNxDomainResponse(parsed);
        assertNotNull(response);
        assertEquals(0x24, response[0] & 0xFF);
        assertEquals(0x68, response[1] & 0xFF);
        assertEquals(0x81, response[2] & 0xFF); // QR=1, RD=1
        assertEquals(0x83, response[3] & 0xFF); // RA=1, RCODE=3 (NXDOMAIN)
        assertEquals(0, ((response[6] & 0xFF) << 8) | (response[7] & 0xFF)); // ANCOUNT = 0
    }

    @Test
    public void testExtractCnameTargets() {
        byte[] query = buildRawDnsQuery(0x3344, "metrics.example.com", DnsPacket.TYPE_A);
        // Build response with 1 question + 2 answers:
        // Answer 1: pointer 0xC00C -> CNAME -> cdn.doubleclick.net (19 bytes RDATA: 3cdn 11doubleclick 3net 0)
        // Answer 2: pointer to CNAME target -> A -> 1.2.3.4
        byte[] cnameRdata = new byte[]{
                3, 'c', 'd', 'n',
                11, 'd', 'o', 'u', 'b', 'l', 'e', 'c', 'l', 'i', 'c', 'k',
                3, 'n', 'e', 't',
                0
        };
        int rr1Len = 12 + cnameRdata.length;
        int rr2Len = 12 + 4;
        byte[] response = new byte[query.length + rr1Len + rr2Len];
        System.arraycopy(query, 0, response, 0, query.length);
        response[2] = (byte) 0x81; // QR=1, RD=1
        response[3] = (byte) 0x80; // RA=1, NOERROR
        response[7] = 0x02;        // ANCOUNT = 2

        int pos = query.length;
        // Answer 1 (CNAME)
        response[pos++] = (byte) 0xC0;
        response[pos++] = 0x0C;
        response[pos++] = 0x00;
        response[pos++] = (byte) DnsPacket.TYPE_CNAME;
        response[pos++] = 0x00;
        response[pos++] = 0x01; // IN
        pos += 4;               // TTL = 0
        response[pos++] = 0x00;
        response[pos++] = (byte) cnameRdata.length;
        System.arraycopy(cnameRdata, 0, response, pos, cnameRdata.length);
        pos += cnameRdata.length;

        // Answer 2 (A)
        response[pos++] = (byte) 0xC0;
        response[pos++] = (byte) (query.length + 12);
        response[pos++] = 0x00;
        response[pos++] = (byte) DnsPacket.TYPE_A;
        response[pos++] = 0x00;
        response[pos++] = 0x01; // IN
        pos += 4;               // TTL = 0
        response[pos++] = 0x00;
        response[pos++] = 0x04;
        response[pos++] = 1;
        response[pos++] = 2;
        response[pos++] = 3;
        response[pos] = 4;

        List<String> cnames = DnsPacket.extractCnameTargets(response);
        assertEquals(1, cnames.size());
        assertEquals("cdn.doubleclick.net", cnames.get(0));
    }
}
