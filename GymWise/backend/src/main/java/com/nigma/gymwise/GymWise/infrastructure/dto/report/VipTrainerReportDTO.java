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
public class VipTrainerReportDTO {
    private String topTrainerName;
    private Integer topTrainerId;
    private String topTrainerPhoto;
    private long topTrainerHours;
    private long totalVipMembersWithTrainer;
    private long totalDedicatedHours;
    private long totalCompletedSessions;
    private long totalScheduledSessions;
    private double assignmentCoverageRate;
    private List<VipTrainerReportItemDTO> trainers;
    private List<VipSessionDetailDTO> recentSessions;
}
