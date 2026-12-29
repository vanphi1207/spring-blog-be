package me.ihqqq.spring_blog.service;

import me.ihqqq.spring_blog.dto.request.UserRoleUpdateRequest;
import me.ihqqq.spring_blog.entity.Role;
import me.ihqqq.spring_blog.entity.User;
import me.ihqqq.spring_blog.mapper.UserMapper;
import me.ihqqq.spring_blog.repository.RoleRepository;
import me.ihqqq.spring_blog.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceRoleUpdateTest {

    @Mock UserRepository userRepository;
    @Mock RoleRepository roleRepository;
    @Mock UserMapper userMapper;

    @InjectMocks UserService userService;

    private User bob;

    private static Role role(String name) {
        Role role = new Role();
        role.setName(name);
        return role;
    }

    @BeforeEach
    void setUp() {
        bob = new User();
        bob.setId("u2");
        bob.setRoles(Set.of(role("ADMIN")));
        when(userRepository.findById("u2")).thenReturn(Optional.of(bob));
        when(userRepository.save(bob)).thenReturn(bob);
    }

    private void updateRolesTo(String name) {
        when(roleRepository.findAllById(List.of(name))).thenReturn(List.of(role(name)));
        UserRoleUpdateRequest request = new UserRoleUpdateRequest();
        request.setRoles(List.of(name));
        userService.updateUserRoles("u2", request);
    }

    @Test
    void changingRolesRevokesExistingSessions() {
        updateRolesTo("USER");

        assertThat(bob.getRolesChangedAt()).isNotNull();
    }

    @Test
    void savingTheSameRolesKeepsSessions() {
        updateRolesTo("ADMIN");

        assertThat(bob.getRolesChangedAt()).isNull();
    }
}