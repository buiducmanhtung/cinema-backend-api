package com.cinema.booking.report.dto;

public record RevenueItemResponse(
        String key,
        String label,
        long revenue,
        long bookingCount,
        long ticketCount
) {
}
