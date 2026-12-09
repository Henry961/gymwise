package com.nigma.gymwise.GymWise.infrastructure.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserMembershipDTO {
    private Integer id;
    private Integer userId;
    private Integer trainerId;
    private Integer typeMembershipId;
    private Boolean active;
}
