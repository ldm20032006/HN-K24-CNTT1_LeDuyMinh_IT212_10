package com.banking;

import com.banking.exceptions.BusinessException;
import com.banking.exceptions.ForbiddenException;
import com.banking.models.constant.CustomerStatus;
import com.banking.models.constant.KycStatus;
import com.banking.models.constant.TransactionLevel;
import com.banking.models.dto.TransferRequest;
import com.banking.models.dto.TransferResponse;
import com.banking.models.entities.BankAccount;
import com.banking.models.entities.Customer;
import com.banking.models.repositories.BankAccountRepository;
import com.banking.models.repositories.CustomerRepository;
import com.banking.models.services.TransferService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class CoreBankingApplicationTests {

    @Autowired
    private TransferService transferService;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private BankAccountRepository bankAccountRepository;

    private Customer unverifiedCustomer;
    private Customer verifiedCustomer;
    private BankAccount unverifiedAccountVnd;
    private BankAccount verifiedAccountVnd;
    private BankAccount verifiedAccountUsd;

    @BeforeEach
    void setUp() {
        // Xóa sạch dữ liệu cũ để tránh xung đột
        bankAccountRepository.deleteAll();
        customerRepository.deleteAll();

        // Tạo khách hàng chưa KYC (UNVERIFIED)
        unverifiedCustomer = Customer.builder()
                .fullName("Unverified Customer")
                .email("unverified-" + UUID.randomUUID().toString().substring(0, 8) + "@banking.com")
                .password("password123")
                .phoneNumber("0912" + (int)(Math.random() * 1000000))
                .identityNumber("ID-" + UUID.randomUUID().toString().substring(0, 15))
                .dateOfBirth(LocalDate.of(1995, 5, 15))
                .address("Hanoi, Vietnam")
                .status(CustomerStatus.ACTIVE)
                .role("CUSTOMER")
                .kycStatus(KycStatus.UNVERIFIED)
                .transactionLimit(new BigDecimal("1000.00"))
                .transactionLevel(TransactionLevel.STANDARD)
                .build();
        unverifiedCustomer = customerRepository.save(unverifiedCustomer);

        // Tạo khách hàng đã KYC (VERIFIED)
        verifiedCustomer = Customer.builder()
                .fullName("Verified Customer")
                .email("verified-" + UUID.randomUUID().toString().substring(0, 8) + "@banking.com")
                .password("password123")
                .phoneNumber("0988" + (int)(Math.random() * 1000000))
                .identityNumber("ID-" + UUID.randomUUID().toString().substring(0, 15))
                .dateOfBirth(LocalDate.of(1990, 8, 25))
                .address("HCM City, Vietnam")
                .status(CustomerStatus.ACTIVE)
                .role("CUSTOMER")
                .kycStatus(KycStatus.VERIFIED)
                .transactionLimit(new BigDecimal("5000.00"))
                .transactionLevel(TransactionLevel.PREMIUM)
                .build();
        verifiedCustomer = customerRepository.save(verifiedCustomer);

        // Tạo tài khoản cho khách hàng chưa KYC (VND)
        unverifiedAccountVnd = BankAccount.builder()
                .accountNumber("ACC-UNV-VND-" + UUID.randomUUID().toString().substring(0, 8))
                .balance(new BigDecimal("100000000.00")) // 100 triệu VND
                .currency("VND")
                .accountType(BankAccount.AccountType.CHECKING)
                .status(BankAccount.AccountStatus.ACTIVE)
                .customer(unverifiedCustomer)
                .build();
        unverifiedAccountVnd = bankAccountRepository.save(unverifiedAccountVnd);

        // Tạo tài khoản cho khách hàng đã KYC (VND)
        verifiedAccountVnd = BankAccount.builder()
                .accountNumber("ACC-VER-VND-" + UUID.randomUUID().toString().substring(0, 8))
                .balance(new BigDecimal("200000000.00")) // 200 triệu VND
                .currency("VND")
                .accountType(BankAccount.AccountType.CHECKING)
                .status(BankAccount.AccountStatus.ACTIVE)
                .customer(verifiedCustomer)
                .build();
        verifiedAccountVnd = bankAccountRepository.save(verifiedAccountVnd);

        // Tạo tài khoản cho khách hàng đã KYC (USD)
        verifiedAccountUsd = BankAccount.builder()
                .accountNumber("ACC-VER-USD-" + UUID.randomUUID().toString().substring(0, 8))
                .balance(new BigDecimal("10000.00")) // 10,000 USD
                .currency("USD")
                .accountType(BankAccount.AccountType.CHECKING)
                .status(BankAccount.AccountStatus.ACTIVE)
                .customer(verifiedCustomer)
                .build();
        verifiedAccountUsd = bankAccountRepository.save(verifiedAccountUsd);
    }

    @AfterEach
    void tearDown() {
        bankAccountRepository.deleteAll();
        customerRepository.deleteAll();
    }

    @Test
    void contextLoads() {
        // Đảm bảo Spring Context load thành công
        assertNotNull(transferService);
    }

    /**
     * Test chuyển khoản dưới $1000 USD cho phép bình thường mặc dù tài khoản nguồn chưa KYC.
     * $500 USD = 12,500,000 VND
     */
    @Test
    void testTransferUnderLimitUnverifiedSucceeds() {
        TransferRequest request = TransferRequest.builder()
                .fromAccountNumber(unverifiedAccountVnd.getAccountNumber())
                .toAccountNumber(verifiedAccountVnd.getAccountNumber())
                .amount(new BigDecimal("12500000.00")) // 12.5 triệu VND (~500 USD)
                .currency("VND")
                .build();

        TransferResponse response = transferService.transfer(request);

        assertNotNull(response);
        assertEquals("Chuyển tiền thành công", response.getMessage());
        // Số tiền chuyển đổi sang USD phải là 500.00
        assertEquals(new BigDecimal("500.00"), response.getAmountInUsd());
        // Số dư từ tài khoản nguồn giảm 12.5 triệu VND
        assertEquals(new BigDecimal("87500000.00"), response.getFromAccountBalance().setScale(2, RoundingMode.HALF_UP));
        // Số dư tài khoản đích tăng 12.5 triệu VND
        assertEquals(new BigDecimal("212500000.00"), response.getToAccountBalance().setScale(2, RoundingMode.HALF_UP));
    }

    /**
     * Test chuyển khoản trên $1000 USD sẽ BỊ CHẶN (HTTP 403 / ForbiddenException)
     * nếu tài khoản nguồn chưa KYC (kycStatus = UNVERIFIED).
     * $1200 USD = 30,000,000 VND
     */
    @Test
    void testTransferOverLimitUnverifiedFails() {
        TransferRequest request = TransferRequest.builder()
                .fromAccountNumber(unverifiedAccountVnd.getAccountNumber())
                .toAccountNumber(verifiedAccountVnd.getAccountNumber())
                .amount(new BigDecimal("30000000.00")) // 30 triệu VND (~1200 USD)
                .currency("VND")
                .build();

        ForbiddenException exception = assertThrows(ForbiddenException.class, () -> {
            transferService.transfer(request);
        });

        assertEquals("Giao dịch bị từ chối do tài khoản chưa hoàn tất xác minh danh tính eKYC.", exception.getMessage());
    }

    /**
     * Test chuyển khoản trên $1000 USD THÀNH CÔNG nếu tài khoản nguồn đã KYC (kycStatus = VERIFIED).
     * $1200 USD = 30,000,000 VND
     */
    @Test
    void testTransferOverLimitVerifiedSucceeds() {
        TransferRequest request = TransferRequest.builder()
                .fromAccountNumber(verifiedAccountVnd.getAccountNumber())
                .toAccountNumber(unverifiedAccountVnd.getAccountNumber())
                .amount(new BigDecimal("30000000.00")) // 30 triệu VND (~1200 USD)
                .currency("VND")
                .build();

        TransferResponse response = transferService.transfer(request);

        assertNotNull(response);
        assertEquals("Chuyển tiền thành công", response.getMessage());
        assertEquals(new BigDecimal("1200.00"), response.getAmountInUsd());
        assertEquals(new BigDecimal("170000000.00"), response.getFromAccountBalance().setScale(2, RoundingMode.HALF_UP));
    }

    /**
     * Test chuyển tiền không đủ số dư báo lỗi 400 (BusinessException)
     */
    @Test
    void testTransferInsufficientBalanceFails() {
        TransferRequest request = TransferRequest.builder()
                .fromAccountNumber(verifiedAccountUsd.getAccountNumber())
                .toAccountNumber(verifiedAccountVnd.getAccountNumber())
                .amount(new BigDecimal("15000.00")) // Cần 15,000 USD, tài khoản chỉ có 10,000 USD
                .currency("USD")
                .build();

        BusinessException exception = assertThrows(BusinessException.class, () -> {
            transferService.transfer(request);
        });

        assertEquals(400, exception.getCode());
        assertTrue(exception.getMessage().contains("Số dư tài khoản nguồn không đủ"));
    }

    /**
     * Test quy đổi tiền tệ liên thông VND sang USD và EUR sang VND.
     * Chuyển 100 EUR từ ví USD sang tài khoản VND.
     * 100 EUR = 108 USD.
     * 108 USD = 2,700,000 VND.
     */
    @Test
    void testTransferCurrencyConversionRates() {
        TransferRequest request = TransferRequest.builder()
                .fromAccountNumber(verifiedAccountUsd.getAccountNumber()) // USD
                .toAccountNumber(verifiedAccountVnd.getAccountNumber())   // VND
                .amount(new BigDecimal("100.00"))                          // 100 EUR
                .currency("EUR")
                .build();

        TransferResponse response = transferService.transfer(request);

        assertNotNull(response);
        assertEquals("Chuyển tiền thành công", response.getMessage());
        // 100 EUR = 108 USD
        assertEquals(new BigDecimal("108.00"), response.getAmountInUsd());
        // Tài khoản nguồn bị trừ 108 USD
        assertEquals(new BigDecimal("9892.00"), response.getFromAccountBalance().setScale(2, RoundingMode.HALF_UP));
        // Tài khoản đích cộng thêm 108 * 25000 = 2,700,000 VND
        assertEquals(new BigDecimal("202700000.00"), response.getToAccountBalance().setScale(2, RoundingMode.HALF_UP));
    }
}

