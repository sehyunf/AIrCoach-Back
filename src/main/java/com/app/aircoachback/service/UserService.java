package com.app.aircoachback.service;

import com.app.aircoachback.dto.UserCreateRequest;
import com.app.aircoachback.dto.UserResponse;
import com.app.aircoachback.dto.UserUpdateRequest;
import com.app.aircoachback.entity.User;
import com.app.aircoachback.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 사용자 계정 및 민감군 프로필 관리 서비스.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;

    /**
     * 신규 사용자를 등록합니다.
     */
    @Transactional
    public UserResponse createUser(UserCreateRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new IllegalArgumentException("이미 등록된 이메일입니다: " + request.email());
        }

        User user = User.builder()
                .email(request.email())
                .nickname(request.nickname())
                .sensitivityGroup(request.sensitivityGroup())
                .alertEnabled(toAlertFlag(request.alertEnabled(), true))
                .build();

        return toResponse(userRepository.save(user));
    }

    /**
     * 사용자 정보를 조회합니다.
     */
    public UserResponse getUser(Long userId) {
        return toResponse(getUserEntity(userId));
    }

    /**
     * 사용자 닉네임, 민감군, 알림 설정을 수정합니다.
     */
    @Transactional
    public UserResponse updateUser(Long userId, UserUpdateRequest request) {
        User user = getUserEntity(userId);
        user.updateProfile(
                request.nickname(),
                request.sensitivityGroup(),
                toAlertFlag(request.alertEnabled(), user.isAlertEnabled())
        );
        return toResponse(user);
    }

    /**
     * 등록된 에어코치 사용자 계정을 제거합니다.
     */
    @Transactional
    public void removeAccount(Long userId) {
        userRepository.delete(getUserEntity(userId));
    }

    /**
     * 내부 서비스 계층에서 사용할 User 엔티티 조회 헬퍼.
     */
    public User getUserEntity(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다. userId=" + userId));
    }

    private String toAlertFlag(Boolean alertEnabled, boolean defaultValue) {
        boolean enabled = alertEnabled != null ? alertEnabled : defaultValue;
        return enabled ? "Y" : "N";
    }

    private UserResponse toResponse(User user) {
        return new UserResponse(
                user.getUserId(),
                user.getEmail(),
                user.getNickname(),
                user.getSensitivityGroup(),
                user.isAlertEnabled(),
                user.getCreatedAt()
        );
    }
}
