package com.ThanhT.Final_project.service;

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
import com.ThanhT.Final_project.service.implementation.ReactionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReactionServiceImplTest {

    @Mock
    PostReactionRepository postReactionRepository;
    @Mock
    CommentReactionRepository commentReactionRepository;
    @Mock
    CoursePostRepository coursePostRepository;
    @Mock
    PostCommentRepository postCommentRepository;
    @Mock
    CurrentUserProvider currentUserProvider;

    ReactionServiceImpl reactionService;

    UUID postUuid = UUID.randomUUID();
    UUID commentUuid = UUID.randomUUID();
    UserEntity user;
    CoursePostEntity post;
    PostCommentEntity comment;

    @BeforeEach
    void setUp() {
        reactionService = new ReactionServiceImpl(
                postReactionRepository, commentReactionRepository, coursePostRepository, postCommentRepository, currentUserProvider
        );

        user = new UserEntity();
        user.setId(1L);
        user.setUuid(UUID.randomUUID());

        post = new CoursePostEntity();
        post.setId(100L);
        post.setUuid(postUuid);

        comment = new PostCommentEntity();
        comment.setId(200L);
        comment.setUuid(commentUuid);
    }

    @Test
    void reactToPost_createsNewReaction_whenNoneExists() {
        when(currentUserProvider.getCurrentUser()).thenReturn(user);
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.of(post));
        when(postReactionRepository.findByPost_IdAndUser_Id(100L, 1L)).thenReturn(Optional.empty());
        when(postReactionRepository.findByPost_Id(100L)).thenReturn(List.of(reaction(user, ReactionType.LIKE)));

        ReactionSummaryResponse response = reactionService.reactToPost(postUuid, ReactionType.LIKE);

        ArgumentCaptor<PostReactionEntity> captor = ArgumentCaptor.forClass(PostReactionEntity.class);
        verify(postReactionRepository).save(captor.capture());
        assertThat(captor.getValue().getReactionType()).isEqualTo(ReactionType.LIKE);
        assertThat(captor.getValue().getPost()).isEqualTo(post);
        assertThat(captor.getValue().getUser()).isEqualTo(user);
        assertThat(response.totalCount()).isEqualTo(1);
        assertThat(response.myReaction()).isEqualTo(ReactionType.LIKE);
    }

    @Test
    void reactToPost_updatesExistingRow_whenAlreadyReacted_doesNotDuplicate() {
        when(currentUserProvider.getCurrentUser()).thenReturn(user);
        PostReactionEntity existing = reaction(user, ReactionType.LIKE);
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.of(post));
        when(postReactionRepository.findByPost_IdAndUser_Id(100L, 1L)).thenReturn(Optional.of(existing));
        when(postReactionRepository.findByPost_Id(100L)).thenReturn(List.of(existing));

        reactionService.reactToPost(postUuid, ReactionType.LOVE);

        ArgumentCaptor<PostReactionEntity> captor = ArgumentCaptor.forClass(PostReactionEntity.class);
        verify(postReactionRepository, times(1)).save(captor.capture());
        assertThat(captor.getValue()).isSameAs(existing);
        assertThat(existing.getReactionType()).isEqualTo(ReactionType.LOVE);
    }

    @Test
    void unreactToPost_deletesExistingReaction() {
        when(currentUserProvider.getCurrentUser()).thenReturn(user);
        PostReactionEntity existing = reaction(user, ReactionType.LIKE);
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.of(post));
        when(postReactionRepository.findByPost_IdAndUser_Id(100L, 1L)).thenReturn(Optional.of(existing));

        reactionService.unreactToPost(postUuid);

        verify(postReactionRepository).delete(existing);
    }

    @Test
    void unreactToPost_throws_whenNoReactionExists() {
        when(currentUserProvider.getCurrentUser()).thenReturn(user);
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.of(post));
        when(postReactionRepository.findByPost_IdAndUser_Id(100L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reactionService.unreactToPost(postUuid))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.REACTION_NOT_FOUND);
    }

    @Test
    void reactToComment_createsNewReaction_whenNoneExists() {
        when(currentUserProvider.getCurrentUser()).thenReturn(user);
        when(postCommentRepository.findByUuid(commentUuid)).thenReturn(Optional.of(comment));
        when(commentReactionRepository.findByComment_IdAndUser_Id(200L, 1L)).thenReturn(Optional.empty());
        when(commentReactionRepository.findByComment_Id(200L))
                .thenReturn(List.of(commentReaction(user, ReactionType.HAHA)));

        ReactionSummaryResponse response = reactionService.reactToComment(commentUuid, ReactionType.HAHA);

        verify(commentReactionRepository).save(any(CommentReactionEntity.class));
        assertThat(response.totalCount()).isEqualTo(1);
        assertThat(response.myReaction()).isEqualTo(ReactionType.HAHA);
    }

    @Test
    void unreactToComment_throws_whenNoReactionExists() {
        when(postCommentRepository.findByUuid(commentUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reactionService.unreactToComment(commentUuid))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.COMMENT_NOT_FOUND);
    }

    @Test
    void summarizeForPosts_aggregatesCountsByTypeAndMyReaction() {
        when(currentUserProvider.getCurrentUser()).thenReturn(user);
        UserEntity otherUser = new UserEntity();
        otherUser.setId(2L);

        when(postReactionRepository.findByPost_IdIn(List.of(100L))).thenReturn(List.of(
                reaction(user, ReactionType.LIKE),
                reaction(otherUser, ReactionType.LIKE),
                reaction(otherUser, ReactionType.ANGRY)
        ));

        Map<Long, ReactionSummaryResponse> result = reactionService.summarizeForPosts(List.of(100L));

        ReactionSummaryResponse summary = result.get(100L);
        assertThat(summary.totalCount()).isEqualTo(3);
        assertThat(summary.countsByType().get(ReactionType.LIKE)).isEqualTo(2);
        assertThat(summary.countsByType().get(ReactionType.ANGRY)).isEqualTo(1);
        assertThat(summary.myReaction()).isEqualTo(ReactionType.LIKE);
    }

    @Test
    void summarizeForPosts_returnsEmptyMap_whenNoPostIds() {
        Map<Long, ReactionSummaryResponse> result = reactionService.summarizeForPosts(List.of());

        assertThat(result).isEmpty();
        verifyNoInteractions(postReactionRepository);
    }

    private PostReactionEntity reaction(UserEntity reactor, ReactionType type) {
        PostReactionEntity r = new PostReactionEntity();
        r.setPost(post);
        r.setUser(reactor);
        r.setReactionType(type);
        return r;
    }

    private CommentReactionEntity commentReaction(UserEntity reactor, ReactionType type) {
        CommentReactionEntity r = new CommentReactionEntity();
        r.setComment(comment);
        r.setUser(reactor);
        r.setReactionType(type);
        return r;
    }
}
