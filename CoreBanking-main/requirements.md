# CoreBanking System – Software Requirements Specification (SRS)

## 1. Tổng quan hệ thống

Hệ thống Core Banking cung cấp các API quản lý tài khoản ngân hàng, xác minh danh tính khách hàng (eKYC) và thực hiện giao dịch chuyển tiền có kiểm tra hạn mức.

---

## 2. Luồng xử lý eKYC (Nhiệm vụ 1 – Tư duy Phân tích)

### 2.1 Mô tả

Khi khách hàng đăng ký tài khoản, hệ thống cần xác minh danh tính (eKYC). Trạng thái eKYC ảnh hưởng trực tiếp đến khả năng thực hiện giao dịch.

### 2.2 Luồng kiểm tra rẽ nhánh eKYC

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
                        [Kiểm tra tuổi >= 18?]
                                |           |
                              KHÔNG         CÓ
                                |           |
                           [400 Error]      v
                                    [Lưu Customer với kycStatus = PENDING]
                                            |
                                            v
                                    [201 Created – Đăng ký thành công]
```

### 2.3 Trạng thái KYC (KycStatus Enum)

| Trạng thái | Ý nghĩa |
|---|---|
| `PENDING` | Mới đăng ký, chờ xét duyệt |
| `VERIFIED` | Đã xác minh – được phép giao dịch |
| `REJECTED` | Bị từ chối – không được giao dịch |

---

## 3. Luồng kiểm tra mức giao dịch (Nhiệm vụ 1 – Tư duy Phân tích)

### 3.1 Mô tả

Khi thực hiện chuyển tiền, hệ thống kiểm tra tuần tự các điều kiện bảo mật trước khi cho phép giao dịch. Hạn mức tối đa là **$1,000 USD** sau quy đổi.

### 3.2 Luồng kiểm tra rẽ nhánh mức giao dịch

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
                                    [Customer của tài khoản nguồn có kycStatus = VERIFIED?]
                                                |                   |
                                              KHÔNG                 CÓ
                                                |                   |
                                        [403 Forbidden]             v
                                        ("KYC chưa xác thực")
                                                        [Quy đổi amount về USD]
                                                        - VND: amount / 25,000
                                                        - EUR: amount × 1.08
                                                        - USD: giữ nguyên
                                                                |
                                                                v
                                                    [amountInUSD <= 1,000?]
                                                        |           |
                                                      KHÔNG         CÓ
                                                        |           |
                                                [403 Forbidden]     v
                                                ("Vượt hạn mức")
                                                            [Số dư tài khoản nguồn đủ?]
                                                                |           |
                                                              KHÔNG         CÓ
                                                                |           |
                                                          [400 Bad Request]  v
                                                          ("Số dư không đủ")
                                                                    [Thực hiện giao dịch]
                                                                    - Trừ số dư tài khoản nguồn
                                                                    - Cộng số dư tài khoản đích
                                                                    (quy đổi sang currency đích)
                                                                            |
                                                                            v
                                                                    [200 OK – Chuyển tiền thành công]
```

### 3.3 Mức giao dịch (TransactionLevel Enum)

| Mức | Hạn mức (USD) | Ý nghĩa |
|---|---|---|
| `BASIC` | ≤ $500 | Giao dịch cơ bản |
| `STANDARD` | ≤ $1,000 | Giao dịch tiêu chuẩn (mặc định) |
| `PREMIUM` | > $1,000 | Giao dịch cao cấp (cần phê duyệt đặc biệt) |

### 3.4 Tỷ giá quy đổi

| Từ | Sang USD | Tỷ giá |
|---|---|---|
| VND | USD | 1 USD = 25,000 VND |
| EUR | USD | 1 EUR = 1.08 USD |
| USD | USD | Giữ nguyên |

---

## 4. Yêu cầu API

### 4.1 Đăng ký tài khoản

- **Endpoint**: `POST /api/v1/auth/register`
- **Input**: `RegisterRequest` (fullName, email, password, phoneNumber, identityNumber, dateOfBirth, address)
- **Output**: `201 Created`

### 4.2 Đăng nhập

- **Endpoint**: `POST /api/v1/auth/login`
- **Input**: `AuthRequest` (email, password)
- **Output**: `{ "token": "JWT..." }`

### 4.3 Chuyển tiền

- **Endpoint**: `POST /api/v1/transactions/transfer`
- **Yêu cầu**: JWT Token (Bearer)
- **Input**: `TransferRequest` (fromAccountNumber, toAccountNumber, amount, currency)
- **Output**: `200 OK` với thông tin giao dịch
- **Các lỗi có thể**:
  - `403 Forbidden` – Tài khoản bị khóa / KYC chưa xác thực / Vượt hạn mức $1,000
  - `400 Bad Request` – Số dư không đủ / Dữ liệu không hợp lệ
  - `404 Not Found` – Tài khoản không tồn tại

---

## 5. Rubric đánh giá

| Tiêu chí | Mô tả | Điểm |
|---|---|---|
| **Tư duy Phân tích (SRS)** | File SRS có chỉ ra được luồng kiểm tra rẽ nhánh cho quy định eKYC và mức giao dịch hợp lý không | 20 |
| **Kỹ năng Điều hướng AI** | Sinh viên có biết dùng AI đọc hiểu Base Code hiện tại không? Có chè nhỏ task thêm Enum và sửa Entity an toàn không? | 30 |
| **Chất lượng Code AI sinh ra** | Các Entity map đúng. API Cốt lõi thực hiện đúng logic kiểm tra hạn mức $1000 và quy đổi tiền tệ theo yêu cầu. Không phá hỏng cấu trúc cũ | 35 |
| **Xử lý Lỗi & Tối ưu** | Có xử lý được Exception hợp lý (HTTP 403) và console dọn dẹp sạch sẽ ở Nhiệm vụ 3 | 15 |
| **TỔNG** | | **100** |
