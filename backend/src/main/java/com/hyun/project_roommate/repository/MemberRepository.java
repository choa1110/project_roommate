package com.hyun.project_roommate.repository;

import com.hyun.project_roommate.domain.Member;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<Member> findLockedByEmail(String email);
    boolean existsByCampusEmailHashAndIdNot(String hash, Long id);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<Member> findLockedById(Long id);
    java.util.List<Member> findBySuspendedTrueOrderByIdAsc();
    @org.springframework.data.jpa.repository.Query("""
            select count(m) from Member m where m.id = ?1 and m.email = ?2 and m.sessionVersion = ?3
            and m.provider <> 'deleted' and (m.suspended = false or ?4 = true)
            and (?5 = true or (m.campusEmailHash is not null and m.campusVerifiedUntil > ?6 and m.gender is not null))
            """)
    long matchingSession(long id, String email, long version, boolean accountOnly, boolean onboarding, java.time.Instant now);
    Optional<Member> findByEmail(String email);
}