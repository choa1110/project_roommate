package com.hyun.project_roommate.repository;

import com.hyun.project_roommate.domain.House;
import com.hyun.project_roommate.domain.HouseLike;
import com.hyun.project_roommate.domain.Member;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface HouseLikeRepository extends JpaRepository<HouseLike, Long> {
    @org.springframework.data.jpa.repository.Query("select l.house.id from HouseLike l where l.member = :member order by l.id desc")
    java.util.List<Long> likedHouseIds(@org.springframework.data.repository.query.Param("member") Member member);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"house", "house.writer"})
    java.util.List<HouseLike> findByMemberOrderByIdDesc(Member member);

    void deleteByHouse(House house);
    Optional<HouseLike> findByMemberAndHouse(Member member, House house);
}