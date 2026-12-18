package com.example.usermgmt.gym.web;

import com.example.usermgmt.exception.ApiException;
import com.example.usermgmt.gym.dto.GymRequests.MemberRequest;
import com.example.usermgmt.gym.dto.GymRequests.MembershipRequest;
import com.example.usermgmt.gym.dto.GymRequests.PaymentRequest;
import com.example.usermgmt.gym.dto.GymRequests.TrainerRequest;
import com.example.usermgmt.gym.entity.GymMember;
import com.example.usermgmt.gym.service.GymService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.stream.Collectors;

/**
 * Gym web pages. Everyone signed in can view; only SUPER_ADMIN can POST
 * (enforced in SecurityConfig, and the edit forms are hidden for MEMBER).
 */
@Controller
@RequestMapping("/gym")
public class GymWebController {

    private final GymService gym;
    private final String kibanaUrl;

    public GymWebController(GymService gym, @Value("${app.kibana-url}") String kibanaUrl) {
        this.gym = gym;
        this.kibanaUrl = kibanaUrl;
    }

    @ModelAttribute("kibanaUrl")
    String kibanaUrl() {
        return kibanaUrl;
    }

    @ModelAttribute("today")
    LocalDate today() {
        return LocalDate.now();
    }

    // ---- Overview ------------------------------------------------------------

    @GetMapping
    String overview(Model model) {
        model.addAttribute("report", gym.report());
        return "gym/overview";
    }

    // ---- Members -------------------------------------------------------------

    @GetMapping("/members")
    String members(@RequestParam(defaultValue = "all") String filter, Model model) {
        boolean activeOnly = "active".equals(filter);
        model.addAttribute("filter", activeOnly ? "active" : "all");
        model.addAttribute("members", activeOnly ? gym.activeMembers() : gym.listMembers());
        return "gym/members";
    }

    @PostMapping("/members")
    String createMember(@Valid @ModelAttribute MemberRequest req, BindingResult errors,
                        Authentication auth, RedirectAttributes redirect) {
        if (errors.hasErrors()) {
            redirect.addFlashAttribute("error", describe(errors));
            return "redirect:/gym/members";
        }
        try {
            GymMember m = gym.createMember(req, auth.getName());
            redirect.addFlashAttribute("success", "Member " + m.getFullName() + " added.");
            return "redirect:/gym/members/" + m.getId();
        } catch (ApiException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            return "redirect:/gym/members";
        }
    }

    @GetMapping("/members/{id}")
    String member(@PathVariable Integer id, Model model) {
        model.addAttribute("member", gym.getMember(id));
        model.addAttribute("active", gym.isMemberActive(id));
        model.addAttribute("payments", gym.paymentsOfMember(id));
        model.addAttribute("memberships", gym.listMemberships());
        return "gym/member";
    }

    @PostMapping("/members/{id}")
    String updateMember(@PathVariable Integer id, @Valid @ModelAttribute MemberRequest req, BindingResult errors,
                        Authentication auth, RedirectAttributes redirect) {
        if (errors.hasErrors()) {
            redirect.addFlashAttribute("error", describe(errors));
        } else {
            run(redirect, "Member updated.", () -> gym.updateMember(id, req, auth.getName()));
        }
        return "redirect:/gym/members/" + id;
    }

    @PostMapping("/members/{id}/delete")
    String deleteMember(@PathVariable Integer id, Authentication auth, RedirectAttributes redirect) {
        if (run(redirect, "Member deleted.", () -> gym.deleteMember(id, auth.getName()))) {
            return "redirect:/gym/members";
        }
        return "redirect:/gym/members/" + id;
    }

    @PostMapping("/members/{id}/payments")
    String recordPayment(@PathVariable Integer id, @RequestParam Integer membershipId,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate paymentDate,
                         @RequestParam(required = false) BigDecimal amount,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate validUntil,
                         Authentication auth, RedirectAttributes redirect) {
        if (amount != null && amount.signum() <= 0) {
            redirect.addFlashAttribute("error", "Amount must be greater than 0.");
        } else {
            run(redirect, "Payment recorded.", () ->
                    gym.recordPayment(new PaymentRequest(id, membershipId, paymentDate, amount, validUntil), auth.getName()));
        }
        return "redirect:/gym/members/" + id;
    }

