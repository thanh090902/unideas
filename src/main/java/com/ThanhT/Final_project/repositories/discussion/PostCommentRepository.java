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

    // Dung de gom so luong comment theo tung post trong 1 lan goi (xem CoursePostServiceImpl.list(),
    // cung cach batch voi ReactionServiceImpl.summarizeForPosts).
    List<PostCommentEntity> findByPost_IdIn(List<Long> postIds);

    // Tac gia cua moi comment da co tren 1 bai - dung de tinh "nguoi da tham gia thread" khi co
    // comment moi (xem NotificationServiceImpl.notifyNewComment()).
    @Query("select distinct c.author.id from PostCommentEntity c where c.post.id = :postId")
    List<Long> findDistinctAuthorIdsByPost_Id(Long postId);
}
