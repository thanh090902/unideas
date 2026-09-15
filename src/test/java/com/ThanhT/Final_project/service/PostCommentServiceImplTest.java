package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.CommentCreateRequest;
import com.ThanhT.Final_project.dto.response.CommentResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.discussion.CoursePostEntity;
import com.ThanhT.Final_project.entities.discussion.PostCommentEntity;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.CommentMapper;
import com.ThanhT.Final_project.repositories.discussion.CoursePostRepository;
import com.ThanhT.Final_project.repositories.discussion.PostCommentRepository;
import com.ThanhT.Final_project.service.implementation.PostCommentServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PostCommentServiceImplTest {

    @Mock
    CoursePostRepository coursePostRepository;
    @Mock
    PostCommentRepository postCommentRepository;
    @Mock
    CurrentUserProvider currentUserProvider;

    CommentMapper commentMapper = new CommentMapper();

    PostCommentServiceImpl postCommentService;

    UUID postUuid = UUID.randomUUID();
    UserEntity author;
    CoursePostEntity post;

    @BeforeEach
    void setUp() {
        postCommentService = new PostCommentServiceImpl(
                coursePostRepository, postCommentRepository, commentMapper, currentUserProvider
        );

        author = new UserEntity();
        author.setId(1L);
        author.setUuid(UUID.randomUUID());
        author.setRole(UserRole.STUDENT);
        author.setFullName("Student A");

        post = new CoursePostEntity();
        post.setId(50L);
        post.setUuid(postUuid);
    }

    @Test
    void create_savesComment_whenPostExists() {
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.of(post));
        when(currentUserProvider.getCurrentUser()).thenReturn(author);

        CommentResponse response = postCommentService.create(postUuid, new CommentCreateRequest("noi dung binh luan"));

        assertThat(response.content()).isEqualTo("noi dung binh luan");
        assertThat(response.authorName()).isEqualTo("Student A");
        verify(postCommentRepository).save(any(PostCommentEntity.class));
    }

    @Test
    void create_throws_whenPostNotFound() {
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> postCommentService.create(postUuid, new CommentCreateRequest("x")))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.POST_NOT_FOUND);

        verify(postCommentRepository, never()).save(any());
    }

    @Test
    void list_returnsCommentsInAscendingOrder() {
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.of(post));
        PostCommentEntity c1 = comment("comment 1");
        PostCommentEntity c2 = comment("comment 2");
        when(postCommentRepository.findByPost_IdOrderByCreatedAtAsc(50L)).thenReturn(List.of(c1, c2));

        List<CommentResponse> result = postCommentService.list(postUuid);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).content()).isEqualTo("comment 1");
        assertThat(result.get(1).content()).isEqualTo("comment 2");
    }

    @Test
    void list_throws_whenPostNotFound() {
        when(coursePostRepository.findByUuid(postUuid)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> postCommentService.list(postUuid))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(ErrorCode.POST_NOT_FOUND);
    }

    private PostCommentEntity comment(String content) {
        PostCommentEntity c = new PostCommentEntity();
        c.setId(1L);
        c.setUuid(UUID.randomUUID());
        c.setAuthor(author);
        c.setContent(content);
        return c;
    }
}
