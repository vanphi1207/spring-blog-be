package me.ihqqq.spring_blog.controller;

import lombok.RequiredArgsConstructor;
import me.ihqqq.spring_blog.dto.response.ApiResponse;
import me.ihqqq.spring_blog.dto.response.AuthorProfileResponse;
import me.ihqqq.spring_blog.dto.response.PageResponse;
import me.ihqqq.spring_blog.dto.response.PostSummaryResponse;
import me.ihqqq.spring_blog.service.AuthorService;
import me.ihqqq.spring_blog.util.PageableUtils;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/authors")
@RequiredArgsConstructor
public class AuthorController {

    private final AuthorService authorService;

    @GetMapping("/{username}")
    ApiResponse<AuthorProfileResponse> getProfile(@PathVariable String username) {
        return ApiResponse.<AuthorProfileResponse>builder()
                .result(authorService.getProfile(username))
                .build();
    }

    @GetMapping("/{username}/posts")
    ApiResponse<PageResponse<PostSummaryResponse>> getPosts(
            @PathVariable String username,
            @PageableDefault(sort = "publishedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        PageableUtils.validateSort(pageable, PageableUtils.POST_SORT_FIELDS);
        return ApiResponse.<PageResponse<PostSummaryResponse>>builder()
                .result(PageResponse.of(authorService.getPosts(username, pageable)))
                .build();
    }
}
