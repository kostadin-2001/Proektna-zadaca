package com.example.usermgmt.gym.service;

import com.example.usermgmt.exception.ApiException;
import com.example.usermgmt.gym.dto.GymReport;
import com.example.usermgmt.gym.dto.GymRequests.MemberRequest;
import com.example.usermgmt.gym.dto.GymRequests.MembershipRequest;
import com.example.usermgmt.gym.dto.GymRequests.PaymentRequest;
import com.example.usermgmt.gym.dto.GymRequests.TrainerRequest;
import com.example.usermgmt.gym.dto.PaymentResponse;
import com.example.usermgmt.gym.entity.GymMember;
import com.example.usermgmt.gym.entity.Membership;
import com.example.usermgmt.gym.entity.Payment;
import com.example.usermgmt.gym.entity.Trainer;
import com.example.usermgmt.gym.repository.GymMemberRepository;
import com.example.usermgmt.gym.repository.GymMemberRepository.MemberRow;
import com.example.usermgmt.gym.repository.MembershipRepository;
import com.example.usermgmt.gym.repository.PaymentRepository;
import com.example.usermgmt.gym.repository.PaymentRepository.PaymentDetails;
import com.example.usermgmt.gym.repository.TrainerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static net.logstash.logback.argument.StructuredArguments.kv;

/**
 * All gym operations. Each write runs in one database transaction (document section 6.5),
 * and every change is logged with structured fields (gym_event, ids, amounts, actor),
 * which show up as searchable fields in Kibana.
 */
@Service
public class GymService {

    private static final Logger log = LoggerFactory.getLogger("gym.audit");

    private final GymMemberRepository members;
    private final TrainerRepository trainers;
    private final MembershipRepository memberships;
    private final PaymentRepository payments;

    public GymService(GymMemberRepository members, TrainerRepository trainers,
                      MembershipRepository memberships, PaymentRepository payments) {
        this.members = members;
        this.trainers = trainers;
        this.memberships = memberships;
        this.payments = payments;
    }

    // ---- Members -----------------------------------------------------------

    @Transactional(readOnly = true)
    public List<MemberRow> listMembers() {
        return members.findAllWithMembershipStatus();
    }

    @Transactional(readOnly = true)
    public List<MemberRow> activeMembers() {
        return members.findActiveMembers();
    }

    @Transactional(readOnly = true)
    public GymMember getMember(Integer id) {
        return members.findById(id).orElseThrow(() -> notFound("Member"));
    }

    @Transactional(readOnly = true)
    public boolean isMemberActive(Integer id) {
        getMember(id);
        return members.isMemberActive(id);
    }

    @Transactional
    public GymMember createMember(MemberRequest req, String actor) {
        if (members.existsByEmailIgnoreCase(req.email())) {
            throw new ApiException(HttpStatus.CONFLICT, "A member with this email already exists");
        }
        GymMember m = new GymMember();
        apply(m, req);
        members.save(m);
        log.info("Gym member created: {} {} {} {}", kv("gym_event", "member_created"),
                kv("memberId", m.getId()), kv("memberName", m.getFullName()), kv("actor", actor));
        return m;
    }

    @Transactional
    public GymMember updateMember(Integer id, MemberRequest req, String actor) {
        GymMember m = getMember(id);
        if (members.existsByEmailIgnoreCaseAndIdNot(req.email(), id)) {
            throw new ApiException(HttpStatus.CONFLICT, "A member with this email already exists");
        }
        apply(m, req);
        log.info("Gym member updated: {} {} {} {}", kv("gym_event", "member_updated"),
                kv("memberId", id), kv("memberName", m.getFullName()), kv("actor", actor));
        return m;
    }

