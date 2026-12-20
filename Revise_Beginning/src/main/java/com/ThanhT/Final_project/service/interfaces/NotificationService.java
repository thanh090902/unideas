package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.response.NotificationResponse;
import com.ThanhT.Final_project.dto.response.UnreadCountResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseCheerEntity;
import com.ThanhT.Final_project.entities.discussion.CoursePostEntity;
import com.ThanhT.Final_project.entities.discussion.PostCommentEntity;

import java.util.List;
import java.util.UUID;

public interface NotificationService {

    void notifyNewPost(CoursePostEntity post);

    void notifyNewComment(PostCommentEntity comment);

    void notifyCheer(UserEntity student, CourseCheerEntity cheer);

    List<NotificationResponse> listMine(int limit);

    UnreadCountResponse unreadCount();

    void markRead(UUID notificationUuid);

    void markAllRead();
}
