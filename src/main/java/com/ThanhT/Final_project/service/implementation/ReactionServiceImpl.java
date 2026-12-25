package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.response.ReactionSummaryResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.discussion.CommentReactionEntity;
import com.ThanhT.Final_project.entities.discussion.CoursePostEntity;
import com.ThanhT.Final_project.entities.discussion.PostCommentEntity;
import com.ThanhT.Final_project.entities.discussion.PostReactionEntity;
import com.ThanhT.Final_project.enums.ReactionType;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.repositories.discussion.CommentReactionRepository;
import com.ThanhT.Final_project.repositories.discussion.CoursePostRepository;
import com.ThanhT.Final_project.repositories.discussion.PostCommentRepository;
import com.ThanhT.Final_project.repositories.discussion.PostReactionRepository;
import com.ThanhT.Final_project.service.interfaces.ReactionService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ReactionServiceImpl implements ReactionService {

    PostReactionRepository postReactionRepository;
    CommentReactionRepository commentReactionRepository;
    CoursePostRepository coursePostRepository;
    PostCommentRepository postCommentRepository;
    CurrentUserProvider currentUserProvider;

    // ================= REACT TO POST (upsert - changing the type is an UPDATE, not a new row) =================
    @Override
    @Transactional
    public ReactionSummaryResponse reactToPost(UUID postUuid, ReactionType type) {
        CoursePostEntity post = coursePostRepository.findByUuid(postUuid)
                .orElseThrow(() -> new AppException(ErrorCode.POST_NOT_FOUND));
        UserEntity currentUser = currentUserProvider.getCurrentUser();

        PostReactionEntity reaction = postReactionRepository.findByPost_IdAndUser_Id(post.getId(), currentUser.getId())
                .orElseGet(PostReactionEntity::new);
        reaction.setPost(post);
        reaction.setUser(currentUser);
        reaction.setReactionType(type);
        postReactionRepository.save(reaction);

        return summarizePost(post.getId(), currentUser.getId());
    }

    // ================= UNREACT TO POST =================
    @Override
    @Transactional
    public void unreactToPost(UUID postUuid) {
        CoursePostEntity post = coursePostRepository.findByUuid(postUuid)
                .orElseThrow(() -> new AppException(ErrorCode.POST_NOT_FOUND));
        UserEntity currentUser = currentUserProvider.getCurrentUser();

        PostReactionEntity reaction = postReactionRepository.findByPost_IdAndUser_Id(post.getId(), currentUser.getId())
                .orElseThrow(() -> new AppException(ErrorCode.REACTION_NOT_FOUND));
        postReactionRepository.delete(reaction);
    }

    // ================= REACT TO COMMENT =================
    @Override
    @Transactional
    public ReactionSummaryResponse reactToComment(UUID commentUuid, ReactionType type) {
        PostCommentEntity comment = postCommentRepository.findByUuid(commentUuid)
                .orElseThrow(() -> new AppException(ErrorCode.COMMENT_NOT_FOUND));
        UserEntity currentUser = currentUserProvider.getCurrentUser();

        CommentReactionEntity reaction = commentReactionRepository
                .findByComment_IdAndUser_Id(comment.getId(), currentUser.getId())
                .orElseGet(CommentReactionEntity::new);
        reaction.setComment(comment);
        reaction.setUser(currentUser);
        reaction.setReactionType(type);
        commentReactionRepository.save(reaction);

        return summarizeComment(comment.getId(), currentUser.getId());
    }

    // ================= UNREACT TO COMMENT =================
    @Override
    @Transactional
    public void unreactToComment(UUID commentUuid) {
        PostCommentEntity comment = postCommentRepository.findByUuid(commentUuid)
                .orElseThrow(() -> new AppException(ErrorCode.COMMENT_NOT_FOUND));
        UserEntity currentUser = currentUserProvider.getCurrentUser();

        CommentReactionEntity reaction = commentReactionRepository
                .findByComment_IdAndUser_Id(comment.getId(), currentUser.getId())
                .orElseThrow(() -> new AppException(ErrorCode.REACTION_NOT_FOUND));
        commentReactionRepository.delete(reaction);
    }

    // ================= BATCH SUMMARY (used by list()/create() for posts and comments) =================
    @Override
    @Transactional
    public Map<Long, ReactionSummaryResponse> summarizeForPosts(List<Long> postIds) {
        if (postIds.isEmpty()) return Map.of();
        Long currentUserId = currentUserProvider.getCurrentUser().getId();
        List<PostReactionEntity> reactions = postReactionRepository.findByPost_IdIn(postIds);
        Map<Long, List<PostReactionEntity>> byPost = reactions.stream()
                .collect(Collectors.groupingBy(r -> r.getPost().getId()));

        Map<Long, ReactionSummaryResponse> result = new HashMap<>();
        for (Long postId : postIds) {
            result.put(postId, summarize(byPost.getOrDefault(postId, List.of()),
                    r -> r.getReactionType(), r -> r.getUser().getId(), currentUserId));
        }
        return result;
    }

    @Override
    @Transactional
    public Map<Long, ReactionSummaryResponse> summarizeForComments(List<Long> commentIds) {
        if (commentIds.isEmpty()) return Map.of();
        Long currentUserId = currentUserProvider.getCurrentUser().getId();
        List<CommentReactionEntity> reactions = commentReactionRepository.findByComment_IdIn(commentIds);
        Map<Long, List<CommentReactionEntity>> byComment = reactions.stream()
                .collect(Collectors.groupingBy(r -> r.getComment().getId()));

        Map<Long, ReactionSummaryResponse> result = new HashMap<>();
        for (Long commentId : commentIds) {
            result.put(commentId, summarize(byComment.getOrDefault(commentId, List.of()),
                    r -> r.getReactionType(), r -> r.getUser().getId(), currentUserId));
        }
        return result;
    }

    // ================= HELPER =================

    private ReactionSummaryResponse summarizePost(Long postId, Long currentUserId) {
        return summarize(postReactionRepository.findByPost_Id(postId),
                PostReactionEntity::getReactionType, r -> r.getUser().getId(), currentUserId);
    }

    private ReactionSummaryResponse summarizeComment(Long commentId, Long currentUserId) {
        return summarize(commentReactionRepository.findByComment_Id(commentId),
                CommentReactionEntity::getReactionType, r -> r.getUser().getId(), currentUserId);
    }

    private <T> ReactionSummaryResponse summarize(
            List<T> reactions,
            java.util.function.Function<T, ReactionType> typeOf,
            java.util.function.Function<T, Long> userIdOf,
            Long currentUserId
    ) {
        Map<ReactionType, Long> countsByType = new EnumMap<>(ReactionType.class);
        ReactionType myReaction = null;

        for (T reaction : reactions) {
            ReactionType type = typeOf.apply(reaction);
            countsByType.merge(type, 1L, Long::sum);
            if (userIdOf.apply(reaction).equals(currentUserId)) {
                myReaction = type;
            }
        }

        return new ReactionSummaryResponse(reactions.size(), countsByType, myReaction);
    }
}
