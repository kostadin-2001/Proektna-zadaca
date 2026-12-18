package com.example.usermgmt.gym.dto;

import com.example.usermgmt.gym.repository.GymMemberRepository.MemberRow;
import com.example.usermgmt.gym.repository.PaymentRepository.MembershipStats;

import java.math.BigDecimal;
import java.util.List;

/** Overview numbers for the owner / manager (document section 2.2). */
public record GymReport(long totalMembers,
                        long activeMembers,
                        long trainers,
                        BigDecimal totalIncome,
                        BigDecimal incomeLast30Days,
                        List<MembershipStats> perMembership,
                        List<MemberRow> expiringSoon) {
}
