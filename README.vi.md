# SmashBook — Hệ Thống Quản Lý & Đặt Sân Cầu Lông (REST API + Demo UI)

[![CI Build & Test](https://github.com/LeeAnhs06/badminton-booking-api/actions/workflows/ci.yml/badge.svg)](https://github.com/LeeAnhs06/badminton-booking-api/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4.5-brightgreen)
![MySQL](https://img.shields.io/badge/MySQL-8.0-blue)
![Redis](https://img.shields.io/badge/Redis-7-red)
![License](https://img.shields.io/badge/License-MIT-lightgrey)

> **Ngôn ngữ:** [English](README.md) | Tiếng Việt

Hệ thống Backend RESTful API và giao diện Web Demo tương tác cho nghiệp vụ **Tìm kiếm sân cầu lông, Kiểm tra khung giờ trống theo thời gian thực, Đặt sân an toàn đồng thời (Concurrency-Safe), Thanh toán và Quản trị vận hành sân**, được xây dựng bằng **Java 21** và **Spring Boot 3.4**.

---

## Điểm Nhấn Kỹ Thuật Nổi Bật

- **Chống đặt trùng lịch khi nhiều người đặt cùng lúc (Concurrency Control)**: Sử dụng **Pessimistic Write Lock (`PESSIMISTIC_WRITE`)** trên bản ghi sân trong transaction (`@Transactional`) giúp tuần tự hóa các yêu cầu đặt sân đồng thời cho cùng sân, ngày và khung giờ — đảm bảo **không bao giờ xảy ra double-booking** (đã kiểm chứng bằng bài test đa luồng `ConcurrencyBookingIntegrationTest`).
- **Xác thực JWT Access/Refresh Token & Thu hồi Token qua Redis**: Phân tách rõ ràng `ACCESS` và `REFRESH` token bằng claim `token_type`, hỗ trợ xoay vòng (rotation) refresh token chống dùng lại (replay attack), và lưu token đã logout vào **Redis** theo đúng thời gian sống còn lại (TTL) — kèm cơ chế fallback in-memory khi chạy chế độ `demo`/`test`.
- **Kiểm tra lịch trống không bị N+1 Query & Tính giá linh hoạt**: Truy vấn toàn bộ khung giờ đã đặt của sân theo ngày chỉ trong 1 câu query (`AVAILABLE`, `BOOKED`, `PAST`, `UNAVAILABLE`) và tự động tính tổng tiền theo thời lượng thực tế (`pricePerHour * slotDuration`).
- **Quản lý Database Migration bằng Flyway**: Phiên bản hóa schema bằng **Flyway** (`V1__init_schema.sql`, `V2__seed_time_slots.sql`), tương thích cả **MySQL 8.0** (Production/Docker) và **H2 chế độ MySQL** (chạy Demo tức thì & CI Test).
- **Spring AOP Logging & Audit Trail**: Tự động đo thời gian thực thi tầng Service và ghi nhận audit log cho luồng đặt sân (`LoggingAspect`).
- **Tích hợp sẵn Web Demo UI & Swagger OpenAPI 3**: Mở giao diện đặt sân trực quan ngay tại `/` và tài liệu API tương tác tại `/swagger-ui.html`.

---

## Kiến Trúc Hệ Thống

```mermaid
flowchart LR
    Client["Web Demo UI / Swagger / API Client"] --> Security["Spring Security + JWT Filter"]
    Security --> Controllers["REST Controllers (/api/v1/**)"]
    Controllers --> Aspect["AOP Logging & Audit Aspect"]
    Controllers --> Services["Business Services (@Transactional)"]
    Services --> DB[("MySQL 8 / H2 + Flyway")]
    Services --> Redis[("Redis (Token Blacklist & OTP TTL)")]
    Services --> Cloudinary["Cloudinary (Ảnh sân cầu lông)"]
    Services --> SMTP["SMTP Mail (Gửi OTP quên mật khẩu)"]
```

---

## Công Nghệ Sử Dụng

| Thành phần | Công nghệ |
| :--- | :--- |
| Ngôn ngữ & Runtime | Java 21 |
| Framework | Spring Boot 3.4.5 (Web, Security, Data JPA, Validation, AOP, Actuator) |
| Cơ sở dữ liệu & Migration | MySQL 8.0, H2 (Demo/Test), Flyway |
| Cache & Token Store | Redis 7 (JWT Blacklist & OTP TTL 5 phút, có fallback in-memory) |
| Bảo mật | JJWT 0.12.6 (HMAC-SHA256 Access + Refresh Token Rotation) |
| Lưu trữ ảnh & Email | Cloudinary SDK, Spring Mail (SMTP) |
| Tài liệu API | Springdoc OpenAPI 3 / Swagger UI (`2.8.6`) |
| Kiểm thử | JUnit 5, Mockito, Spring MockMvc, Multi-threaded Concurrency Test |
| DevOps & CI/CD | Docker, Docker Compose, GitHub Actions CI |

---

## Hướng Dẫn Chạy Nhanh

### Cách 1: Chạy Demo Ngay Lập Tức (Không cần cài MySQL/Redis)

Chỉ cần **JDK 21** (tự động khởi tạo H2 DB, Flyway migration, dữ liệu mẫu và Web Demo UI):

```powershell
.\gradlew.bat bootRun
```

(Trên Linux/macOS dùng `./gradlew bootRun`)

Sau đó truy cập:
- **Web Demo UI trực quan**: http://localhost:8080
- **Swagger UI (Thử nghiệm API)**: http://localhost:8080/swagger-ui.html
- **Actuator Health Check**: http://localhost:8080/actuator/health

#### Tài Khoản Demo Có Sẵn (Profile `demo`)

| Vai trò | Username | Mật khẩu | Quyền hạn chính |
| :--- | :--- | :--- | :--- |
| `CUSTOMER` | `customer` | `Customer@123` | Tìm sân, đặt sân, thanh toán, hủy lịch, quản lý hồ sơ |
| `MANAGER` | `manager` | `Manager@123` | Duyệt/từ chối/hoàn tất đơn đặt sân, quản lý sân & khung giờ, xem thống kê |
| `ADMIN` | `admin` | `Admin@123` | Toàn quyền hệ thống + quản lý người dùng, phân quyền, khóa/mở tài khoản |

---

### Cách 2: Chạy Đầy Đủ Với Docker Compose (MySQL 8 + Redis 7)

1. Tạo file `.env` từ mẫu:
   ```bash
   cp .env.example .env
   ```
2. Build và khởi chạy toàn bộ stack:
   ```bash
   docker compose up --build -d
   ```

---

## Danh Sách API Chính

### Xác thực (`/api/v1/auth`)
- `POST /api/v1/auth/register` — Đăng ký tài khoản khách hàng
- `POST /api/v1/auth/login` — Đăng nhập nhận Access Token & Refresh Token
- `POST /api/v1/auth/refresh` — Cấp lại cặp token mới (thu hồi refresh token cũ)
- `POST /api/v1/auth/logout` — Đăng xuất và đưa token vào Redis Blacklist
- `POST /api/v1/auth/forgot-password` — Tạo mã OTP 6 số (hiệu lực 5 phút)
- `POST /api/v1/auth/reset-password` — Xác thực OTP và đặt lại mật khẩu

### Tra cứu Sân & Khung giờ (`/api/v1`)
- `GET /api/v1/courts` — Tìm kiếm, lọc (`keyword`, `courtType`, `minPrice`, `maxPrice`, `availableOnly`), sắp xếp & phân trang
- `GET /api/v1/courts/{id}?date=YYYY-MM-DD` — Chi tiết sân & trạng thái từng khung giờ (`AVAILABLE`, `BOOKED`, `PAST`, `UNAVAILABLE`)
- `GET /api/v1/time-slots` — Danh sách khung giờ hoạt động

### Khách hàng (`/api/v1/customer`)
- `GET /api/v1/customer/profile` · `PUT /api/v1/customer/profile` · `PUT /api/v1/customer/profile/change-password`
- `POST /api/v1/customer/bookings` — Đặt sân (có khóa chống đặt trùng lịch)
- `GET /api/v1/customer/bookings/my-bookings` — Lịch sử đặt sân cá nhân (phân trang, lọc theo trạng thái)
- `GET /api/v1/customer/bookings/{id}` — Chi tiết đơn đặt sân (kiểm tra quyền sở hữu)
- `PUT /api/v1/customer/bookings/{id}/cancel` — Hủy đơn đặt sân (tự động đánh dấu hoàn tiền nếu đã thanh toán)
- `POST /api/v1/customer/bookings/{id}/pay` — Thanh toán đơn đặt sân (`CASH`, `BANK_TRANSFER`, `VNPAY`)

### Quản lý & Admin (`/api/v1/manager`, `/api/v1/admin`)
- `GET /api/v1/manager/bookings` — Danh sách tất cả đơn đặt sân (lọc theo trạng thái, sân, ngày, từ khóa)
- `PUT /api/v1/manager/bookings/{id}/approve` · `reject` · `complete`
- `POST /api/v1/manager/courts` · `PUT /api/v1/manager/courts/{id}` · `DELETE /api/v1/manager/courts/{id}`
- `POST /api/v1/manager/courts/{courtId}/images` · `DELETE /api/v1/manager/courts/{courtId}/images/{imageId}`
- `POST /api/v1/manager/time-slots` · `PUT /api/v1/manager/time-slots/{id}`
- `GET /api/v1/manager/dashboard/stats` — Thống kê doanh thu, đơn đặt sân và top sân nổi bật
- `GET /api/v1/admin/users` · `search` · `/{id}` · `PATCH /{id}/role` · `PATCH /{id}/status` · `DELETE /{id}`

---

## Chạy Kiểm Thử (Tests)

Bộ test bao gồm **Unit Test** (Mockito), **Integration Test** luồng nghiệp vụ & phân quyền RBAC (MockMvc + H2 + Flyway), và **Concurrency Test** đa luồng chống đặt trùng sân:

```powershell
.\gradlew.bat test --no-daemon
```

---

## Giấy Phép

Dự án phát hành theo giấy phép [MIT License](LICENSE).
