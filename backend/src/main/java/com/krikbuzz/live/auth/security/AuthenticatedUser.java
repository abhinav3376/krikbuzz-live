package com.krikbuzz.live.auth.security;

import com.krikbuzz.live.auth.entity.Role;
import com.krikbuzz.live.auth.entity.User;

public record AuthenticatedUser(
        Long id,
        String name,
        String email,
        Role role
) {

    public static AuthenticatedUser from(User user) {
        return new AuthenticatedUser(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole()
        );
    }
}