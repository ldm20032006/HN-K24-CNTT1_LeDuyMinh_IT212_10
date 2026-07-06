package com.banking.models.entities;

import com.banking.models.constant.CustomerStatus;
import com.banking.models.constant.KycStatus;
import com.banking.models.constant.TransactionLevel;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "customers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(name = "email", unique = true, length = 100)
    private String email;

    @Column(name = "password" , length = 100)
    private String password;

    @Column(name = "phone_number", unique = true, nullable = false, length = 20)
    private String phoneNumber;

    @Column(name = "identity_number", unique = true, nullable = false, length = 20)
    private String identityNumber; // Số CMND/CCCD

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "address", length = 255)
    private String address;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CustomerStatus status;

    private String role; // CUSTOMER,ADMIN...

    // eKYC: trạng thái xác minh danh tính – mặc định PENDING khi đăng ký
    @Enumerated(EnumType.STRING)
    @Column(name = "kyc_status", nullable = false, length = 20)
    @Builder.Default
    private KycStatus kycStatus = KycStatus.UNVERIFIED;

    // Hạn mức giao dịch tối đa (USD) – mặc định $1000 (STANDARD)
    @Column(name = "transaction_limit", precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal transactionLimit = new BigDecimal("1000.00");

    // Mức giao dịch tương ứng với hạn mức
    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_level", length = 20)
    @Builder.Default
    private TransactionLevel transactionLevel = TransactionLevel.STANDARD;

}