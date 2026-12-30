package com.hyun.project_roommate.repository;

import com.hyun.project_roommate.domain.ChatBlock;
import org.springframework.data.jpa.repository.*;
import java.util.List;
import java.util.Set;

public interface ChatBlockRepository extends JpaRepository<ChatBlock, Long> {
    List<ChatBlock> findByOwnerId(Long owner);
    boolean existsByOwnerIdAndTargetId(Long owner, Long target);
    void deleteByOwnerIdAndTargetId(Long owner, Long target);

    @Query("select case when b.ownerId=?1 then b.targetId else b.ownerId end from ChatBlock b where b.ownerId=?1 or b.targetId=?1")
    Set<Long> excluded(Long member);

    default boolean blocked(Long a, Long b) {
        return existsByOwnerIdAndTargetId(a,b) || existsByOwnerIdAndTargetId(b,a);
    }
}
