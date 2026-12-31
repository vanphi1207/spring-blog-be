package me.ihqqq.spring_blog.validator;

import me.ihqqq.spring_blog.exception.AppException;
import me.ihqqq.spring_blog.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.regex.Pattern;

@Component
public class CloudinaryUrlValidator {

    private static final String HOST = "res.cloudinary.com";
    private static final int MAX_LENGTH = 255; // bằng độ dài cột avatar_url, thumbnail_url

    private final Pattern avatarPath;
    private final Pattern thumbnailPath;

    public CloudinaryUrlValidator(@Value("${cloudinary.cloud-name}") String cloudName) {
        // /{cloud}/image/upload/[transformation/...][v123/]{folder}/{uuid}[.ext]
        // Mỗi đoạn trung gian phải bắt đầu bằng ký tự thường gặp (không phải dấu chấm) để chặn "../"
        String base = "^/" + Pattern.quote(cloudName) + "/image/upload/(?:[A-Za-z0-9_,:-][A-Za-z0-9_,.:-]*/)*";
        String file = "/[A-Za-z0-9_-]+(?:\\.[A-Za-z0-9]+)?$";
        this.avatarPath = Pattern.compile(base + "avatars" + file);
        this.thumbnailPath = Pattern.compile(base + "thumbnails" + file);
    }

    /** Avatar bắt buộc phải có và hợp lệ. */
    public void validateAvatar(String url) {
        if (!isValid(url, avatarPath)) {
            throw new AppException(ErrorCode.INVALID_IMAGE_URL);
        }
    }

    /** Thumbnail có thể bỏ trống (bài viết không có ảnh bìa); nếu có thì phải hợp lệ. */
    public void validateThumbnail(String url) {
        if (url == null || url.isBlank()) {
            return;
        }
        if (!isValid(url, thumbnailPath)) {
            throw new AppException(ErrorCode.INVALID_IMAGE_URL);
        }
    }

    private boolean isValid(String url, Pattern pathPattern) {
        if (url == null || url.isBlank() || url.length() > MAX_LENGTH) {
            return false;
        }
        try {
            URI uri = new URI(url);
            return "https".equalsIgnoreCase(uri.getScheme())
                    && HOST.equalsIgnoreCase(uri.getHost())
                    && uri.getUserInfo() == null
                    && uri.getPort() == -1
                    && uri.getRawQuery() == null
                    && uri.getRawFragment() == null
                    && uri.getRawPath() != null
                    && pathPattern.matcher(uri.getRawPath()).matches();
        } catch (URISyntaxException e) {
            return false;
        }
    }
}