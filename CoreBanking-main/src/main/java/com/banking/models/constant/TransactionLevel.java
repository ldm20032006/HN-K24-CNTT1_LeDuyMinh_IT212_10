package com.banking.models.constant;

/**
 * Mức giao dịch của khách hàng dựa trên hạn mức USD.
 *
 * - BASIC:    Hạn mức <= $500  – Giao dịch cơ bản
 * - STANDARD: Hạn mức <= $1000 – Giao dịch tiêu chuẩn (mặc định)
 * - PREMIUM:  Hạn mức >  $1000 – Giao dịch cao cấp (cần phê duyệt đặc biệt)
 */
public enum TransactionLevel {
    BASIC,
    STANDARD,
    PREMIUM
}
