package com.nigma.gymwise.GymWise.infrastructure.dto.report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateVipSessionDTO {
    private Integer userId;
    private Integer trainerId;
    private LocalDate sessionDate;
    private LocalTime startTime;
    private String status; // SCHEDULED, ATTENDED, ABSENT, CANCELLED, COMPLETED
    private String notes;
    private Boolean updateSeries;
}
