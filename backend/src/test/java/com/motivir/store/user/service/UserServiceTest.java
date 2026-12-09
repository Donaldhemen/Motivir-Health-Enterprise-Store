package com.motivir.store.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.motivir.store.common.error.ApiException;
import com.motivir.store.common.error.ErrorCode;
import com.motivir.store.user.domain.Role;
import com.motivir.store.user.domain.User;
import com.motivir.store.user.dto.UpdateProfileRequest;
import com.motivir.store.user.dto.UserProfileResponse;
import com.motivir.store.user.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

class UserServiceTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final UserService userService = new UserService(userRepository);

    @Test
    void getProfileReturnsCurrentUserData() {
        User user = userWithId(1L, "ada@example.com", "Ada", "08012345678");
        when(userRepository.findByEmailIgnoreCase("ada@example.com")).thenReturn(Optional.of(user));

        UserProfileResponse response = userService.getProfile("ada@example.com");

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.name()).isEqualTo("Ada");
        assertThat(response.phone()).isEqualTo("08012345678");
        assertThat(response.role()).isEqualTo(Role.CUSTOMER);
    }

    @Test
    void getProfileThrowsNotFoundWhenUserIsMissing() {
        when(userRepository.findByEmailIgnoreCase("ghost@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getProfile("ghost@example.com"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(apiEx.getCode()).isEqualTo(ErrorCode.NOT_FOUND);
                });
    }

    @Test
    void updateProfileTrimsNameAndUpdatesPhone() {
        User user = userWithId(1L, "ada@example.com", "Ada", null);
        when(userRepository.findByEmailIgnoreCase("ada@example.com")).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        UserProfileResponse response =
                userService.updateProfile("ada@example.com", new UpdateProfileRequest("  Ada Obi  ", "  +2348012345678 "));

        assertThat(user.getName()).isEqualTo("Ada Obi");
        assertThat(user.getPhone()).isEqualTo("+2348012345678");
        assertThat(response.name()).isEqualTo("Ada Obi");
        verify(userRepository).save(user);
    }

    @Test
    void updateProfileBlanksPhoneToNull() {
        User user = userWithId(1L, "ada@example.com", "Ada", "08012345678");
        when(userRepository.findByEmailIgnoreCase("ada@example.com")).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        userService.updateProfile("ada@example.com", new UpdateProfileRequest("Ada", "   "));

        assertThat(user.getPhone()).isNull();
    }

    private static User userWithId(Long id, String email, String name, String phone) {
        User user = new User(name, email, phone, "hash", Role.CUSTOMER);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
