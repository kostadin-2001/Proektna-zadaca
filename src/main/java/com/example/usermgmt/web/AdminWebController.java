package com.example.usermgmt.web;

import com.example.usermgmt.dto.CreateUserRequest;
import com.example.usermgmt.entity.Role;
import com.example.usermgmt.exception.ApiException;
import com.example.usermgmt.service.UserService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.function.Supplier;

/** User management pages, SUPER_ADMIN only. */
@Controller
@RequestMapping("/admin/users")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class AdminWebController {

    private final UserService users;
    private final String kibanaUrl;

    public AdminWebController(UserService users, @Value("${app.kibana-url}") String kibanaUrl) {
        this.users = users;
        this.kibanaUrl = kibanaUrl;
    }

    @ModelAttribute("kibanaUrl")
    String kibanaUrl() {
        return kibanaUrl;
    }

    @GetMapping
    String list(Model model, Authentication auth) {
        model.addAttribute("users", users.findAll());
        model.addAttribute("roles", Role.values());
        model.addAttribute("currentUser", auth.getName());
        return "admin/users";
    }

    @PostMapping
    String create(@RequestParam String username, @RequestParam String email,
                  @RequestParam String password, @RequestParam Role role,
                  Authentication auth, RedirectAttributes redirect) {
        if (username.isBlank() || email.isBlank() || password.length() < 8) {
            redirect.addFlashAttribute("error", "Username and email are required; password must be at least 8 characters.");
            return "redirect:/admin/users";
        }
        return run(redirect, "User " + username + " created.",
                () -> users.createByAdmin(new CreateUserRequest(username, email, password, role), auth.getName()));
    }

    @PostMapping("/{id}/role")
    String changeRole(@PathVariable Long id, @RequestParam Role role, Authentication auth,
                      RedirectAttributes redirect) {
        return run(redirect, "Role updated.", () -> users.changeRole(id, role, auth.getName()));
    }

    @PostMapping("/{id}/enable")
    String enable(@PathVariable Long id, Authentication auth, RedirectAttributes redirect) {
        return run(redirect, "User enabled.", () -> users.setEnabled(id, true, auth.getName()));
    }

    @PostMapping("/{id}/disable")
    String disable(@PathVariable Long id, Authentication auth, RedirectAttributes redirect) {
        return run(redirect, "User disabled.", () -> users.setEnabled(id, false, auth.getName()));
    }

    @PostMapping("/{id}/delete")
    String delete(@PathVariable Long id, Authentication auth, RedirectAttributes redirect) {
        return run(redirect, "User deleted.", () -> {
            users.delete(id, auth.getName());
            return null;
        });
    }

    private String run(RedirectAttributes redirect, String successMessage, Supplier<?> action) {
        try {
            action.get();
            redirect.addFlashAttribute("success", successMessage);
        } catch (ApiException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/users";
    }
}
