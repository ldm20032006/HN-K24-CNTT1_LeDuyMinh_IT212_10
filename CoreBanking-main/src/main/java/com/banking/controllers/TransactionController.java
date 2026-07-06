package com.banking.controllers;

import com.banking.advice.ApiResponse;
import com.banking.models.dto.TransferRequest;
import com.banking.models.dto.TransferResponse;
import com.banking.models.services.TransferService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller xử lý các giao dịch ngân hàng.
 * Yêu cầu xác thực JWT (Bearer Token).
 */
@RestController
@RequestMapping("/api/v1/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final TransferService transferService;

    /**
     * API chuyển tiền giữa hai tài khoản.
     *
     * <p>Các điều kiện cần thỏa mãn:
     * <ul>
     *   <li>Tài khoản nguồn phải tồn tại và có trạng thái ACTIVE</li>
     *   <li>Khách hàng phải có kycStatus = VERIFIED</li>
     *   <li>Số tiền (sau quy đổi) không được vượt $1,000 USD</li>
     *   <li>Tài khoản nguồn phải có đủ số dư</li>
     * </ul>
     *
     * @param request Thông tin chuyển tiền (fromAccount, toAccount, amount, currency)
     * @return Kết quả giao dịch gồm số dư sau khi chuyển của cả hai tài khoản
     */
    @PostMapping("/transfer")
    public ResponseEntity<ApiResponse<TransferResponse>> transfer(
            @Valid @RequestBody TransferRequest request) {

        TransferResponse response = transferService.transfer(request);
        return ResponseEntity.ok(ApiResponse.success(response, "Chuyển tiền thành công"));
    }
}
