package com.example.usermgmt.controller;

import com.example.usermgmt.dto.CreateUserRequest;
import com.example.usermgmt.dto.UpdateRoleRequest;
import com.example.usermgmt.dto.UserResponse;
import com.example.usermgmt.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** SUPER_ADMIN only. */
@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class AdminUserController {

    private final UserService users;

    public AdminUserController(UserService users) {
        this.users = users;
    }

    @GetMapping
    public List<UserResponse> list() {
        return users.findAll();
    }

    @GetMapping("/{id}")
    public UserResponse get(@PathVariable Long id) {
        return users.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody CreateUserRequest req, Authentication auth) {
        return users.createByAdmin(req, auth.getName());
    }

    @PatchMapping("/{id}/role")
    public UserResponse changeRole(@PathVariable Long id, @Valid @RequestBody UpdateRoleRequest req,
                                   Authentication auth) {
        return users.changeRole(id, req.role(), auth.getName());
    }

    @PatchMapping("/{id}/enable")
    public UserResponse enable(@PathVariable Long id, Authentication auth) {
        return users.setEnabled(id, true, auth.getName());
    }

    @PatchMapping("/{id}/disable")
    public UserResponse disable(@PathVariable Long id, Authentication auth) {
        return users.setEnabled(id, false, auth.getName());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Authentication auth) {
        users.delete(id, auth.getName());
    }
}
