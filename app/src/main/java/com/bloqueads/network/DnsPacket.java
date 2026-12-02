package com.bloqueads.network;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Pure Java RFC 1035 DNS query/response parser and sinkhole response builder.
 */
public final class DnsPacket {

    public static final int TYPE_A = 1;
    public static final int TYPE_CNAME = 5;
    public static final int TYPE_AAAA = 28;
    public static final int CLASS_IN = 1;

    private static final int DNS_HEADER_SIZE = 12;
    private static final int MAX_POINTER_JUMPS = 16;

    public final int transactionId;
    public final String domainName;
    public final int queryType;
    public final int queryClass;
    public final int questionEndOffset;
    public final byte[] rawQuery;

    private DnsPacket(
            int transactionId,
            String domainName,
            int queryType,
            int queryClass,
            int questionEndOffset,
            byte[] rawQuery
    ) {
        this.transactionId = transactionId;
        this.domainName = domainName;
        this.queryType = queryType;
        this.queryClass = queryClass;
        this.questionEndOffset = questionEndOffset;
        this.rawQuery = rawQuery;
    }

    private static final class NameReadResult {
        final String name;
        final int nextOffset;

        NameReadResult(String name, int nextOffset) {
            this.name = name;
            this.nextOffset = nextOffset;
        }
    }

    /**
     * Parses a DNS query payload from a UDP packet.
     * Returns null if the payload is not a valid query or is truncated/malformed.
     */
    public static DnsPacket parseQuery(byte[] data) {
        if (data == null || data.length < DNS_HEADER_SIZE) {
            return null;
        }

        // QR bit must be 0 (query)
        if ((data[2] & 0x80) != 0) {
            return null;
        }

        int qdCount = ((data[4] & 0xFF) << 8) | (data[5] & 0xFF);
        if (qdCount < 1) {
            return null;
        }

        int transactionId = ((data[0] & 0xFF) << 8) | (data[1] & 0xFF);

        NameReadResult qname = readDomainName(data, DNS_HEADER_SIZE);
        if (qname == null || qname.nextOffset + 4 > data.length) {
            return null;
        }

        int queryType = ((data[qname.nextOffset] & 0xFF) << 8) | (data[qname.nextOffset + 1] & 0xFF);
        int queryClass = ((data[qname.nextOffset + 2] & 0xFF) << 8) | (data[qname.nextOffset + 3] & 0xFF);
        int questionEndOffset = qname.nextOffset + 4;

        return new DnsPacket(
                transactionId,
                qname.name,
                queryType,
                queryClass,
                questionEndOffset,
                data
        );
    }

    /**
     * Extracts all CNAME target domains from an upstream DNS response's Answer section
     * to support CNAME uncloaking.
     */
    public static List<String> extractCnameTargets(byte[] response) {
        if (response == null || response.length < DNS_HEADER_SIZE) {
            return Collections.emptyList();
        }

        // Must be a DNS response (QR=1) with NOERROR (RCODE=0)
        if ((response[2] & 0x80) == 0 || (response[3] & 0x0F) != 0) {
            return Collections.emptyList();
        }

        int qdCount = ((response[4] & 0xFF) << 8) | (response[5] & 0xFF);
        int anCount = ((response[6] & 0xFF) << 8) | (response[7] & 0xFF);
        if (anCount == 0) {
            return Collections.emptyList();
        }

        int pos = DNS_HEADER_SIZE;
        for (int i = 0; i < qdCount; i++) {
            pos = skipName(response, pos);
            if (pos < 0 || pos + 4 > response.length) {
                return Collections.emptyList();
            }
            pos += 4;
        }

        List<String> targets = new ArrayList<>();
        for (int i = 0; i < anCount; i++) {
            pos = skipName(response, pos);
            if (pos < 0 || pos + 10 > response.length) {
                break;
            }

            int type = ((response[pos] & 0xFF) << 8) | (response[pos + 1] & 0xFF);
            int rdLength = ((response[pos + 8] & 0xFF) << 8) | (response[pos + 9] & 0xFF);
            int rdataStart = pos + 10;
            if (rdataStart + rdLength > response.length) {
                break;
            }

            if (type == TYPE_CNAME) {
                NameReadResult cnameTarget = readDomainName(response, rdataStart);
                if (cnameTarget != null && !cnameTarget.name.isEmpty()) {
                    targets.add(cnameTarget.name);
                }
            }

            pos = rdataStart + rdLength;
        }

        return targets;
    }

    private static NameReadResult readDomainName(byte[] data, int startOffset) {
        StringBuilder domainBuilder = new StringBuilder();
        int pos = startOffset;
        int endAfterName = -1;
        int jumps = 0;

        while (true) {
            if (pos < 0 || pos >= data.length) {
                return null;
            }

            int len = data[pos] & 0xFF;
            if (len == 0) {
                if (endAfterName == -1) {
                    endAfterName = pos + 1;
                }
                break;
            }

            int labelType = len & 0xC0;
            if (labelType == 0xC0) {
                if (pos + 1 >= data.length) {
                    return null;
                }
                int pointer = ((len & 0x3F) << 8) | (data[pos + 1] & 0xFF);
                if (pointer >= data.length || jumps >= MAX_POINTER_JUMPS) {
                    return null;
                }
                if (endAfterName == -1) {
                    endAfterName = pos + 2;
                }
                pos = pointer;
                jumps++;
                continue;
            }

            if (labelType != 0) {
                return null;
            }

            pos++;
            if (pos + len > data.length) {
                return null;
            }

            if (domainBuilder.length() > 0) {
                domainBuilder.append('.');
            }
            domainBuilder.append(new String(data, pos, len, StandardCharsets.US_ASCII));
            pos += len;
        }

        if (endAfterName < 0) {
            return null;
        }
        return new NameReadResult(domainBuilder.toString().toLowerCase(Locale.ROOT), endAfterName);
    }

