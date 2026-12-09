package com.nigma.gymwise.GymWise.infrastructure.dto.report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClassReportDTO {
    private long totalSessions;
    private long totalEnrollments;
    private long totalAttendances;
    private long totalAbsences;
    private double averageOccupancyPercent;

    @Builder.Default
    private List<ClassReportItemDTO> items = new ArrayList<>();
}
