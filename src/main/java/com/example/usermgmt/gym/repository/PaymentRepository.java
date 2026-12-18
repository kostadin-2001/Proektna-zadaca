package com.example.usermgmt.gym.repository;

import com.example.usermgmt.gym.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Integer> {

    @Query("""
            SELECT p FROM Payment p JOIN FETCH p.membership
            WHERE p.member.id = :memberId
            ORDER BY p.paymentDate DESC, p.id DESC
            """)
    List<Payment> findByMemberId(@Param("memberId") Integer memberId);

    boolean existsByMemberId(Integer memberId);

    boolean existsByMembershipId(Integer membershipId);

    /** Reads the payment_details view (section 6.1), filtered by payment date (uses idx_payments_date). */
    @Query(value = """
            SELECT payment_id AS "paymentId", first_name AS "firstName", last_name AS "lastName",
                   membership_name AS "membershipName", payment_date AS "paymentDate",
                   amount AS "amount", valid_until AS "validUntil"
            FROM payment_details
            WHERE payment_date BETWEEN :from AND :to
            ORDER BY payment_date DESC, payment_id DESC
            """, nativeQuery = true)
    List<PaymentDetails> findDetailsBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Section 5.3, example 4: total income. */
    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p")
    BigDecimal totalIncome();

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.paymentDate BETWEEN :from AND :to")
    BigDecimal incomeBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Section 5.3, example 5: number of payments (and income) per membership type. */
    @Query(value = """
            SELECT ms.name AS "name", COUNT(p.payment_id) AS "payments",
                   COALESCE(SUM(p.amount), 0) AS "income"
            FROM memberships ms
            LEFT JOIN payments p ON p.membership_id = ms.membership_id
            GROUP BY ms.name
            ORDER BY COUNT(p.payment_id) DESC, ms.name
            """, nativeQuery = true)
    List<MembershipStats> statsPerMembership();

    interface PaymentDetails {
        Integer getPaymentId();
        String getFirstName();
        String getLastName();
        String getMembershipName();
        LocalDate getPaymentDate();
        BigDecimal getAmount();
        LocalDate getValidUntil();
    }

    interface MembershipStats {
        String getName();
        Long getPayments();
        BigDecimal getIncome();
    }
}
