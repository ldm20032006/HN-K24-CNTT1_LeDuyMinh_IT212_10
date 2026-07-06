package com.banking.models.repositories;

import com.banking.models.entities.BankAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BankAccountRepository extends JpaRepository<BankAccount, Long> {

    // Tìm tài khoản theo số tài khoản – dùng trong API chuyển tiền
    Optional<BankAccount> findByAccountNumber(String accountNumber);
}
