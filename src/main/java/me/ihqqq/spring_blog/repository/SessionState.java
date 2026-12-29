package me.ihqqq.spring_blog.repository;

import java.time.LocalDateTime;

public record SessionState(
        LocalDateTime createdAt,
        LocalDateTime passwordChangedAt,
        LocalDateTime rolesChangedAt) {
}