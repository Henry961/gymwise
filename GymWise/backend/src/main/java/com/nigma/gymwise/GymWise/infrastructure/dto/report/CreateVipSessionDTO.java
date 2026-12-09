package com.nigma.gymwise.GymWise.infrastructure.dto.report;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateVipSessionDTO {
    private Integer userId;
    private Integer trainerId;
    private LocalDate sessionDate;
    private LocalTime startTime;
    private String notes;
    private Boolean isRecurring;
    private List<String> repeatDays; // e.g. ["MONDAY", "WEDNESDAY", "FRIDAY"]
}
