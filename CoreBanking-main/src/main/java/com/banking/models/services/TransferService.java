package com.banking.models.services;

import com.banking.exceptions.BusinessException;
import com.banking.exceptions.ForbiddenException;
import com.banking.models.constant.KycStatus;
import com.banking.models.dto.TransferRequest;
import com.banking.models.dto.TransferResponse;
import com.banking.models.entities.BankAccount;
import com.banking.models.repositories.BankAccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Service xử lý logic chuyển tiền quốc tế.
 *
 * Business Rule (theo SRS):
 *  - Giao dịch <= $1,000 USD: cho phép bình thường, không cần KYC VERIFIED
 *  - Giao dịch >  $1,000 USD: yêu cầu kycStatus = VERIFIED, nếu không → 403
 *
 * Luồng kiểm tra (theo thứ tự):
 *  1. Tìm tài khoản nguồn  → 404 nếu không tồn tại
 *  2. Tìm tài khoản đích   → 404 nếu không tồn tại
 *  3. Tài khoản nguồn ACTIVE?                          → 403 nếu KHÔNG
 *  4. Quy đổi amount về USD
 *  5. Nếu amountUSD > $1,000: kiểm tra KYC = VERIFIED → 403 nếu KHÔNG
 *  6. Số dư tài khoản nguồn đủ?                        → 400 nếu KHÔNG
 *  7. Thực hiện chuyển tiền
 */
@Service
@RequiredArgsConstructor
public class TransferService {

    // Tỷ giá quy đổi về USD (theo đề bài)
    private static final BigDecimal VND_TO_USD_RATE = new BigDecimal("25000");  // 1 USD = 25,000 VND
    private static final BigDecimal EUR_TO_USD_RATE = new BigDecimal("1.08");   // 1 EUR = 1.08 USD
    private static final BigDecimal TRANSACTION_LIMIT_USD = new BigDecimal("1000.00"); // Hạn mức yêu cầu KYC

    private final BankAccountRepository bankAccountRepository;

    @Transactional
    public TransferResponse transfer(TransferRequest request) {

        // ── Bước 1: Tìm tài khoản nguồn ──────────────────────────────────────
        BankAccount fromAccount = bankAccountRepository
                .findByAccountNumber(request.getFromAccountNumber())
                .orElseThrow(() -> new BusinessException(404,
                        "Tài khoản nguồn không tồn tại: " + request.getFromAccountNumber()));

        // ── Bước 2: Tìm tài khoản đích ───────────────────────────────────────
        BankAccount toAccount = bankAccountRepository
                .findByAccountNumber(request.getToAccountNumber())
                .orElseThrow(() -> new BusinessException(404,
                        "Tài khoản đích không tồn tại: " + request.getToAccountNumber()));

        // ── Bước 3: Kiểm tra tài khoản nguồn ACTIVE ──────────────────────────
        if (fromAccount.getStatus() != BankAccount.AccountStatus.ACTIVE) {
            throw new ForbiddenException(
                    "Tài khoản [" + request.getFromAccountNumber() + "] không hoạt động (status: "
                    + fromAccount.getStatus() + "). Không thể thực hiện giao dịch.");
        }

        // ── Bước 4: Quy đổi amount về USD ─────────────────────────────────────
        BigDecimal amountInUsd = convertToUsd(request.getAmount(), request.getCurrency());

        // ── Bước 5: Kiểm tra KYC nếu giao dịch trên $1,000 ──────────────────
        // (Theo SRS: giao dịch <= $1,000 thì cho phép bình thường dù chưa VERIFIED)
        if (amountInUsd.compareTo(TRANSACTION_LIMIT_USD) > 0) {
            if (fromAccount.getCustomer().getKycStatus() != KycStatus.VERIFIED) {
                throw new ForbiddenException(
                        "Giao dịch bị từ chối do tài khoản chưa hoàn tất xác minh danh tính eKYC.");
            }
        }

        // ── Bước 6: Kiểm tra số dư tài khoản nguồn ───────────────────────────
        BigDecimal amountInFromCurrency = convertCurrency(
                request.getAmount(), request.getCurrency(), fromAccount.getCurrency());

        if (fromAccount.getBalance().compareTo(amountInFromCurrency) < 0) {
            throw new BusinessException(400,
                    "Số dư tài khoản nguồn không đủ. Số dư hiện tại: "
                    + fromAccount.getBalance() + " " + fromAccount.getCurrency()
                    + ", cần: " + amountInFromCurrency.setScale(2, RoundingMode.HALF_UP)
                    + " " + fromAccount.getCurrency());
        }

        // ── Bước 7: Thực hiện chuyển tiền ────────────────────────────────────
        fromAccount.setBalance(fromAccount.getBalance().subtract(amountInFromCurrency));

        BigDecimal amountInToCurrency = convertCurrency(
                request.getAmount(), request.getCurrency(), toAccount.getCurrency());
        toAccount.setBalance(toAccount.getBalance().add(amountInToCurrency));

        bankAccountRepository.save(fromAccount);
        bankAccountRepository.save(toAccount);

        return TransferResponse.builder()
                .fromAccountNumber(fromAccount.getAccountNumber())
                .toAccountNumber(toAccount.getAccountNumber())
                .amount(request.getAmount())
                .currency(request.getCurrency())
                .amountInUsd(amountInUsd.setScale(2, RoundingMode.HALF_UP))
                .fromAccountBalance(fromAccount.getBalance())
                .toAccountBalance(toAccount.getBalance())
                .message("Chuyển tiền thành công")
                .build();
    }

    /**
     * Quy đổi số tiền sang USD.
     * Tỷ giá theo đề bài: 1 USD = 25,000 VND, 1 EUR = 1.08 USD
     */
    private BigDecimal convertToUsd(BigDecimal amount, String currency) {
        return switch (currency.toUpperCase()) {
            case "VND" -> amount.divide(VND_TO_USD_RATE, 6, RoundingMode.HALF_UP);
            case "EUR" -> amount.multiply(EUR_TO_USD_RATE);
            case "USD" -> amount;
            default -> throw new BusinessException(400, "Loại tiền tệ không được hỗ trợ: " + currency);
        };
    }

    /**
     * Quy đổi số tiền giữa hai loại tiền tệ (qua USD làm trung gian).
     */
    private BigDecimal convertCurrency(BigDecimal amount, String fromCurrency, String toCurrency) {
        if (fromCurrency.equalsIgnoreCase(toCurrency)) {
            return amount;
        }
        BigDecimal usdAmount = convertToUsd(amount, fromCurrency);
        return switch (toCurrency.toUpperCase()) {
            case "VND" -> usdAmount.multiply(VND_TO_USD_RATE).setScale(0, RoundingMode.HALF_UP);
            case "EUR" -> usdAmount.divide(EUR_TO_USD_RATE, 4, RoundingMode.HALF_UP);
            case "USD" -> usdAmount;
            default -> throw new BusinessException(400, "Loại tiền tệ đích không được hỗ trợ: " + toCurrency);
        };
    }
}
