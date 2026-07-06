# Prompt History – CoreBanking AI-Assisted Development

> Tài liệu ghi lại toàn bộ các prompt đã sử dụng với AI (Antigravity / Claude) trong quá trình làm bài thi thực hành Core Banking.

---

## Ngày làm: 2026-07-06

---

## Prompt 1 – Đọc project

**Prompt:**
```
C:\Users\Windows\Downloads\Project_212\CoreBanking-main
đọc hết project này cho tôi, liệt kê các file và giải thích từng cái làm gì
```

**AI làm gì:**
- Đọc toàn bộ cây thư mục dự án
- Liệt kê và giải thích: `Customer.java`, `BankAccount.java`, `AuthController.java`, `AuthService.java`, `SecurityConfig.java`, `JwtUtil.java`, `GlobalExceptionHandler.java`, các Repository
- Xác định quan hệ `@ManyToOne` giữa `BankAccount` và `Customer`
- Tóm tắt: đây là Spring Boot + JWT Security + MySQL, đã có sẵn auth và entity cơ bản

---

## Prompt 2 – Đọc kỹ Entity

**Prompt:**
```
đọc kỹ Customer.java và BankAccount.java cho tôi
các field đang có là gì, kiểu dữ liệu gì
tôi cần biết trước khi thêm field mới
```

**AI làm gì:**
- Đọc chi tiết `Customer.java`: `id`, `fullName`, `email`, `password`, `phoneNumber`, `identityNumber`, `dateOfBirth`, `address`, `status` (CustomerStatus enum), `role`
- Đọc `BankAccount.java`: `accountNumber`, `balance` (BigDecimal), `currency`, `accountType` (CHECKING/SAVINGS/CREDIT), `status` (ACTIVE/LOCKED/CLOSED), `createdAt`, `customer` (FK)
- Cảnh báo: Entity dùng Lombok `@Builder` → cần dùng `@Builder.Default` khi thêm field có giá trị mặc định

---

## Prompt 3 – Hiểu luồng Security

**Prompt:**
```
SecurityConfig.java đang permit những endpoint nào
API mới tôi tạo /api/v1/transactions/transfer có cần thêm gì vào security không
```

**AI làm gì:**
- Đọc `SecurityConfig.java`: chỉ `/api/v1/auth/**` là `permitAll()`, còn lại đều `authenticated()`
- **Kết luận:** API `/api/v1/transactions/transfer` sẽ tự động yêu cầu JWT, **không cần sửa SecurityConfig**
- Giải thích luồng: `Request → JwtAuthenticationFilter → extractUsername → loadUserByUsername → SecurityContextHolder`

---

## Prompt 4 – Lên kế hoạch làm bài

**Prompt:**
```
đây là đề bài của tôi (SRS.md)
hãy lập kế hoạch chi tiết cần làm gì, tạo/sửa file nào
chia thành từng bước nhỏ, đừng làm gì hết, chỉ lên kế hoạch thôi
```

**AI làm gì:**
- Đọc `SRS.md`, phân tích 3 nhiệm vụ
- Lập implementation plan: danh sách 5 file mới + 5 file sửa
- Chú ý: thêm field vào `Customer.java` **chỉ append**, không xóa field cũ
- Chiến lược: tạo `ForbiddenException` riêng biệt thay vì dùng chung `BusinessException`
- Trình bày rõ logic: giao dịch ≤ $1,000 → không cần KYC; > $1,000 → phải VERIFIED

---

## Prompt 5 – Viết file SRS (Nhiệm vụ 1)

**Prompt:**
```
viết vào requirements.md luồng kiểm tra eKYC và mức giao dịch
dạng sơ đồ chữ (ASCII), có rẽ nhánh rõ ràng
thêm bảng KycStatus, bảng tỷ giá quy đổi
```

**AI làm gì:**
- Viết luồng eKYC: `Đăng ký → validate CMND → kiểm tra tuổi ≥ 18 → lưu UNVERIFIED`
- Viết luồng giao dịch 7 bước với đầy đủ nhánh và HTTP status code
- Bảng `KycStatus`: UNVERIFIED / PENDING / VERIFIED + mô tả
- Bảng tỷ giá: `1 USD = 25,000 VND`, `1 EUR = 1.08 USD`
- Thêm bảng rubric 100 điểm vào cuối tài liệu

---

## Prompt 6 – Tạo Enum mới (Nhiệm vụ 2)

