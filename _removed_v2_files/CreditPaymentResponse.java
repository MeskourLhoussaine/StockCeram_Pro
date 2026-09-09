package com.stockceram.dto.response;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CreditPaymentResponse {
    private Long id;
    private Long saleId;
    private String invoiceNumber;
    private BigDecimal amountPaid;
    private BigDecimal remainingAmount;
    private LocalDateTime paymentDate;
    private String notes;
}