    private static int skipName(byte[] data, int startOffset) {
        int pos = startOffset;
        while (true) {
            if (pos < 0 || pos >= data.length) {
                return -1;
            }
            int len = data[pos] & 0xFF;
            if (len == 0) {
                return pos + 1;
            }
            int labelType = len & 0xC0;
            if (labelType == 0xC0) {
                return pos + 2 <= data.length ? pos + 2 : -1;
            }
            if (labelType != 0) {
                return -1;
            }
            pos += 1 + len;
        }
    }

    /**
     * Builds a DNS sinkhole response: 0.0.0.0 for A queries, :: for AAAA queries,
     * or a clean NODATA response for other record types.
     */
    public static byte[] buildSinkholeResponse(DnsPacket query) {
        if (query == null) {
            return null;
        }

        int questionLength = query.questionEndOffset - DNS_HEADER_SIZE;
        int answerLength = 0;
        int answerCount = 0;

        if (query.queryType == TYPE_A) {
            answerCount = 1;
            answerLength = 16; // 2 (name ptr) + 2 (type) + 2 (class) + 4 (TTL) + 2 (rdlen) + 4 (IPv4)
        } else if (query.queryType == TYPE_AAAA) {
            answerCount = 1;
            answerLength = 28; // 2 (name ptr) + 2 (type) + 2 (class) + 4 (TTL) + 2 (rdlen) + 16 (IPv6)
        }

        byte[] response = new byte[DNS_HEADER_SIZE + questionLength + answerLength];

        // Transaction ID
        response[0] = query.rawQuery[0];
        response[1] = query.rawQuery[1];

        // QR=1, preserve Opcode and RD bits; RA=1, RCODE=0 (NOERROR)
        response[2] = (byte) ((query.rawQuery[2] & 0x79) | 0x80);
        response[3] = (byte) 0x80;

        // QDCOUNT = 1
        response[4] = 0x00;
        response[5] = 0x01;

        // ANCOUNT
        response[6] = 0x00;
        response[7] = (byte) answerCount;

        // NSCOUNT = 0, ARCOUNT = 0
        response[8] = 0x00;
        response[9] = 0x00;
        response[10] = 0x00;
        response[11] = 0x00;

        // Copy Question section verbatim
        System.arraycopy(query.rawQuery, DNS_HEADER_SIZE, response, DNS_HEADER_SIZE, questionLength);

        if (answerCount == 1) {
            int offset = DNS_HEADER_SIZE + questionLength;
            // Pointer to QNAME at offset 12 (0xC00C)
            response[offset] = (byte) 0xC0;
            response[offset + 1] = 0x0C;

            // TYPE
            response[offset + 2] = (byte) ((query.queryType >> 8) & 0xFF);
            response[offset + 3] = (byte) (query.queryType & 0xFF);

            // CLASS IN (1)
            response[offset + 4] = 0x00;
            response[offset + 5] = (byte) CLASS_IN;

            // TTL = 60 seconds
            response[offset + 6] = 0x00;
            response[offset + 7] = 0x00;
            response[offset + 8] = 0x00;
            response[offset + 9] = 60;

            if (query.queryType == TYPE_A) {
                // RDLENGTH = 4, RDATA = 0.0.0.0
                response[offset + 10] = 0x00;
                response[offset + 11] = 0x04;
                response[offset + 12] = 0x00;
                response[offset + 13] = 0x00;
                response[offset + 14] = 0x00;
                response[offset + 15] = 0x00;
            } else {
                // RDLENGTH = 16, RDATA = :: (all zeros)
                response[offset + 10] = 0x00;
                response[offset + 11] = 16;
            }
        }

        return response;
    }

    /**
     * Builds an NXDOMAIN (RCODE=3) DNS response for DoH canary domains such as use-application-dns.net.
     */
    public static byte[] buildNxDomainResponse(DnsPacket query) {
        if (query == null) {
            return null;
        }

        int questionLength = query.questionEndOffset - DNS_HEADER_SIZE;
        byte[] response = new byte[DNS_HEADER_SIZE + questionLength];

        // Transaction ID
        response[0] = query.rawQuery[0];
        response[1] = query.rawQuery[1];

        // QR=1, preserve Opcode and RD bits; RA=1, RCODE=3 (NXDOMAIN)
        response[2] = (byte) ((query.rawQuery[2] & 0x79) | 0x80);
        response[3] = (byte) 0x83;

        // QDCOUNT = 1, ANCOUNT = 0, NSCOUNT = 0, ARCOUNT = 0
        response[4] = 0x00;
        response[5] = 0x01;

        System.arraycopy(query.rawQuery, DNS_HEADER_SIZE, response, DNS_HEADER_SIZE, questionLength);
        return response;
    }
}
