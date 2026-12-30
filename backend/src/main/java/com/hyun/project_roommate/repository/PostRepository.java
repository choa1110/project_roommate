package com.hyun.project_roommate.repository;

import com.hyun.project_roommate.domain.Post;
import org.springframework.data.jpa.repository.JpaRepository;
import com.hyun.project_roommate.domain.Gender;

import java.util.List;

public interface PostRepository extends JpaRepository<Post, Long> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths={"writer"})
    List<Post> findByCampusAndGenderOrderByCreatedDateDesc(String campus, Gender gender);
    List<Post> findByWriter_EmailOrderByCreatedDateDesc(String email);
}