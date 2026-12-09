package com.nigma.gymwise.GymWise.infrastructure.dto.dashboard;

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
public class DashboardOverviewDTO {
    private KpisDTO kpis;
    private AttendanceTrendDTO attendanceTrend;
    private List<EquipmentAlertDTO> equipmentAlerts;
    private List<UpcomingClassDTO> upcomingClasses;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KpisDTO {
        private long activeMembers;
        private String activeMembersTrend;

        private BigDecimal totalRevenue;
        private String totalRevenueFormatted;
        private String revenueTrend;

        private long newSignups;
        private String signupsTrend;

        private BigDecimal pendingDues;
        private String pendingDuesFormatted;
        private String pendingDuesTrend;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AttendanceTrendDTO {
        private List<String> labels;
        private List<Integer> general;
        private List<Integer> classes;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EquipmentAlertDTO {
        private Integer id;
        private String machineName;
        private String issue;
        private String priority;
        private String reportedTime;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpcomingClassDTO {
        private Integer id;
        private String className;
        private String time;
        private String instructor;
        private String room;
        private int enrolledCount;
        private int maxCapacity;
        private int occupancyPercentage;
    }
}
