# Spring Blog API

[![CI](https://github.com/vanphi1207/spring-blog-be/actions/workflows/ci.yml/badge.svg)](https://github.com/vanphi1207/spring-blog-be/actions/workflows/ci.yml)

REST API cho nền tảng blog **nhiều tác giả**, xây bằng Spring Boot 4 và Java 21: xác thực JWT kèm refresh token xoay vòng, phân quyền, kiểm duyệt bài viết, bình luận, lượt thích và upload ảnh qua Cloudinary.

## Mục lục

- [Tính năng](#tính-năng)
- [Công nghệ](#công-nghệ)
- [Kiến trúc](#kiến-trúc)
- [Bắt đầu nhanh](#bắt-đầu-nhanh)
- [Cấu hình](#cấu-hình)
- [Tham chiếu API](#tham-chiếu-api)
- [Xác thực và bảo mật](#xác-thực-và-bảo-mật)
- [Cơ sở dữ liệu](#cơ-sở-dữ-liệu)
- [Kiểm thử và CI](#kiểm-thử-và-ci)
- [Vận hành](#vận-hành)
- [Cấu trúc dự án](#cấu-trúc-dự-án)
- [Giới hạn đã biết](#giới-hạn-đã-biết)

## Tính năng

- **Tài khoản:** đăng ký, xác thực email, quên và đổi mật khẩu, hồ sơ và ảnh đại diện.
- **Bài viết:** bản nháp, đăng, gỡ, slug tiếng Việt, thời gian đọc, lượt xem, bài liên quan, tìm kiếm theo tiêu đề và tóm tắt.
- **Phân loại:** category và tag (tối đa 10 tag mỗi bài).
- **Tác giả:** trang hồ sơ công khai và danh sách bài của từng người.
- **Tương tác:** bình luận, trả lời một cấp, thích bài viết.
- **Kiểm duyệt:** admin ẩn, bỏ ẩn hoặc xóa bài; xóa bình luận; quản lý user.
- **Bảo mật:** RBAC, thu hồi token, phát hiện dùng lại refresh token, rate limit.
- **Vận hành:** Flyway, Docker Compose, health check, OpenAPI, CI.

## Công nghệ

| Lớp | Công nghệ |
| --- | --- |
| Ngôn ngữ, framework | Java 21, Spring Boot 4.0.3 |
| Bảo mật | Spring Security (OAuth2 Resource Server), JWT HS512, BCrypt |
| Dữ liệu | Spring Data JPA, Hibernate, MySQL 8, Flyway |
| Ánh xạ, sinh mã | MapStruct, Lombok |
| Dịch vụ ngoài | Cloudinary, SMTP |
| Tài liệu, giám sát | springdoc-openapi, Spring Boot Actuator |
| Kiểm thử | JUnit 5, Mockito, Testcontainers |
| Đóng gói | Maven Wrapper, Docker, GitHub Actions |

## Kiến trúc

### Tổng quan hệ thống

```mermaid
flowchart LR
    Client(["Web / Mobile client"])
    Proxy["Reverse proxy (HTTPS)<br/>tự cấu hình khi deploy"]

    subgraph App["Spring Boot API /api/v1"]
        API["Controllers và Services"]
        Jobs["Job dọn dẹp hằng đêm"]
        Mail["Gửi mail bất đồng bộ"]
    end

    DB[("MySQL 8")]
    SMTP["SMTP server"]
    CDN["Cloudinary"]

    Client -->|REST JSON| Proxy --> API
    API --> DB
    Jobs --> DB
    API --> Mail --> SMTP
    Client -->|upload ảnh bằng chữ ký| CDN
    API -.->|ký tham số upload| Client
```

Ảnh được client tải **thẳng lên Cloudinary**. API chỉ ký tham số và kiểm tra URL trước khi lưu.

### Đường đi của một request

```mermaid
flowchart TB
    R["HTTP request"] --> S["Security filter chain<br/>CORS, JWT, danh sách thu hồi"]
    S --> L["RateLimitInterceptor"]
    L --> C["Controller<br/>validate DTO"]
    C --> V["Service<br/>nghiệp vụ, PreAuthorize, transaction"]
    V --> P["Repository (Spring Data JPA)"]
    P --> D[("MySQL")]
    V -.->|lỗi nghiệp vụ| E["GlobalExceptionHandler<br/>mã lỗi thống nhất"]
```

### Đăng nhập và làm mới phiên

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant A as API
    participant D as MySQL

    C->>A: POST /auth/token (username, password)
    A->>D: Kiểm tra mật khẩu, email đã xác thực
    A->>D: Lưu hash của refresh token
    A-->>C: Access token + cookie refresh_token

    C->>A: Request kèm Bearer access token
    A->>D: Kiểm tra thu hồi và mốc đổi mật khẩu, role
    A-->>C: Dữ liệu

    C->>A: POST /auth/refresh (cookie)
    alt Token hợp lệ, chưa dùng
        A->>D: Đánh dấu đã dùng, tạo token mới
        A-->>C: Access token mới + cookie mới
    else Token đã dùng rồi
        A->>D: Hủy toàn bộ phiên
        A-->>C: 401
    end
```

### Vòng đời bài viết

```mermaid
stateDiagram-v2
    [*] --> DRAFT: tạo nháp
    [*] --> PUBLISHED: tạo và đăng
    DRAFT --> PUBLISHED: đăng
    PUBLISHED --> DRAFT: gỡ
    DRAFT --> HIDDEN: admin ẩn
    PUBLISHED --> HIDDEN: admin ẩn
    HIDDEN --> DRAFT: admin bỏ ẩn
```

- `publishedAt` được ghi ở lần đăng đầu và không đổi về sau.
- Bài đã từng đăng giữ nguyên slug khi đổi tiêu đề, để link đã chia sẻ không hỏng.
- Bài `HIDDEN` không hiển thị công khai; tác giả vẫn sửa nội dung hoặc xóa được, nhưng không tự đăng lại.

## Bắt đầu nhanh

### Cách 1: Docker Compose

Yêu cầu: Docker có Compose v2.

```bash
git clone https://github.com/vanphi1207/spring-blog-be.git
cd spring-blog-be
cp .env.example .env      # điền các giá trị
docker compose up -d --build
curl http://localhost:8080/api/v1/actuator/health
```

Để thử trên máy, đặt `COOKIE_SECURE=false` và `API_DOCS_ENABLED=true` trong `.env`, rồi mở Swagger UI tại `http://localhost:8080/api/v1/swagger-ui.html`.

### Cách 2: Chạy trực tiếp khi phát triển

Yêu cầu: JDK 21 và MySQL 8 đã tạo sẵn database.

```bash
export DB_URL=jdbc:mysql://localhost:3306/spring_blog
export DB_USERNAME=root DB_PASSWORD=...
export JWT_SIGNER_KEY=$(openssl rand -hex 64) ADMIN_PASSWORD=...
export MAIL_HOST=... MAIL_PORT=587 MAIL_USERNAME=... MAIL_PASSWORD=... MAIL_FROM=...
export CLOUDINARY_CLOUD_NAME=... CLOUDINARY_API_KEY=... CLOUDINARY_API_SECRET=...

./mvnw spring-boot:run     # Windows: .\mvnw.cmd spring-boot:run
```

Spring không tự đọc file `.env`. Profile mặc định là `dev`: Hibernate tự cập nhật schema, Flyway tắt.

### Tài khoản admin đầu tiên

Khi khởi động, nếu chưa có user `admin`, ứng dụng tạo tài khoản này bằng `ADMIN_PASSWORD` (tối thiểu 12 ký tự, không chứa `admin`, `password`, `123456`, `qwerty`). Không có mật khẩu mặc định.

## Cấu hình

| Biến | Bắt buộc | Mặc định | Ý nghĩa |
| --- | --- | --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Có | | Kết nối MySQL (Compose tự đặt URL và username) |
| `DB_ROOT_PASSWORD` | Compose | | Mật khẩu root của MySQL trong Compose |
| `JWT_SIGNER_KEY` | Có | | Khóa ký HS512, tối thiểu 64 byte |
| `ADMIN_PASSWORD` | Lần đầu | | Mật khẩu admin khởi tạo |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` | Có | Compose: port 587 | SMTP với STARTTLS |
| `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` | Có | | Tài khoản Cloudinary |
| `FRONTEND_URL` | `prod` | `http://localhost:5173` | Gốc của link trong email |
| `CORS_ALLOWED_ORIGINS` | `prod` | localhost | Danh sách origin, cách nhau bằng dấu phẩy, không dùng `*` |
| `COOKIE_SECURE` | Không | `true` | Chỉ gửi cookie qua HTTPS (`dev` đặt `false`) |
| `COOKIE_SAME_SITE` | Không | `Lax` | Đặt `None` khi frontend khác site với API |
| `API_DOCS_ENABLED` | Không | `false` ở `prod` | Bật OpenAPI và Swagger UI |
| `ADMIN_USERNAME`, `ADMIN_EMAIL` | Không | `admin`, `admin@spring-blog.dev` | Thông tin admin khởi tạo |
| `UNVERIFIED_USER_TTL` | Không | `7d` | Xóa tài khoản chưa xác thực sau thời gian này |

Ba biến cuối chưa được khai báo trong `compose.yaml`; thêm vào mục `environment` nếu cần đổi.

## Tham chiếu API

Đường dẫn gốc: `/api/v1`. Chi tiết request và response có trong Swagger UI.

Ký hiệu quyền: **Public** (không cần đăng nhập), **User** (đã đăng nhập), **Author** (`AUTHOR` hoặc `ADMIN`), **Owner** (chủ sở hữu), **Admin**.

### Xác thực

| Method | Endpoint | Quyền | Mô tả |
| --- | --- | --- | --- |
| POST | `/auth/token` | Public | Đăng nhập |
| POST | `/auth/refresh` | Cookie | Làm mới phiên |
| POST | `/auth/logout` | Public | Đăng xuất |
| POST | `/auth/introspect` | Public | Kiểm tra access token |
| POST | `/auth/verify-email` | Public | Xác thực email |
| POST | `/auth/resend-verification` | Public | Gửi lại email xác thực |
| POST | `/auth/forgot-password` | Public | Yêu cầu đặt lại mật khẩu |
| POST | `/auth/reset-password` | Public | Đặt lại mật khẩu |

### Người dùng

| Method | Endpoint | Quyền | Mô tả |
| --- | --- | --- | --- |
| POST | `/users` | Public | Đăng ký (yêu cầu từ 18 tuổi nếu có nhập ngày sinh) |
| GET | `/users/my-info` | User | Thông tin của mình |
| PUT | `/users/{userId}` | Owner | Cập nhật thông tin |
| PATCH | `/users/my-profile` | User | Cập nhật bio |
| GET | `/users/my-profile/avatar/signature` | User | Chữ ký upload avatar |
| PATCH | `/users/my-profile/avatar` | User | Lưu URL avatar |
| PUT | `/users/my-password` | User | Đổi mật khẩu |
| GET | `/users`, `/users/{userId}` | Admin | Xem user |
| PATCH | `/users/{userId}/roles` | Admin | Thay danh sách role |
| DELETE | `/users/{userId}` | Admin | Xóa user và dữ liệu liên quan |

### Bài viết

| Method | Endpoint | Quyền | Mô tả |
| --- | --- | --- | --- |
| GET | `/posts`, `/posts/search` | Public | Danh sách, tìm kiếm |
| GET | `/posts/{slug}` | Public | Chi tiết bài |
| GET | `/posts/{postId}/related` | Public | Bài liên quan |
| POST | `/posts` | Author | Tạo bài |
| PUT | `/posts/{id}` | Author + Owner hoặc Admin | Sửa bài |
| PATCH | `/posts/{id}/publish` | Author + Owner hoặc Admin | Đăng bài |
| PATCH | `/posts/{id}/unpublish` | Owner hoặc Admin | Gỡ bài |
| DELETE | `/posts/{id}` | Owner hoặc Admin | Xóa bài |
| GET | `/posts/me/posts`, `/posts/me/{id}` | User | Bài của mình |
| GET | `/posts/thumbnail/signature` | Author | Chữ ký upload thumbnail |
| GET | `/posts/admin/posts`, `/posts/admin/posts/{id}` | Admin | Xem mọi bài |
| PATCH | `/posts/admin/posts/{id}/hide`, `/unhide` | Admin | Ẩn, bỏ ẩn |
| DELETE | `/posts/admin/posts/{id}` | Admin | Xóa bài |

### Tác giả

| Method | Endpoint | Quyền | Mô tả |
| --- | --- | --- | --- |
| GET | `/authors/{username}` | Public | Hồ sơ tác giả và số bài đã đăng |
| GET | `/authors/{username}/posts` | Public | Bài đã đăng của tác giả |

Chỉ người có ít nhất một bài đang đăng mới có trang tác giả.

### Bình luận và lượt thích

| Method | Endpoint | Quyền | Mô tả |
| --- | --- | --- | --- |
| GET | `/posts/{postId}/comments`, `/posts/{postId}/comments/count` | Public | Xem, đếm bình luận |
| POST | `/posts/{postId}/comments` | User | Bình luận hoặc trả lời (`parentId`) |
| PUT, DELETE | `/comments/{commentId}` | Owner | Sửa, xóa |
| GET | `/admin/posts/{postId}/comments` | Admin | Xem để kiểm duyệt |
| DELETE | `/admin/comments/{commentId}` | Admin | Xóa hẳn |
| GET | `/posts/{postId}/likes` | Public | Số lượt thích |
| POST | `/posts/{postId}/likes` | User | Thích hoặc bỏ thích |

### Category, tag, role, permission

| Method | Endpoint | Quyền |
| --- | --- | --- |
| GET | `/categories`, `/categories/{slug}`, `/categories/{slug}/posts` | Public |
| POST, PUT, DELETE | `/categories`, `/categories/{id}` | Admin |
| GET | `/tags`, `/tags/{slug}`, `/tags/{slug}/posts` | Public |
| POST, PUT, DELETE | `/tags`, `/tags/{id}` | Admin |
| GET, POST, DELETE | `/roles`, `/permissions` | Admin |

### Định dạng phản hồi

```json
{ "code": 1000, "result": { } }
```

```json
{ "code": 1012, "message": "Post not found" }
```

Danh sách có phân trang nhận `page` (bắt đầu từ 1), `size` (tối đa 100), `sort`. `result` gồm `content`, `currentPage`, `totalPages`, `totalElements`, `pageSize`, `first`, `last`, `hasNext`, `hasPrevious`.

| Mã | Ý nghĩa | HTTP |
| --- | --- | --- |
| 1000 | Thành công | 200 |
| 1006 | Chưa xác thực | 401 |
| 1007 | Không đủ quyền | 403 |
| 1012 | Không tìm thấy bài viết | 404 |
| 1029 | Email chưa xác thực | 403 |
| 1045 | Sai tên đăng nhập hoặc mật khẩu | 401 |
| 1048 | Quá nhiều request | 429 |
| 1050 | Xung đột dữ liệu | 409 |
| 1069 | Bài đã bị ẩn | 403 |
| 9999 | Lỗi không xác định | 500 |

Danh sách đầy đủ: [`ErrorCode.java`](src/main/java/me/ihqqq/spring_blog/exception/ErrorCode.java).

### Ví dụ: đăng nhập và tạo bài

```bash
BASE=http://localhost:8080/api/v1

# -c lưu cookie refresh_token
curl -c cookies.txt -X POST $BASE/auth/token \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"<ADMIN_PASSWORD>"}'

curl -X POST $BASE/posts \
  -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" \
  -d '{"title":"Bài đầu tiên","content":"Nội dung","status":"PUBLISHED"}'

curl -b cookies.txt -c cookies.txt -X POST $BASE/auth/refresh
```

## Xác thực và bảo mật

| Cơ chế | Chi tiết |
| --- | --- |
| Access token | JWT HS512, sống 15 phút |
| Refresh token | Chuỗi ngẫu nhiên, DB chỉ lưu SHA-256, tối đa 7 ngày từ lúc đăng nhập |
| Cookie | `HttpOnly`, `Secure`, `SameSite`, chỉ gửi tới `/api/v1/auth` |
| Đổi hoặc đặt lại mật khẩu | Vô hiệu mọi phiên cũ |
| Đổi role | Access token cũ bị từ chối; refresh để nhận quyền mới |
| Link email | Xác thực: 24 giờ. Đặt lại mật khẩu: 30 phút, dùng một lần |

**Lưu ý cho frontend**

- Gửi request xác thực và đổi mật khẩu với `credentials: 'include'`.
- Chỉ chạy một request refresh tại một thời điểm, kể cả giữa nhiều tab. Dùng lại token sẽ hủy phiên.
- Không gắn access token hết hạn vào `/auth/refresh`.
- `content` của bài được lưu nguyên văn. **Phải sanitize trước khi render HTML.**

**Rate limit**

| Endpoint | Giới hạn |
| --- | --- |
| Đăng nhập | 10 mỗi phút |
| Refresh | 30 mỗi phút |
| Đăng ký | 5 mỗi giờ |
| Gửi lại xác thực, quên mật khẩu | 5 mỗi 10 phút |
| Đặt lại mật khẩu | 10 mỗi 10 phút |
| Đổi mật khẩu | 5 mỗi 10 phút |
| Chữ ký upload | Avatar 20, thumbnail 30 mỗi giờ |

Khi vượt giới hạn, API trả 429 kèm header `Retry-After`.

## Cơ sở dữ liệu

```mermaid
erDiagram
    user }o--o{ role : user_roles
    role }o--o{ permission : role_permissions
    user ||--o{ post : writes
    categories |o--o{ post : groups
    post }o--o{ tags : post_tags
    post ||--o{ comments : has
    user ||--o{ comments : writes
    comments |o--o{ comments : replies
    post ||--o{ post_likes : receives
    user ||--o{ post_likes : gives
    user ||--o{ refresh_tokens : owns
    user ||--o{ email_verification_tokens : owns
    user ||--o{ password_reset_tokens : owns
```

Bảng `invalidated_token` lưu access token đã đăng xuất.

Migration nằm trong `src/main/resources/db/migration`. Ở `prod`, Flyway chạy khi khởi động và Hibernate chỉ `validate`. Thay đổi schema bằng file `V{n}__mo_ta.sql` mới, **không sửa file đã phát hành**.

## Kiểm thử và CI

```bash
./mvnw verify     # unit test và integration test (cần Docker cho Testcontainers)
```

CI chạy khi push vào `main`/`master` và với mọi pull request:

```mermaid
flowchart LR
    P["Push / Pull request"] --> V["verify<br/>mvn verify"]
    V --> D["docker<br/>build, khởi động stack, smoke test"]
```

CI chưa tự deploy.

## Vận hành

**Checklist trước khi lên production**

- [ ] Đặt reverse proxy HTTPS phía trước và không mở cổng 8080 ra Internet.
- [ ] Giữ `COOKIE_SECURE=true`.
- [ ] Sinh `JWT_SIGNER_KEY` và mật khẩu riêng, không commit `.env`.
- [ ] Khai báo đúng `FRONTEND_URL` và `CORS_ALLOWED_ORIGINS`.
- [ ] Tắt `API_DOCS_ENABLED`.
- [ ] Lên lịch backup MySQL và thử khôi phục.

**Lệnh thường dùng**

```bash
docker compose logs -f app
git pull && docker compose up -d --build      # cập nhật phiên bản
docker compose exec -T db sh -c 'mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" spring_blog' > backup.sql
```

`docker compose down -v` **xóa toàn bộ dữ liệu**.

Các job dọn token và tài khoản chưa xác thực chạy trong khoảng 02:00 đến 02:45 theo múi giờ của ứng dụng (Compose: `Asia/Ho_Chi_Minh`).

## Cấu trúc dự án

```text
src/main/java/me/ihqqq/spring_blog/
├── config/        # Security, CORS, JWT decoder, cookie, OpenAPI, khởi tạo dữ liệu
├── constant/      # Role, trạng thái bài viết
├── controller/    # REST endpoint
├── dto/           # Request và response
├── entity/        # JPA entity
├── exception/     # Mã lỗi và xử lý lỗi
├── mapper/        # MapStruct
├── ratelimit/     # Giới hạn request
├── repository/    # Spring Data JPA
├── scheduler/     # Job định kỳ
├── service/       # Nghiệp vụ
├── util/          # Slug, phân trang, thời gian đọc
└── validator/     # Kiểm tra dữ liệu tùy biến
```

## Giới hạn đã biết

- Rate limit lưu trong bộ nhớ, nên chỉ đúng khi chạy **một instance**.
- Tìm kiếm dùng `LIKE` trên tiêu đề và tóm tắt, chưa tìm trong nội dung.
- Ảnh cũ trên Cloudinary chưa được tự động xóa.
- Chưa có bookmark và thông báo.
- Thời gian trả về không kèm múi giờ.