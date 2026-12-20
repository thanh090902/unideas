package com.ThanhT.Final_project.repositories.discussion;

import com.ThanhT.Final_project.entities.discussion.PostCommentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PostCommentRepository extends JpaRepository<PostCommentEntity, Long> {

    Optional<PostCommentEntity> findByUuid(UUID uuid);

    List<PostCommentEntity> findByPost_IdOrderByCreatedAtAsc(Long postId);
}
