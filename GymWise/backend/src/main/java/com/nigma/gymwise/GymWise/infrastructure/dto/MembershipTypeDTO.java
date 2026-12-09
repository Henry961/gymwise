package com.nigma.gymwise.GymWise.infrastructure.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MembershipTypeDTO {
    private Integer id;
    private String abbreviation;
    private String nameMembership;
}
