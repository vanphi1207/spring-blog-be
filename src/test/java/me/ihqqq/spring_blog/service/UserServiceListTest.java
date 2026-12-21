package me.ihqqq.spring_blog.service;

import me.ihqqq.spring_blog.dto.response.UserResponse;
import me.ihqqq.spring_blog.entity.User;
import me.ihqqq.spring_blog.mapper.UserMapper;
import me.ihqqq.spring_blog.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceListTest {

    @Mock UserRepository userRepository;
    @Mock UserMapper userMapper;

    @InjectMocks UserService userService;

    private static User user(String id) {
        User user = new User();
        user.setId(id);
        return user;
    }

    @Test
    void returnsOnePageOfUsersInsteadOfEveryUser() {
        Pageable pageable = PageRequest.of(0, 2, Sort.by("createdAt").descending());
        when(userRepository.findAll(pageable))
                .thenReturn(new PageImpl<>(List.of(user("u1"), user("u2")), pageable, 5));
        when(userMapper.toUserResponse(any(User.class))).thenAnswer(invocation ->
                UserResponse.builder().id(((User) invocation.getArgument(0)).getId()).build());

        Page<UserResponse> page = userService.getAllUsers(pageable);

        assertThat(page.getContent()).extracting(UserResponse::getId).containsExactly("u1", "u2");
        assertThat(page.getTotalElements()).isEqualTo(5);
        assertThat(page.getTotalPages()).isEqualTo(3);
        verify(userRepository, never()).findAll();
    }
}