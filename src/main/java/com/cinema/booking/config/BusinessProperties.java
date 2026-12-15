package com.cinema.booking.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app")
public class BusinessProperties {

    private String timezone = "Asia/Ho_Chi_Minh";
    private Security security = new Security();
    private Business business = new Business();
    private Payment payment = new Payment();
    private Ticket ticket = new Ticket();

    @Getter
    @Setter
    public static class Security {
        private Jwt jwt = new Jwt();
        private Login login = new Login();
        private long passwordResetTtlMinutes = 30;
    }

    @Getter
    @Setter
    public static class Jwt {
        private String secret;
        private long accessTokenTtlMinutes = 15;
        private long refreshTokenTtlDays = 7;
    }

    @Getter
    @Setter
    public static class Login {
        private int maxFailedAttempts = 5;
        private long lockDurationMinutes = 15;
    }

    @Getter
    @Setter
    public static class Business {
        private int cleanupMinutes = 15;
        private int bookingCloseBeforeMinutes = 15;
        private int holdTtlMinutes = 10;
        private int maxSeatsPerHold = 8;
        private int maxPendingBookings = 2;
        private int maxBulkShowtimes = 50;
        private int cancelPaidBeforeMinutes = 120;
        private int maxPaidCancelsPerMonth = 3;
        private int checkInBeforeMinutes = 60;
        private int checkInAfterMinutes = 30;
        private SeatMultipliers seatMultipliers = new SeatMultipliers();
    }

    @Getter
    @Setter
    public static class SeatMultipliers {
        private double standard = 1.0;
        private double vip = 1.25;
        private double couple = 2.0;
    }

    @Getter
    @Setter
    public static class Payment {
        private String mockWebhookSecret;
        private int reconcileAfterMinutes = 5;
    }

    @Getter
    @Setter
    public static class Ticket {
        private String qrSecret;
    }
}
