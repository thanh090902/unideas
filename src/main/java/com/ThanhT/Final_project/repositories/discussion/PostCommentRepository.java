package com.ThanhT.Final_project.repositories.discussion;

import com.ThanhT.Final_project.entities.discussion.PostCommentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PostCommentRepository extends JpaRepository<PostCommentEntity, Long> {

    Optional<PostCommentEntity> findByUuid(UUID uuid);

    List<PostCommentEntity> findByPost_IdOrderByCreatedAtAsc(Long postId);

    // Used to aggregate the comment count per post in a single call (see CoursePostServiceImpl.list(),
    // same batching approach as ReactionServiceImpl.summarizeForPosts).
    List<PostCommentEntity> findByPost_IdIn(List<Long> postIds);

    // The author of every existing comment on a post - used to compute "who has already
    // participated in the thread" when a new comment comes in (see NotificationServiceImpl.notifyNewComment()).
    @Query("select distinct c.author.id from PostCommentEntity c where c.post.id = :postId")
    List<Long> findDistinctAuthorIdsByPost_Id(Long postId);
}
