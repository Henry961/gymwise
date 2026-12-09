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
public class MembershipReportDTO {
    private long totalEvaluated;
    private long activeCount;
    private long expiringSoonCount;
    private long expiredCount;

    @Builder.Default
    private List<MembershipReportItemDTO> items = new ArrayList<>();
}
