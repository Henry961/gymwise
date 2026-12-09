package com.nigma.gymwise.GymWise.infrastructure.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserRecordDTO {
    private Integer id;
    private Integer userId;
    private java.time.LocalDateTime checkInTime;
}
