package com.nigma.gymwise.GymWise.infrastructure.dto.report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClassReportItemDTO {
    private Integer scheduleId;
    private String className;
    private String instructorName;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String room;
    private Integer maxCapacity;
    private long enrolledCount;
    private long attendedCount;
    private long absentCount;
    private double occupancyRate;
}
