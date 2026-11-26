package com.ThanhT.Final_project.repositories.discussion;

import com.ThanhT.Final_project.entities.discussion.PostReactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PostReactionRepository extends JpaRepository<PostReactionEntity, Long> {

    Optional<PostReactionEntity> findByPost_IdAndUser_Id(Long postId, Long userId);

    List<PostReactionEntity> findByPost_Id(Long postId);

    List<PostReactionEntity> findByPost_IdIn(List<Long> postIds);

    void deleteByPost_IdAndUser_Id(Long postId, Long userId);
}
