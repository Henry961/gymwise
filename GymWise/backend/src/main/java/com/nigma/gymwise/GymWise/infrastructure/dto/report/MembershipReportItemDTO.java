package com.nigma.gymwise.GymWise.infrastructure.dto.report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MembershipReportItemDTO {
    private Integer id;
    private Integer userId;
    private String memberName;
    private String email;
    private String phoneNumber;
    private String document;
    private String membershipName;
    private LocalDate expirationDate;
    private long daysRemaining;
    private String status; // AL_DIA, POR_VENCER, VENCIDO, SIN_PLAN
}
