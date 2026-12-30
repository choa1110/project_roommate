package com.hyun.project_roommate.repository;

import com.hyun.project_roommate.domain.FreePost;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface FreePostRepository extends JpaRepository<FreePost, Long> {

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths={"writer"})
    List<FreePost> findByCampusOrderByIdDesc(String campus, Pageable pageable);

    // 스크롤 내렸을 때 (방금 본 마지막 글 ID보다 작은 애들만 limit 개수만큼)
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths={"writer"})
    List<FreePost> findByCampusAndIdLessThanOrderByIdDesc(String campus, Long id, Pageable pageable);

    List<FreePost> findByWriter_EmailOrderByCreatedDateDesc(String email);
}

