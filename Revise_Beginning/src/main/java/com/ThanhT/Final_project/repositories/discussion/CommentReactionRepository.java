package com.ThanhT.Final_project.repositories.discussion;

import com.ThanhT.Final_project.entities.discussion.CommentReactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CommentReactionRepository extends JpaRepository<CommentReactionEntity, Long> {

    Optional<CommentReactionEntity> findByComment_IdAndUser_Id(Long commentId, Long userId);

    List<CommentReactionEntity> findByComment_Id(Long commentId);

    List<CommentReactionEntity> findByComment_IdIn(List<Long> commentIds);

    void deleteByComment_IdAndUser_Id(Long commentId, Long userId);
}