    @PostMapping("/payments/{id}/delete")
    String deletePayment(@PathVariable Integer id, @RequestParam(required = false) Integer memberId,
                         Authentication auth, RedirectAttributes redirect) {
        run(redirect, "Payment deleted.", () -> gym.deletePayment(id, auth.getName()));
        return memberId != null ? "redirect:/gym/members/" + memberId : "redirect:/gym/payments";
    }

    // ---- Payments report -------------------------------------------------------

    @GetMapping("/payments")
    String payments(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                    Model model) {
        LocalDate end = to != null ? to : LocalDate.now();
        LocalDate start = from != null ? from : end.minusDays(30);
        model.addAttribute("from", start);
        model.addAttribute("to", end);
        try {
            var rows = gym.paymentsBetween(start, end);
            model.addAttribute("payments", rows);
            model.addAttribute("total", rows.stream().map(r -> r.getAmount()).reduce(BigDecimal.ZERO, BigDecimal::add));
        } catch (ApiException e) {
            model.addAttribute("payments", java.util.List.of());
            model.addAttribute("total", BigDecimal.ZERO);
            model.addAttribute("error", e.getMessage());
        }
        return "gym/payments";
    }

    // ---- Trainers --------------------------------------------------------------

    @GetMapping("/trainers")
    String trainers(Model model) {
        model.addAttribute("trainers", gym.listTrainers());
        return "gym/trainers";
    }

    @PostMapping({"/trainers", "/trainers/{id}"})
    String saveTrainer(@PathVariable(required = false) Integer id, @Valid @ModelAttribute TrainerRequest req,
                       BindingResult errors, Authentication auth, RedirectAttributes redirect) {
        if (errors.hasErrors()) {
            redirect.addFlashAttribute("error", describe(errors));
        } else {
            run(redirect, id == null ? "Trainer added." : "Trainer updated.",
                    () -> gym.saveTrainer(id, req, auth.getName()));
        }
        return "redirect:/gym/trainers";
    }

    @PostMapping("/trainers/{id}/delete")
    String deleteTrainer(@PathVariable Integer id, Authentication auth, RedirectAttributes redirect) {
        run(redirect, "Trainer deleted.", () -> gym.deleteTrainer(id, auth.getName()));
        return "redirect:/gym/trainers";
    }

    // ---- Membership types --------------------------------------------------------

    @GetMapping("/memberships")
    String memberships(Model model) {
        model.addAttribute("memberships", gym.listMemberships());
        return "gym/memberships";
    }

    @PostMapping({"/memberships", "/memberships/{id}"})
    String saveMembership(@PathVariable(required = false) Integer id, @Valid @ModelAttribute MembershipRequest req,
                          BindingResult errors, Authentication auth, RedirectAttributes redirect) {
        if (errors.hasErrors()) {
            redirect.addFlashAttribute("error", describe(errors));
        } else {
            run(redirect, id == null ? "Membership type added." : "Membership type updated.",
                    () -> gym.saveMembership(id, req, auth.getName()));
        }
        return "redirect:/gym/memberships";
    }

    @PostMapping("/memberships/{id}/delete")
    String deleteMembership(@PathVariable Integer id, Authentication auth, RedirectAttributes redirect) {
        run(redirect, "Membership type deleted.", () -> gym.deleteMembership(id, auth.getName()));
        return "redirect:/gym/memberships";
    }

    // ---- helpers -------------------------------------------------------------------

    private static boolean run(RedirectAttributes redirect, String success, Runnable action) {
        try {
            action.run();
            redirect.addFlashAttribute("success", success);
            return true;
        } catch (ApiException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            return false;
        }
    }

    private static String describe(BindingResult errors) {
        return errors.getFieldErrors().stream()
                .map(e -> e.getField() + ": " + (e.isBindingFailure() ? "invalid value" : e.getDefaultMessage()))
                .collect(Collectors.joining("; "));
    }
}
