# CoreBanking System – Software Requirements Specification (SRS)

## 1. Tổng quan hệ thống

Hệ thống Core Banking cung cấp các API quản lý tài khoản ngân hàng, xác minh danh tính khách hàng (eKYC) và thực hiện giao dịch chuyển tiền quốc tế có kiểm tra hạn mức.

---

## 2. Luồng xử lý eKYC (Nhiệm vụ 1 – Tư duy Phân tích)

### 2.1 Mô tả

Khi khách hàng đăng ký tài khoản, hệ thống cần thiết lập trạng thái xác minh danh tính (eKYC). Trạng thái eKYC ảnh hưởng trực tiếp đến khả năng thực hiện các giao dịch chuyển tiền quốc tế giá trị lớn.

### 2.2 Luồng kiểm tra rẽ nhánh khi đăng ký khách hàng (eKYC)

```
[Khách hàng gửi RegisterRequest]
         |
         v
[Kiểm tra Email đã tồn tại?]
    |           |
   CÓ          KHÔNG
    |           |
[400 Error]    v
        [Validate CMND/CCCD hợp lệ (9-12 chữ số)?]
                    |               |
                  KHÔNG            CÓ
                    |               |
               [400 Error]          v
                        [Kiểm tra ngày sinh hợp lệ?]
                                |           |
                              KHÔNG         CÓ
                                |           |
                           [400 Error]      v
                                    [Lưu Customer với kycStatus = UNVERIFIED]
                                            |
                                            v
                                    [201 Created – Đăng ký thành công]
```

### 2.3 Trạng thái KYC (KycStatus Enum)

| Trạng thái | Ý nghĩa |
|---|---|
| `UNVERIFIED` | Mới đăng ký, chưa gửi yêu cầu xác thực KYC (Mặc định khi đăng ký) |
| `PENDING` | Đã nộp hồ sơ hoặc đang trong quá trình chờ xét duyệt |
| `VERIFIED` | Đã xác minh danh tính thành công – được phép thực hiện giao dịch trên $1,000 |

---

## 3. Luồng kiểm tra mức giao dịch (Nhiệm vụ 1 – Tư duy Phân tích)

### 3.1 Mô tả

Khi thực hiện chuyển tiền quốc tế, hệ thống sẽ tự động kiểm tra trạng thái KYC và số tiền quy đổi sang USD để quyết định cho phép hay chặn giao dịch. Hạn mức tự do (không cần KYC xác thực) là **$1,000 USD** sau quy đổi. Mọi giao dịch vượt quá mức này bắt buộc người gửi phải có trạng thái KYC là **VERIFIED**.

### 3.2 Luồng kiểm tra rẽ nhánh mức giao dịch chuyển tiền quốc tế

```
[Khách hàng gửi POST /api/v1/transactions/transfer]
        {fromAccountNumber, toAccountNumber, amount, currency}
                          |
                          v
        [Tìm tài khoản nguồn theo accountNumber?]
                 |                   |
            KHÔNG TỒN TẠI         TỒN TẠI
                 |                   |
            [404 Not Found]          v
                     [Tài khoản nguồn có status = ACTIVE?]
                             |               |
                           KHÔNG             CÓ
                             |               |
                     [403 Forbidden]          v
                     ("Tài khoản bị khóa")
                                     [Quy đổi amount về USD]
                                     - VND: amount / 25,000
                                     - EUR: amount * 1.08
                                     - USD: giữ nguyên
                                             |
                                             v
                                     [Số tiền quy đổi USD > $1,000?]
                                      |              |
                                     CÓ            KHÔNG
                                      |              |
                [Customer có kycStatus = VERIFIED?]  |
                 |                     |             |
               KHÔNG                  CÓ             |
                 |                     |             |
          [403 Forbidden]              |             |
          ("Chưa hoàn tất eKYC")       |             |
                 \                     /             /
                  \-------------------+-------------/
                                      |
                                      v
                          [Số dư tài khoản nguồn đủ?]
                              |               |
                            KHÔNG             CÓ
                              |               |
                       [400 Bad Request]      v
                      ("Số dư không đủ")  [Thực hiện giao dịch]
                                          - Trừ tài khoản nguồn
                                          - Cộng tài khoản đích (quy đổi)
                                                  |
                                                  v
                                          [200 OK – Thành công]
```

### 3.3 Mức giao dịch (TransactionLevel Enum)

| Mức | Hạn mức (USD) | Ý nghĩa |
|---|---|---|
| `BASIC` | ≤ $500 | Giao dịch cơ bản |
| `STANDARD` | ≤ $1,000 | Giao dịch tiêu chuẩn (mặc định) |
| `PREMIUM` | > $1,000 | Giao dịch cao cấp (yêu cầu KYC VERIFIED) |

### 3.4 Tỷ giá quy đổi định sẵn

| Loại tiền tệ | Quy đổi sang USD | Công thức tính toán |
|---|---|---|
| VND | 1 USD = 25,000 VND | `amountInUsd = amount / 25,000` |
| EUR | 1 EUR = 1.08 USD | `amountInUsd = amount * 1.08` |
| USD | Giữ nguyên | `amountInUsd = amount` |

---

## 4. Yêu cầu API

### 4.1 Đăng ký tài khoản (Register)

- **Endpoint**: `POST /api/v1/auth/register`
- **Body (JSON)**: `RegisterRequest` (fullName, email, password, phoneNumber, identityNumber, dateOfBirth, address)
- **Hành vi**: Kiểm tra email, định dạng số CMND/CCCD, tuổi tác. Đăng ký mặc định lưu trạng thái KYC là `UNVERIFIED`.
- **Phản hồi**: `201 Created` khi thành công.

### 4.2 Chuyển tiền quốc tế (Transfer)

- **Endpoint**: `POST /api/v1/transactions/transfer`
- **Headers**: `Authorization: Bearer <JWT_TOKEN>`
- **Body (JSON)**: `TransferRequest` (fromAccountNumber, toAccountNumber, amount, currency)
- **Hành vi**:
  - Xác thực người dùng thông qua JWT token.
  - Kiểm tra tài khoản nguồn hoạt động (ACTIVE).
  - Quy đổi số tiền giao dịch về USD.
  - Nếu giao dịch lớn hơn $1,000 USD: Yêu cầu KYC người gửi là `VERIFIED`. Nếu không, chặn giao dịch và trả về mã lỗi 403.
  - Kiểm tra số dư tài khoản.
  - Chuyển tiền và ghi nhận số dư mới.
- **Phản hồi**:
  - `200 OK` đi kèm `TransferResponse` khi thành công.
  - `400 Bad Request` khi dữ liệu validate lỗi hoặc số dư không đủ.
  - `403 Forbidden` khi tài khoản nguồn bị khóa hoặc không đủ điều kiện eKYC (Chưa xác minh).
  - `404 Not Found` khi không tìm thấy tài khoản.
