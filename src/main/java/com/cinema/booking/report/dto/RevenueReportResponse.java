package com.cinema.booking.report.dto;

import java.time.LocalDate;
import java.util.List;

public record RevenueReportResponse(
        LocalDate from,
        LocalDate to,
        String groupBy,
        long totalRevenue,
        long totalBookings,
        long totalTickets,
        List<RevenueItemResponse> items
) {
}
