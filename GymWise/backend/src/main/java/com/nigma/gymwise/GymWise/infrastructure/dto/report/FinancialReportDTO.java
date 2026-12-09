package com.nigma.gymwise.GymWise.infrastructure.dto.report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialReportDTO {
    private BigDecimal totalRevenue;
    private long totalTransactions;
    private long approvedTransactions;
    private long pendingTransactions;
    private BigDecimal pendingAmount;
    private BigDecimal averageTicket;

    @Builder.Default
    private List<FinancialReportItemDTO> items = new ArrayList<>();
}
