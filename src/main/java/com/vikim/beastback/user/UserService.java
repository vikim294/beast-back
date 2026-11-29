package com.vikim.beastback.user;

import com.vikim.beastback.common.BusinessException;
import com.vikim.beastback.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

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
                userRow.createdAt().toInstant(ZoneOffset.UTC)
        );
    }
}