**Prompt:**
```
tạo 2 file enum trong package com.banking.models.constant

1. KycStatus: UNVERIFIED, PENDING, VERIFIED
   giải thích: UNVERIFIED là mặc định khi mới đăng ký
   VERIFIED mới được giao dịch trên 1000$

2. TransactionLevel: BASIC, STANDARD, PREMIUM
thêm comment javadoc cho mỗi giá trị
```

**AI làm gì:**
- Tạo `KycStatus.java` với Javadoc chi tiết từng trạng thái
- Tạo `TransactionLevel.java` với Javadoc mô tả mức hạn mức
- Đặt đúng package `com.banking.models.constant` (cùng chỗ với `CustomerStatus.java` có sẵn)

---

## Prompt 7 – Sửa Entity Customer (Nhiệm vụ 2)

**Prompt:**
```
sửa Customer.java, thêm 3 field ở cuối:
- kycStatus (KycStatus enum), mặc định UNVERIFIED
- transactionLimit (BigDecimal), mặc định 1000.00
- transactionLevel (TransactionLevel enum), mặc định STANDARD

QUAN TRỌNG: không được xóa hay sửa field nào đang có
dùng @Builder.Default cho giá trị mặc định
cập nhật AuthService set kycStatus = UNVERIFIED khi register
```

**AI làm gì:**
- Thêm import `KycStatus`, `TransactionLevel`, `BigDecimal` vào `Customer.java`
- Append 3 field mới với `@Enumerated(EnumType.STRING)`, `@Column`, `@Builder.Default`
- Giữ nguyên hoàn toàn 9 field cũ
- Sửa `AuthService.register()`: explicit set `customer.setKycStatus(KycStatus.UNVERIFIED)`

---

## Prompt 8 – Viết TransferService (Nhiệm vụ 3)

**Prompt:**
```
tạo TransferService.java xử lý logic chuyển tiền:

1. tìm tài khoản nguồn theo accountNumber → 404 nếu không có
2. tìm tài khoản đích → 404 nếu không có
3. kiểm tra tài khoản nguồn ACTIVE → 403 nếu không
4. quy đổi amount về USD (VND chia 25000, EUR nhân 1.08)
5. nếu amountUSD > 1000 VÀ kycStatus != VERIFIED → throw ForbiddenException
   message phải là: "Giao dịch bị từ chối do tài khoản chưa hoàn tất xác minh danh tính eKYC."
6. kiểm tra số dư đủ → 400 nếu thiếu
7. thực hiện chuyển tiền, lưu 2 tài khoản

dùng @Transactional
nếu amount <= 1000 thì không cần check KYC nhé
```

**AI làm gì:**
- Tạo `TransferService.java` với đầy đủ 7 bước logic, `@Transactional`
- Tách 2 method phụ: `convertToUsd()` và `convertCurrency()` để code sạch
- Đúng message 403 theo yêu cầu đề bài
- Logic: `if (amountInUsd > 1000) { if (kycStatus != VERIFIED) throw ForbiddenException; }`

---

## Prompt 9 – Tạo Controller, DTO, sửa Repository (Nhiệm vụ 3)

**Prompt:**
```
tạo nốt các file còn lại:

1. TransferRequest.java: fromAccountNumber, toAccountNumber, amount, currency (VND/USD/EUR)
   thêm validation annotation đầy đủ

2. TransferResponse.java: trả về số dư 2 tài khoản sau giao dịch, amountInUsd

3. TransactionController.java: POST /api/v1/transactions/transfer
   dùng @Valid, delegate sang TransferService

4. BankAccountRepository.java: thêm method tìm theo accountNumber
```

**AI làm gì:**
- `TransferRequest.java`: `@NotBlank`, `@NotNull`, `@DecimalMin("0.01")`, `@Pattern(VND|USD|EUR)`
- `TransferResponse.java`: đủ thông tin giao dịch + số dư sau chuyển
- `TransactionController.java`: gọn, sạch, có Javadoc
- `BankAccountRepository`: thêm `Optional<BankAccount> findByAccountNumber(String accountNumber)`
- **Build SUCCESSFUL** lần 1: 19s

---

## Prompt 10 – Xử lý Exception & Console sạch (Nhiệm vụ 3)

**Prompt:**
```
sửa GlobalExceptionHandler.java:
1. tạo ForbiddenException.java (extends RuntimeException)
2. thêm handler cho ForbiddenException → trả về HTTP 403
3. thêm @Slf4j, tất cả handler chỉ log.warn() message thôi
   KHÔNG để Spring tự in StackTrace ra console
4. fix validation error dùng tên field thay vì tên object

console phải sạch, không có lỗi rác khi gọi API bị 403
```

