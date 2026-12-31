package me.ihqqq.spring_blog.service;

import me.ihqqq.spring_blog.dto.request.RoleRequest;
import me.ihqqq.spring_blog.entity.Role;
import me.ihqqq.spring_blog.exception.AppException;
import me.ihqqq.spring_blog.exception.ErrorCode;
import me.ihqqq.spring_blog.mapper.RoleMapper;
import me.ihqqq.spring_blog.repository.PermissionRepository;
import me.ihqqq.spring_blog.repository.RoleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoleServiceTest {

    @Mock RoleRepository roleRepository;
    @Mock PermissionRepository permissionRepository;
    @Mock RoleMapper roleMapper;

    @InjectMocks RoleService roleService;

    private void assertRejected(RoleRequest request, ErrorCode expected) {
        assertThatThrownBy(() -> roleService.create(request))
                .isInstanceOf(AppException.class)
                .extracting("errorCode").isEqualTo(expected);
        verify(roleRepository, never()).save(any());
    }

    @Test
    void existingRoleIsNotOverwritten() {
        when(roleRepository.existsById("ADMIN")).thenReturn(true);

        assertRejected(RoleRequest.builder().name("ADMIN").build(), ErrorCode.ROLE_EXISTED);
    }

    @Test
    void unknownPermissionIsRejected() {
        when(roleMapper.toRole(any())).thenReturn(new Role());
        when(permissionRepository.findAllById(Set.of("NOPE"))).thenReturn(List.of());

        assertRejected(RoleRequest.builder().name("EDITOR").permissions(Set.of("NOPE")).build(),
                ErrorCode.PERMISSION_NOT_FOUND);
    }

    @Test
    void missingPermissionsCreatesARoleWithNone() {
        Role role = new Role();
        when(roleMapper.toRole(any())).thenReturn(role);
        when(permissionRepository.findAllById(Set.of())).thenReturn(List.of());
        when(roleRepository.save(role)).thenReturn(role);

        roleService.create(RoleRequest.builder().name("EDITOR").build());

        assertThat(role.getPermissions()).isEmpty();
    }
}