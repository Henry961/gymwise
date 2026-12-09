package com.nigma.gymwise.GymWise.infrastructure.dto.dashboard;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClientDashboardOverviewDTO {
    private Integer userId;
    private String fullName;
    private String email;
    private String photoUrl;
    private String memberCode;
    private String memberLevel;
    private String greeting;
    private String motivationalQuote;

    private MembershipCardDTO membership;
    private ClientKpisDTO kpis;
    private DedicatedTrainerDTO dedicatedTrainer;
    private UpcomingVipSessionDTO nextVipSession;
    private ClientAttendanceTrendDTO attendanceTrend;
    private List<ClientClassItemDTO> upcomingClasses;
    private String dailyTip;
    private ActiveRoutineDTO activeRoutine;
    private BiometricsDTO biometrics;

    @JsonProperty("checkedInToday")
    private boolean checkedInToday;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BiometricsDTO {
        private Integer userId;
        private String fullName;
        private Double weight;
        private Double height;
        private Double bmi;
        private String bmiCategory;
        private Double waist;
        private Double chest;
        private Double leftArm;
        private Double rightArm;
        private Double hip;
        private Double leftThigh;
        private String goal;
        private String limitations;
        private String dietaryRestrictions;
        private String lastUpdated;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActiveRoutineDTO {
        private Integer recommendationId;
        private String dateCreated;
        private String routineText;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MembershipCardDTO {
        private Integer typeMembershipId;
        private String planName;
        private String status;
        private LocalDate expirationDate;
        private Long daysRemaining;

        @JsonProperty("isVip")
        private boolean isVip;

        private String planTypeBadge;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ClientKpisDTO {
        private int attendancesThisMonth;
        private int monthlyGoal;
        private int goalPercentage;
        private int streakDays;
        private int activeClassesCount;
        private long membershipDaysLeft;
        private String caloriesEstimate;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DedicatedTrainerDTO {
        private Integer trainerId;
        private String name;
        private String email;
        private String photoUrl;
        private String specialty;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpcomingVipSessionDTO {
        private Integer sessionId;
        private LocalDate sessionDate;
        private String startTime;
        private String endTime;
        private String trainerName;
        private String status;
        private String notes;

        @JsonProperty("isToday")
        private boolean isToday;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ClientAttendanceTrendDTO {
        private List<String> labels;
        private List<Integer> sessions;
        private List<Integer> target;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ClientClassItemDTO {
        private Integer scheduleId;
        private String className;
        private String instructorName;
        private String room;
        private String dayOfWeek;
        private String time;

        @JsonProperty("isEnrolled")
        private boolean isEnrolled;
    }
}
