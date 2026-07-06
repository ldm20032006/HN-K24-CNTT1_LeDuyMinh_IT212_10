package com.banking.exceptions;

import lombok.Getter;

/**
 * Exception được ném khi khách hàng không đủ điều kiện thực hiện giao dịch.
 * Tương ứng với HTTP 403 Forbidden.
 *
 * Các trường hợp:
 * - Tài khoản bị khóa (LOCKED) hoặc đã đóng (CLOSED)
 * - KYC chưa được xác thực (PENDING hoặc REJECTED)
 * - Số tiền giao dịch vượt hạn mức $1,000 USD
 */
@Getter
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
