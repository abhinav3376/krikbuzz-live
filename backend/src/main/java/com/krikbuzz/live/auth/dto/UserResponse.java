package com.krikbuzz.live.auth.dto;

import com.krikbuzz.live.auth.entity.Role;
import com.krikbuzz.live.auth.entity.User;

public record UserResponse(

        Long id,
        String name,
        String email,
        Role role

) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole()
        );
    }
}