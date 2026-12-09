package com.motivir.store.user.service;

import com.motivir.store.common.error.ApiException;
import com.motivir.store.common.error.ErrorCode;
import com.motivir.store.user.domain.User;
import com.motivir.store.user.dto.UpdateProfileRequest;
import com.motivir.store.user.dto.UserProfileResponse;
import com.motivir.store.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public UserProfileResponse getProfile(String email) {
        return UserProfileResponse.from(findByEmail(email));
    }

    @Transactional
    public UserProfileResponse updateProfile(String email, UpdateProfileRequest request) {
        User user = findByEmail(email);
        user.setName(request.name().trim());
        user.setPhone(normalizePhone(request.phone()));
        return UserProfileResponse.from(userRepository.save(user));
    }

    private User findByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "User not found"));
    }

    private static String normalizePhone(String phone) {
        if (phone == null) {
            return null;
        }
        String trimmed = phone.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
