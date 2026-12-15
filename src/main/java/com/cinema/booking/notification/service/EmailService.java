package com.cinema.booking.notification.service;

import com.cinema.booking.common.util.MaskingUtil;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private static final String FROM_ADDRESS = "no-reply@cinema-booking.local";

    private final JavaMailSender mailSender;

    @Async
    @Retryable(maxAttempts = 3, backoff = @Backoff(delay = 2000, multiplier = 2))
    public void sendBookingConfirmation(
            String toEmail,
            String bookingCode,
            String movieTitle,
            String showtimeInfo,
            long totalAmount,
            List<String> ticketCodes) {
        String body = """
                Cảm ơn bạn đã đặt vé xem phim!
                Mã đơn đặt vé: %s
                Phim: %s
                Suất chiếu: %s
                Tổng thanh toán: %,d VND
                Mã vé điện tử: %s
                Vui lòng xuất trình mã QR tại quầy soát vé trước giờ chiếu.
                """.formatted(bookingCode, movieTitle, showtimeInfo, totalAmount, String.join(", ", ticketCodes));
        sendPlainEmail(toEmail, "[Cinema] Xác nhận đặt vé thành công - " + bookingCode, body);
    }

    @Async
    @Retryable(maxAttempts = 3, backoff = @Backoff(delay = 2000, multiplier = 2))
    public void sendRefundConfirmation(String toEmail, String bookingCode, long refundAmount, String reason) {
        String body = """
                Yêu cầu hủy và hoàn tiền cho đơn đặt vé %s đã được xử lý thành công.
                Số tiền hoàn lại: %,d VND
                Lý do: %s
                """.formatted(bookingCode, refundAmount, reason);
        sendPlainEmail(toEmail, "[Cinema] Xác nhận hoàn tiền đơn " + bookingCode, body);
    }

    @Async
    @Retryable(maxAttempts = 3, backoff = @Backoff(delay = 2000, multiplier = 2))
    public void sendPasswordResetEmail(String toEmail, String rawToken) {
        String body = """
                Bạn đã yêu cầu đặt lại mật khẩu.
                Mã đặt lại mật khẩu (hiệu lực 30 phút, dùng 1 lần): %s
                Nếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email.
                """.formatted(rawToken);
        sendPlainEmail(toEmail, "[Cinema] Yêu cầu đặt lại mật khẩu", body);
    }

    private void sendPlainEmail(String to, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(FROM_ADDRESS);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        mailSender.send(message);
        log.info("Sent email '{}' to {}", subject, MaskingUtil.maskEmail(to));
    }
}
