package me.ihqqq.spring_blog.constant;

public enum PostStatus {
    DRAFT,
    PUBLISHED,
    // Bị admin ẩn: không hiển thị công khai, tác giả không tự đăng lại được
    HIDDEN,
}
