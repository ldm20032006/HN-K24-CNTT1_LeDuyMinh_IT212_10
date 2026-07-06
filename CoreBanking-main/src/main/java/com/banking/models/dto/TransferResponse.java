package com.banking.models.dto;

import lombok.*;

import java.math.BigDecimal;

/**
 * Response DTO cho API chuyển tiền thành công.
 */
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class TransferResponse {

    private String fromAccountNumber;
    private String toAccountNumber;
    private BigDecimal amount;
    private String currency;
    private BigDecimal amountInUsd;         // Số tiền đã quy đổi sang USD
    private BigDecimal fromAccountBalance;  // Số dư tài khoản nguồn sau giao dịch
    private BigDecimal toAccountBalance;    // Số dư tài khoản đích sau giao dịch
    private String message;
}
