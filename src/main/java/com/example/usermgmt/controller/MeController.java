package com.example.usermgmt.controller;

import com.example.usermgmt.dto.UserResponse;
import com.example.usermgmt.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Available to both SUPER_ADMIN and MEMBER. */
@RestController
@RequestMapping("/api/me")
public class MeController {

    private final UserService users;

    public MeController(UserService users) {
        this.users = users;
    }

    @GetMapping
    public UserResponse me(Authentication auth) {
        return users.findByUsername(auth.getName());
    }
}
