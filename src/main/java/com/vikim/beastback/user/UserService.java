package com.vikim.beastback.user;

import com.vikim.beastback.common.BusinessException;
import com.vikim.beastback.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneOffset;

@Slf4j
@RequiredArgsConstructor
@Service
public class UserService {

    private final UserMapper userMapper;

    public UserResponse getById(Long id) {
        UserRow userRow = userMapper.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        return new UserResponse(
                userRow.id(),
                userRow.phoneNumber(),
                userRow.username(),
                userRow.gender(),
                userRow.createdAt().toInstant(ZoneOffset.UTC)
        );
    }

    @Transactional
    public UserResponse updateProfile(Long id, UpdateUserRequest request) {
        userMapper.updateProfile(id, request);
        return getById(id);
    }
}
