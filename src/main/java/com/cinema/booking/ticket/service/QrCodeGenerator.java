package com.cinema.booking.ticket.service;

import com.cinema.booking.common.util.HmacUtil;
import com.cinema.booking.config.BusinessProperties;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import java.io.ByteArrayOutputStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class QrCodeGenerator {

    private static final int QR_SIZE = 280;

    private final BusinessProperties properties;

    public String buildSignedPayload(String ticketCode) {
        String sig = HmacUtil.hmacSha256Hex(ticketCode, properties.getTicket().getQrSecret());
        return ticketCode + "." + sig;
    }

    public boolean verifySignedPayload(String ticketCode, String qrPayload) {
        if (qrPayload == null || !qrPayload.contains(".")) {
            return false;
        }
        String[] parts = qrPayload.split("\\.", 2);
        if (!parts[0].equalsIgnoreCase(ticketCode)) {
            return false;
        }
        return HmacUtil.verifyHmacSha256Hex(parts[0], properties.getTicket().getQrSecret(), parts[1]);
    }

    public byte[] generatePng(String payload) {
        try {
            QRCodeWriter writer = new QRCodeWriter();
            BitMatrix matrix = writer.encode(payload, BarcodeFormat.QR_CODE, QR_SIZE, QR_SIZE);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate QR code PNG", e);
        }
    }
}
