package com.nigma.gymwise.GymWise.infrastructure.dto.report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VipClientDetailDTO {
    private Integer userMembershipId;
    private Integer userId;
    private String clientName;
    private String clientEmail;
    private String clientPhone;
    private Integer membershipTypeId;
    private String membershipName;
    private LocalDate expirationDate;
    private Boolean active;
    private Integer assignedTrainerId;
    private String assignedTrainerName;
}
