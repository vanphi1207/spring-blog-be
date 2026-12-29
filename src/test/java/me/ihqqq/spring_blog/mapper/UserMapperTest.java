package me.ihqqq.spring_blog.mapper;

import me.ihqqq.spring_blog.dto.request.UserUpdateRequest;
import me.ihqqq.spring_blog.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class UserMapperTest {

    private final UserMapper userMapper = Mappers.getMapper(UserMapper.class);

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setFirstName("Văn");
        user.setLastName("Nguyễn");
        user.setBio("Xin chào");
        user.setDob(LocalDate.of(2000, 1, 15));
    }

    @Test
    void updatesOnlyTheFieldsThatWereSent() {
        userMapper.updateUser(user, UserUpdateRequest.builder().firstName("An").build());

        assertThat(user.getFirstName()).isEqualTo("An");
        assertThat(user.getLastName()).isEqualTo("Nguyễn");
        assertThat(user.getBio()).isEqualTo("Xin chào");
        assertThat(user.getDob()).isEqualTo(LocalDate.of(2000, 1, 15));
    }

    @Test
    void emptyStringStillClearsAField() {
        userMapper.updateUser(user, UserUpdateRequest.builder().bio("").build());

        assertThat(user.getBio()).isEmpty();
    }
}