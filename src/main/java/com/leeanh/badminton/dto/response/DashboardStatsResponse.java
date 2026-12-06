package com.leeanh.badminton.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardStatsResponse {
    private long totalCourts;
    private long activeCourts;
    private long totalUsers;
    private long totalBookings;
    private long pendingBookings;
    private long confirmedBookings;
    private long completedBookings;
    private long cancelledBookings;
    private long todayBookings;
    private BigDecimal totalRevenue;
    private List<TopCourtStat> topCourts;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TopCourtStat {
        private Long courtId;
        private String courtName;
        private long bookingCount;
        private BigDecimal revenue;
    }
}
