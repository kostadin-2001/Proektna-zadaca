package com.example.usermgmt.gym.dto;

import com.example.usermgmt.gym.entity.Payment;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PaymentResponse(Integer id, Integer memberId, String memberName,
                              Integer membershipId, String membershipName,
                              LocalDate paymentDate, BigDecimal amount, LocalDate validUntil,
                              boolean valid) {

    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(p.getId(), p.getMember().getId(), p.getMember().getFullName(),
                p.getMembership().getId(), p.getMembership().getName(),
                p.getPaymentDate(), p.getAmount(), p.getValidUntil(), p.isValidOn(LocalDate.now()));
    }
}