    @Transactional
    public void deleteMember(Integer id, String actor) {
        GymMember m = getMember(id);
        if (payments.existsByMemberId(id)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "This member has payments and can't be deleted (payments must belong to a member)");
        }
        members.delete(m);
        log.info("Gym member deleted: {} {} {} {}", kv("gym_event", "member_deleted"),
                kv("memberId", id), kv("memberName", m.getFullName()), kv("actor", actor));
    }

    private void apply(GymMember m, MemberRequest req) {
        m.setFirstName(req.firstName().trim());
        m.setLastName(req.lastName().trim());
        m.setEmail(req.email().trim());
        m.setPhone(blankToNull(req.phone()));
        m.setJoinDate(req.joinDate() != null ? req.joinDate()
                : m.getJoinDate() != null ? m.getJoinDate() : LocalDate.now());
    }

    // ---- Trainers ----------------------------------------------------------

    @Transactional(readOnly = true)
    public List<Trainer> listTrainers() {
        return trainers.findAllByOrderByLastNameAscFirstNameAsc();
    }

    @Transactional
    public Trainer saveTrainer(Integer id, TrainerRequest req, String actor) {
        Trainer t = id == null ? new Trainer() : trainers.findById(id).orElseThrow(() -> notFound("Trainer"));
        t.setFirstName(req.firstName().trim());
        t.setLastName(req.lastName().trim());
        t.setSpecialty(blankToNull(req.specialty()));
        trainers.save(t);
        log.info("Trainer saved: {} {} {}", kv("gym_event", id == null ? "trainer_created" : "trainer_updated"),
                kv("trainerId", t.getId()), kv("actor", actor));
        return t;
    }

    @Transactional
    public void deleteTrainer(Integer id, String actor) {
        trainers.delete(trainers.findById(id).orElseThrow(() -> notFound("Trainer")));
        log.info("Trainer deleted: {} {} {}", kv("gym_event", "trainer_deleted"), kv("trainerId", id), kv("actor", actor));
    }

    // ---- Membership types --------------------------------------------------

    @Transactional(readOnly = true)
    public List<Membership> listMemberships() {
        return memberships.findAllByOrderByDurationDaysAsc();
    }

    @Transactional
    public Membership saveMembership(Integer id, MembershipRequest req, String actor) {
        boolean duplicate = id == null
                ? memberships.existsByNameIgnoreCase(req.name().trim())
                : memberships.existsByNameIgnoreCaseAndIdNot(req.name().trim(), id);
        if (duplicate) {
            throw new ApiException(HttpStatus.CONFLICT, "A membership with this name already exists");
        }
        Membership ms = id == null ? new Membership() : memberships.findById(id).orElseThrow(() -> notFound("Membership"));
        ms.setName(req.name().trim());
        ms.setDurationDays(req.durationDays());
        ms.setPrice(req.price());
        memberships.save(ms);
        log.info("Membership type saved: {} {} {} {} {}",
                kv("gym_event", id == null ? "membership_created" : "membership_updated"),
                kv("membershipId", ms.getId()), kv("membershipName", ms.getName()),
                kv("price", ms.getPrice()), kv("actor", actor));
        return ms;
    }

    @Transactional
    public void deleteMembership(Integer id, String actor) {
        Membership ms = memberships.findById(id).orElseThrow(() -> notFound("Membership"));
        if (payments.existsByMembershipId(id)) {
            throw new ApiException(HttpStatus.CONFLICT, "This membership type has payments and can't be deleted");
        }
        memberships.delete(ms);
        log.info("Membership type deleted: {} {} {}", kv("gym_event", "membership_deleted"),
                kv("membershipId", id), kv("actor", actor));
    }

    // ---- Payments ----------------------------------------------------------

    @Transactional(readOnly = true)
    public List<PaymentResponse> paymentsOfMember(Integer memberId) {
        GymMember m = getMember(memberId);
        return payments.findByMemberId(m.getId()).stream().map(PaymentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<PaymentDetails> paymentsBetween(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "'From' date must be before 'to' date");
        }
        return payments.findDetailsBetween(from, to);
    }

    @Transactional
    public PaymentResponse recordPayment(PaymentRequest req, String actor) {
        GymMember member = getMember(req.memberId());
        Membership ms = memberships.findById(req.membershipId()).orElseThrow(() -> notFound("Membership"));

        Payment p = new Payment();
        p.setMember(member);
        p.setMembership(ms);
        p.setPaymentDate(req.paymentDate() != null ? req.paymentDate() : LocalDate.now());
        p.setAmount(req.amount() != null ? req.amount() : ms.getPrice());
        p.setValidUntil(req.validUntil() != null ? req.validUntil() : p.getPaymentDate().plusDays(ms.getDurationDays()));

        try {
            payments.saveAndFlush(p);   // the trg_check_payment_dates trigger runs here
        } catch (DataAccessException e) {
            String reason = databaseMessage(e);
            log.warn("Payment rejected by database: {} {} {} {}", kv("gym_event", "payment_rejected"),
                    kv("memberId", member.getId()), kv("reason", reason), kv("actor", actor));
            throw new ApiException(HttpStatus.BAD_REQUEST, reason);
        }

        log.info("Payment recorded: {} {} {} {} {} {} {}", kv("gym_event", "payment_created"),
                kv("paymentId", p.getId()), kv("memberId", member.getId()), kv("memberName", member.getFullName()),
                kv("membershipName", ms.getName()), kv("amount", p.getAmount()), kv("actor", actor));
        return PaymentResponse.from(p);
    }

    @Transactional
    public Integer deletePayment(Integer id, String actor) {
        Payment p = payments.findById(id).orElseThrow(() -> notFound("Payment"));
        Integer memberId = p.getMember().getId();
        payments.delete(p);
        log.info("Payment deleted: {} {} {} {} {}", kv("gym_event", "payment_deleted"),
                kv("paymentId", id), kv("memberId", memberId), kv("amount", p.getAmount()), kv("actor", actor));
        return memberId;
    }

    // ---- Reports -----------------------------------------------------------

    @Transactional(readOnly = true)
    public GymReport report() {
        LocalDate today = LocalDate.now();
        List<MemberRow> active = members.findActiveMembers();
        List<MemberRow> expiringSoon = active.stream()
                .filter(r -> !r.getValidUntil().isAfter(today.plusDays(7)))
                .toList();
        return new GymReport(
                members.count(),
                active.size(),
                trainers.count(),
                payments.totalIncome(),
                payments.incomeBetween(today.minusDays(30), today),
                payments.statsPerMembership(),
                expiringSoon);
    }

    // ---- helpers -----------------------------------------------------------

    private static ApiException notFound(String what) {
        return new ApiException(HttpStatus.NOT_FOUND, what + " not found");
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    /** First line of the PostgreSQL error, e.g. the message raised by the trigger. */
    private static String databaseMessage(DataAccessException e) {
        Throwable root = NestedExceptionUtils.getMostSpecificCause(e);
        String msg = root.getMessage() == null ? "Database error" : root.getMessage();
        msg = msg.lines().findFirst().orElse(msg);
        return msg.startsWith("ERROR: ") ? msg.substring(7) : msg;
    }
}
