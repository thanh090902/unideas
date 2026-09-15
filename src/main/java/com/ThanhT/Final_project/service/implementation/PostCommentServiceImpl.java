package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.config.CurrentUserProvider;
import com.ThanhT.Final_project.dto.request.CommentCreateRequest;
import com.ThanhT.Final_project.dto.response.CommentResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.discussion.CoursePostEntity;
import com.ThanhT.Final_project.entities.discussion.PostCommentEntity;
import com.ThanhT.Final_project.exception.AppException;
import com.ThanhT.Final_project.exception.ErrorCode;
import com.ThanhT.Final_project.mappers.CommentMapper;
import com.ThanhT.Final_project.repositories.discussion.CoursePostRepository;
import com.ThanhT.Final_project.repositories.discussion.PostCommentRepository;
import com.ThanhT.Final_project.service.interfaces.PostCommentService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class PostCommentServiceImpl implements PostCommentService {

    CoursePostRepository coursePostRepository;
    PostCommentRepository postCommentRepository;
    CommentMapper commentMapper;
    CurrentUserProvider currentUserProvider;

    // ================= CREATE =================
    @Override
    @Transactional
    public CommentResponse create(UUID postUuid, CommentCreateRequest request) {

        CoursePostEntity post = findPost(postUuid);
        UserEntity currentUser = currentUserProvider.getCurrentUser();

        PostCommentEntity comment = new PostCommentEntity();
        comment.setPost(post);
        comment.setAuthor(currentUser);
        comment.setContent(request.content());
        postCommentRepository.save(comment);

        return commentMapper.toResponse(comment);
    }

    // ================= LIST =================
    @Override
    @Transactional
    public List<CommentResponse> list(UUID postUuid) {
        CoursePostEntity post = findPost(postUuid);
        return postCommentRepository.findByPost_IdOrderByCreatedAtAsc(post.getId()).stream()
                .map(commentMapper::toResponse)
                .toList();
    }

    private CoursePostEntity findPost(UUID postUuid) {
        return coursePostRepository.findByUuid(postUuid)
                .orElseThrow(() -> new AppException(ErrorCode.POST_NOT_FOUND));
    }
}
