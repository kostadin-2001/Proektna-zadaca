package com.example.usermgmt.gym.repository;

import com.example.usermgmt.gym.entity.GymMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface GymMemberRepository extends JpaRepository<GymMember, Integer> {

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Integer id);

    /** Every member with the latest valid_until of their payments (null if they never paid). */
    @Query(value = """
            SELECT m.member_id AS "id", m.first_name AS "firstName", m.last_name AS "lastName",
                   m.email AS "email", m.phone AS "phone", m.join_date AS "joinDate",
                   MAX(p.valid_until) AS "validUntil"
            FROM members m
            LEFT JOIN payments p ON p.member_id = m.member_id
            GROUP BY m.member_id
            ORDER BY m.last_name, m.first_name
            """, nativeQuery = true)
    List<MemberRow> findAllWithMembershipStatus();

    /** Document section 7.1: members whose latest valid_until is today or later. */
    @Query(value = """
            SELECT m.member_id AS "id", m.first_name AS "firstName", m.last_name AS "lastName",
                   m.email AS "email", m.phone AS "phone", m.join_date AS "joinDate",
                   MAX(p.valid_until) AS "validUntil"
            FROM members m
            JOIN payments p ON p.member_id = m.member_id
            GROUP BY m.member_id
            HAVING MAX(p.valid_until) >= CURRENT_DATE
            ORDER BY MAX(p.valid_until)
            """, nativeQuery = true)
    List<MemberRow> findActiveMembers();

    /** Calls the database function is_member_active() from section 6.3. */
    @Query(value = "SELECT is_member_active(:memberId)", nativeQuery = true)
    boolean isMemberActive(@Param("memberId") Integer memberId);

    interface MemberRow {
        Integer getId();
        String getFirstName();
        String getLastName();
        String getEmail();
        String getPhone();
        LocalDate getJoinDate();
        LocalDate getValidUntil();

        default boolean isActive() {
            return getValidUntil() != null && !getValidUntil().isBefore(LocalDate.now());
        }
    }
}
