package com.nigma.gymwise.GymWise.infrastructure.dto.report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VipSessionDetailDTO {
    private Integer sessionId;
    private Integer memberId;
    private String memberName;
    private String memberEmail;
    private String memberPhone;
    private String membershipName;
    private Integer trainerId;
    private String trainerName;
    private String trainerEmail;
    private LocalDate sessionDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private int durationMinutes;
    private String status; // SCHEDULED, ATTENDED, ABSENT, CANCELLED, COMPLETED
    private String notes;
    private String recurringGroupId;
    private Boolean isRecurring;
    private LocalDateTime createdAt;
}
