package com.nigma.gymwise.GymWise.infrastructure.dto.report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VipTrainerReportItemDTO {
    private Integer trainerId;
    private String trainerName;
    private String email;
    private String phoneNumber;
    private String photoUrl;
    private long assignedVipMembersCount;
    private long completedSessionsCount;
    private long scheduledSessionsCount;
    private long totalHoursDedicated;
    private double demandSharePercent;
    private List<String> assignedMemberNames;
    private String workloadStatus;
}
