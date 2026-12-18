package com.example.usermgmt.dto;

import com.example.usermgmt.entity.Role;
import com.example.usermgmt.entity.User;

import java.time.Instant;

public record UserResponse(Long id, String username, String email, Role role,
                           boolean enabled, Instant createdAt) {
    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getUsername(), u.getEmail(), u.getRole(),
                u.isEnabled(), u.getCreatedAt());
    }
}
