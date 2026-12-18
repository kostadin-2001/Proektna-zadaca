package com.example.usermgmt.gym.api;

import com.example.usermgmt.gym.dto.GymReport;
import com.example.usermgmt.gym.dto.GymRequests.MemberRequest;
import com.example.usermgmt.gym.dto.GymRequests.MembershipRequest;
import com.example.usermgmt.gym.dto.GymRequests.PaymentRequest;
import com.example.usermgmt.gym.dto.GymRequests.TrainerRequest;
import com.example.usermgmt.gym.dto.PaymentResponse;
import com.example.usermgmt.gym.entity.GymMember;
import com.example.usermgmt.gym.entity.Membership;
import com.example.usermgmt.gym.entity.Trainer;
import com.example.usermgmt.gym.repository.GymMemberRepository.MemberRow;
import com.example.usermgmt.gym.repository.PaymentRepository.PaymentDetails;
import com.example.usermgmt.gym.service.GymService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * REST API for the gym. GET is open to both roles; every write needs SUPER_ADMIN
 * (enforced in SecurityConfig).
 */
@RestController
@RequestMapping("/api/gym")
public class GymApiController {

    private final GymService gym;

    public GymApiController(GymService gym) {
        this.gym = gym;
    }

    // Members
    @GetMapping("/members")
    public List<MemberRow> members(@RequestParam(defaultValue = "false") boolean activeOnly) {
        return activeOnly ? gym.activeMembers() : gym.listMembers();
    }

    @GetMapping("/members/{id}")
    public GymMember member(@PathVariable Integer id) {
        return gym.getMember(id);
    }

    @GetMapping("/members/{id}/active")
    public Map<String, Object> memberActive(@PathVariable Integer id) {
        return Map.of("memberId", id, "active", gym.isMemberActive(id));
    }

    @GetMapping("/members/{id}/payments")
    public List<PaymentResponse> memberPayments(@PathVariable Integer id) {
        return gym.paymentsOfMember(id);
    }

    @PostMapping("/members")
    @ResponseStatus(HttpStatus.CREATED)
    public GymMember createMember(@Valid @RequestBody MemberRequest req, Authentication auth) {
        return gym.createMember(req, auth.getName());
    }

    @PutMapping("/members/{id}")
    public GymMember updateMember(@PathVariable Integer id, @Valid @RequestBody MemberRequest req, Authentication auth) {
        return gym.updateMember(id, req, auth.getName());
    }

    @DeleteMapping("/members/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMember(@PathVariable Integer id, Authentication auth) {
        gym.deleteMember(id, auth.getName());
    }

    // Trainers
    @GetMapping("/trainers")
    public List<Trainer> trainers() {
        return gym.listTrainers();
    }

    @PostMapping("/trainers")
    @ResponseStatus(HttpStatus.CREATED)
    public Trainer createTrainer(@Valid @RequestBody TrainerRequest req, Authentication auth) {
        return gym.saveTrainer(null, req, auth.getName());
    }

    @PutMapping("/trainers/{id}")
    public Trainer updateTrainer(@PathVariable Integer id, @Valid @RequestBody TrainerRequest req, Authentication auth) {
        return gym.saveTrainer(id, req, auth.getName());
    }

    @DeleteMapping("/trainers/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTrainer(@PathVariable Integer id, Authentication auth) {
        gym.deleteTrainer(id, auth.getName());
    }

    // Membership types
    @GetMapping("/memberships")
    public List<Membership> memberships() {
        return gym.listMemberships();
    }

    @PostMapping("/memberships")
    @ResponseStatus(HttpStatus.CREATED)
    public Membership createMembership(@Valid @RequestBody MembershipRequest req, Authentication auth) {
        return gym.saveMembership(null, req, auth.getName());
    }

    @PutMapping("/memberships/{id}")
    public Membership updateMembership(@PathVariable Integer id, @Valid @RequestBody MembershipRequest req,
                                       Authentication auth) {
        return gym.saveMembership(id, req, auth.getName());
    }

    @DeleteMapping("/memberships/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMembership(@PathVariable Integer id, Authentication auth) {
        gym.deleteMembership(id, auth.getName());
    }

    // Payments
    @GetMapping("/payments")
    public List<PaymentDetails> payments(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now();
        return gym.paymentsBetween(from != null ? from : end.minusDays(30), end);
    }

    @PostMapping("/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse recordPayment(@Valid @RequestBody PaymentRequest req, Authentication auth) {
        return gym.recordPayment(req, auth.getName());
    }

    @DeleteMapping("/payments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePayment(@PathVariable Integer id, Authentication auth) {
        gym.deletePayment(id, auth.getName());
    }

    // Reports
    @GetMapping("/report")
    public GymReport report() {
        return gym.report();
    }
}
