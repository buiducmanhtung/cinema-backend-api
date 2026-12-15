package com.cinema.booking.ticket;

import static org.assertj.core.api.Assertions.assertThat;

import com.cinema.booking.config.BusinessProperties;
import com.cinema.booking.ticket.service.QrCodeGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class QrCodeGeneratorTest {

    private QrCodeGenerator qrCodeGenerator;

    @BeforeEach
    void setUp() {
        BusinessProperties properties = new BusinessProperties();
        properties.getTicket().setQrSecret("unit-test-ticket-qr-hmac-secret-2026");
        qrCodeGenerator = new QrCodeGenerator(properties);
    }

    @Test
    void shouldBuildAndVerifyValidSignedPayload() {
        String ticketCode = "TKT-20260615-ABCDEF";
        String payload = qrCodeGenerator.buildSignedPayload(ticketCode);

        assertThat(payload).startsWith(ticketCode + ".");
        assertThat(qrCodeGenerator.verifySignedPayload(ticketCode, payload)).isTrue();
    }

    @Test
    void shouldRejectTamperedTicketCode() {
        String originalCode = "TKT-20260615-ABCDEF";
        String payload = qrCodeGenerator.buildSignedPayload(originalCode);
        String tamperedPayload = payload.replace(originalCode, "TKT-20260615-ZZZZZZ");

        assertThat(qrCodeGenerator.verifySignedPayload(originalCode, tamperedPayload)).isFalse();
        assertThat(qrCodeGenerator.verifySignedPayload("TKT-20260615-ZZZZZZ", tamperedPayload)).isFalse();
    }

    @Test
    void shouldRejectTamperedSignature() {
        String ticketCode = "TKT-20260615-ABCDEF";
        String payload = qrCodeGenerator.buildSignedPayload(ticketCode);
        String[] parts = payload.split("\\.", 2);
        char lastChar = parts[1].charAt(parts[1].length() - 1);
        char flipped = (lastChar == 'a') ? 'b' : 'a';
        String tamperedPayload = parts[0] + "." + parts[1].substring(0, parts[1].length() - 1) + flipped;

        assertThat(qrCodeGenerator.verifySignedPayload(ticketCode, tamperedPayload)).isFalse();
        assertThat(qrCodeGenerator.verifySignedPayload(ticketCode, null)).isFalse();
        assertThat(qrCodeGenerator.verifySignedPayload(ticketCode, "invalid-without-dot")).isFalse();
    }

    @Test
    void shouldGenerateValidNonEmptyPngBytes() {
        String payload = qrCodeGenerator.buildSignedPayload("TKT-20260615-PNG001");
        byte[] pngBytes = qrCodeGenerator.generatePng(payload);

        assertThat(pngBytes).isNotNull();
        assertThat(pngBytes.length).isGreaterThan(100);
        // PNG magic header bytes: 0x89 0x50 0x4E 0x47 ('\u0089' 'P' 'N' 'G')
        assertThat(pngBytes[0]).isEqualTo((byte) 0x89);
        assertThat(pngBytes[1]).isEqualTo((byte) 0x50);
        assertThat(pngBytes[2]).isEqualTo((byte) 0x4E);
        assertThat(pngBytes[3]).isEqualTo((byte) 0x47);
    }
}
