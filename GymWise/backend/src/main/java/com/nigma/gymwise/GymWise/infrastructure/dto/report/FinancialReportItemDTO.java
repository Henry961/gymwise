package com.nigma.gymwise.GymWise.infrastructure.dto.report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialReportItemDTO {
    private Long id;
    private String reference;
    private String customerName;
    private String customerEmail;
    private String concept;
    private String paymentMethod;
    private String gateway;
    private BigDecimal amount;
    private String currency;
    private String status;
    private LocalDateTime date;
}
