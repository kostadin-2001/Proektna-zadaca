package com.example.usermgmt.web;

import com.example.usermgmt.dto.RegisterRequest;
import com.example.usermgmt.entity.Role;
import com.example.usermgmt.exception.ApiException;
import com.example.usermgmt.service.UserService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class WebController {

    private final UserService users;
    private final String kibanaUrl;

    public WebController(UserService users, @Value("${app.kibana-url}") String kibanaUrl) {
        this.users = users;
        this.kibanaUrl = kibanaUrl;
    }

    @ModelAttribute("kibanaUrl")
    String kibanaUrl() {
        return kibanaUrl;
    }

    @GetMapping("/login")
    String login() {
        return "login";
    }

    @GetMapping("/register")
    String registerPage(Model model) {
        model.addAttribute("form", new RegisterForm());
        return "register";
    }

    @PostMapping("/register")
    String register(@Valid @ModelAttribute("form") RegisterForm form, BindingResult result,
                    RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return "register";
        }
        try {
            users.register(new RegisterRequest(form.getUsername(), form.getEmail(), form.getPassword()));
        } catch (ApiException e) {
            result.reject("register.failed", e.getMessage());
            return "register";
        }
        redirect.addFlashAttribute("success", "Account created. You can sign in now.");
        return "redirect:/login";
    }

    @GetMapping("/")
    String dashboard(Authentication auth, Model model) {
        model.addAttribute("me", users.findByUsername(auth.getName()));
        boolean isAdmin = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + Role.SUPER_ADMIN.name()));
        if (isAdmin) {
            var all = users.findAll();
            model.addAttribute("totalUsers", all.size());
            model.addAttribute("adminCount", all.stream().filter(u -> u.role() == Role.SUPER_ADMIN).count());
            model.addAttribute("memberCount", all.stream().filter(u -> u.role() == Role.MEMBER).count());
        }
        return "dashboard";
    }
}
