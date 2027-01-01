# spring-blog-be

Backend cho blog nhiều tác giả: Spring Boot 4, Java 21, MySQL 8, JWT, Cloudinary.

## Chạy bằng Docker

```bash
cp .env.example .env   # rồi điền các giá trị
docker compose up -d --build
```

- API: `http://localhost:8080/api/v1`
- Health: `/api/v1/actuator/health`
- Swagger UI: `/api/v1/swagger-ui.html` (cần `API_DOCS_ENABLED=true`)

Compose chạy profile `prod`: Flyway tạo schema, Hibernate chỉ kiểm tra. Khi đưa lên server thật, đặt HTTPS ở phía trước.

## Chạy khi phát triển

Cần JDK 21, MySQL 8 và các biến `DB_*`, `MAIL_*`, `CLOUDINARY_*`, `JWT_SIGNER_KEY`, `ADMIN_PASSWORD` (xem `.env.example`; Spring không tự đọc file `.env`).

```bash
./mvnw spring-boot:run
```

Profile mặc định là `dev`. Test: `./mvnw verify` (cần Docker cho Testcontainers).

## Phân quyền

| Role | Được làm |
| --- | --- |
| `USER` | Đọc, like, bình luận |
| `AUTHOR` | Thêm: viết và đăng bài của mình |
| `ADMIN` | Quản lý user, category, tag; ẩn hoặc xóa bài |

Admin cấp quyền viết bằng `PATCH /users/{userId}/roles` với `{"roles": ["USER", "AUTHOR"]}`.

## Đăng nhập

- `POST /auth/token` trả access token (15 phút) và đặt cookie `refresh_token` (`HttpOnly`, tối đa 7 ngày).
- `POST /auth/refresh` không cần body. Mỗi refresh token chỉ dùng một lần, nên client chỉ chạy một request refresh tại một thời điểm.
- Trình duyệt phải gửi request auth với `credentials: 'include'`.
