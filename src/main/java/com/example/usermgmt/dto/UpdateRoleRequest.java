package com.example.usermgmt.dto;

import com.example.usermgmt.entity.Role;
import jakarta.validation.constraints.NotNull;

public record UpdateRoleRequest(@NotNull Role role) {
}
