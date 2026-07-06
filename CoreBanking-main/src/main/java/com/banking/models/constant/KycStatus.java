package com.banking.models.constant;

/**
 * Trạng thái xác minh danh tính khách hàng (eKYC).
 *
 * - UNVERIFIED: Chưa thực hiện KYC – mặc định khi đăng ký
 * - PENDING:    Đã nộp hồ sơ, chờ xét duyệt
 * - VERIFIED:   Đã xác minh danh tính – được phép giao dịch trên $1,000
 */
public enum KycStatus {
    UNVERIFIED,
    PENDING,
    VERIFIED
}