**AI làm gì:**
- Tạo `ForbiddenException.java` trong package `com.banking.exceptions`
- Thêm `@Slf4j` vào `GlobalExceptionHandler`
- Tất cả handler: `log.warn("[X] {}", ex.getMessage())` – **không** gọi `printStackTrace()`
- `ForbiddenException` handler → `ResponseEntity.status(403).body(ApiResponse.error(403, message))`
- Fix `MethodArgumentNotValidException`: dùng `FieldError.getField()` thay vì `getObjectName()`
- **Build SUCCESSFUL** lần 2: 11s ✅

---

## Prompt 11 – Điền nội dung vào SRS.md

**Prompt:**
```
Điền nội dung chi tiết cho SRS.md: viết luồng eKYC và luồng kiểm tra hạn mức giao dịch chuyển tiền quốc tế kèm theo bảng Enum KycStatus, TransactionLevel, tỷ giá quy đổi định sẵn và đặc tả API.
```

**AI làm gì:**
- Viết đầy đủ sơ đồ chữ (ASCII) cho hai luồng nghiệp vụ đăng ký KYC và chuyển tiền quốc tế trong `SRS.md`.
- Đặc tả chi tiết các trạng thái KYC (UNVERIFIED, PENDING, VERIFIED) và hạn mức giao dịch (BASIC, STANDARD, PREMIUM).
- Thống kê tỷ giá quy đổi sang USD (1 USD = 25,000 VND, 1 EUR = 1.08 USD).

---

## Prompt 12 – Bổ sung unit tests cho hệ thống

**Prompt:**
```
Bổ sung unit tests trong CoreBankingApplicationTests.java để tự động kiểm tra các trường hợp chuyển tiền quốc tế: dưới $1,000 không cần KYC, trên $1,000 yêu cầu KYC VERIFIED, xử lý lỗi không đủ số dư, quy đổi chéo tiền tệ.
```

**AI làm gì:**
- Viết 5 test cases chi tiết: `testTransferUnderLimitUnverifiedSucceeds`, `testTransferOverLimitUnverifiedFails`, `testTransferOverLimitVerifiedSucceeds`, `testTransferInsufficientBalanceFails`, và `testTransferCurrencyConversionRates`.
- Sử dụng `@SpringBootTest` kết hợp `@Autowired` service và repository để chạy tích hợp, tự động dọn dẹp data sau mỗi test case.

---

## Tổng kết kỹ năng AI sử dụng

### Đọc hiểu Base Code
- AI đọc toàn bộ 15+ file trước khi code
- Hiểu quan hệ giữa `Customer ↔ BankAccount` (ManyToOne)
- Hiểu security flow: JWT → `JwtAuthenticationFilter` → `CustomUserDetailsService`

### Chia nhỏ task an toàn (Context Management)
- Tạo enum mới tách biệt, không sửa enum cũ
- Thêm field vào Entity mà không xóa field hiện có
- Dùng `@Builder.Default` đúng cách để tránh lỗi JPA

### Logic nghiệp vụ đúng
- Quy đổi tiền tệ: `VND ÷ 25,000 = USD`, `EUR × 1.08 = USD`
- Kiểm tra hạn mức chỉ khi `amountInUSD > 1,000`
- Exception message khớp với đề bài

### Xử lý Exception sạch
- `ForbiddenException` → HTTP 403 riêng biệt
- `@Slf4j` + log.warn() thay vì print stacktrace
- Console không in lỗi rác

---

## Files tạo/sửa

| File | Hành động |
|---|---|
| `requirements.md` | SỬA – viết SRS đầy đủ |
| `SRS.md` | SỬA – điền đặc tả yêu cầu chi tiết (eKYC & Hạn mức chuyển tiền) |
| `KycStatus.java` | MỚI |
| `TransactionLevel.java` | MỚI |
| `Customer.java` | SỬA – thêm 3 field mới |
| `AuthService.java` | SỬA – set kycStatus=UNVERIFIED khi register |
| `ForbiddenException.java` | MỚI |
| `TransferRequest.java` | MỚI |
| `TransferResponse.java` | MỚI |
| `TransferService.java` | MỚI |
| `TransactionController.java` | MỚI |
| `BankAccountRepository.java` | SỬA – thêm findByAccountNumber() |
| `GlobalExceptionHandler.java` | SỬA – thêm ForbiddenException handler, @Slf4j |
| `CoreBankingApplicationTests.java` | SỬA – viết bộ unit tests kiểm định nghiệp vụ chuyển khoản và eKYC |
| `Prompt_History.md` | MỚI – cập nhật nhật ký AI |

