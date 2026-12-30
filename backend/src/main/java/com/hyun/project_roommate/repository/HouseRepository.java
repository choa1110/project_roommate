package com.hyun.project_roommate.repository;

import com.hyun.project_roommate.domain.House;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface HouseRepository extends JpaRepository<House, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    java.util.Optional<House> findLockedById(Long id);

    boolean existsByWriterAndCampusAndTitleIgnoreCaseAndAddressIgnoreCase(com.hyun.project_roommate.domain.Member writer, String campus, String title, String address);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths={"writer"})
    List<House> findByCampusOrderByCreatedDateDesc(String campus);

    List<House> findByWriter_EmailOrderByCreatedDateDesc(String email);
}