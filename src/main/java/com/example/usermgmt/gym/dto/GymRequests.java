package com.example.usermgmt.gym.dto;

import jakarta.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Request bodies (REST API) and form objects (web UI) for the gym module. */
public final class GymRequests {

    private GymRequests() {
    }

    public record MemberRequest(
            @NotBlank @Size(max = 40) String firstName,
            @NotBlank @Size(max = 40) String lastName,
            @NotBlank @Email @Size(max = 100) String email,
            @Size(max = 20) String phone,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate joinDate) {
    }

    public record TrainerRequest(
            @NotBlank @Size(max = 40) String firstName,
            @NotBlank @Size(max = 40) String lastName,
            @Size(max = 80) String specialty) {
    }

    public record MembershipRequest(
            @NotBlank @Size(max = 40) String name,
            @NotNull @Positive Integer durationDays,
            @NotNull @PositiveOrZero @Digits(integer = 6, fraction = 2) BigDecimal price) {
    }

    /**
     * paymentDate defaults to today, amount to the membership price,
     * validUntil to paymentDate + membership duration.
     */
    public record PaymentRequest(
            @NotNull Integer memberId,
            @NotNull Integer membershipId,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate paymentDate,
            @Positive @Digits(integer = 6, fraction = 2) BigDecimal amount,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate validUntil) {
    }
}
