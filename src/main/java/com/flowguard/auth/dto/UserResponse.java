package com.flowguard.auth.dto;

import com.flowguard.auth.Role;
import com.flowguard.auth.User;

public record UserResponse(Long id, String email, Role role) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getRole());
    }
}
