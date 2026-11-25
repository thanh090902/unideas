package com.ThanhT.Final_project.mq.cheer;

import com.ThanhT.Final_project.entities.course.CourseCheerEntity;
import com.ThanhT.Final_project.entities.enrollment.EnrollmentEntity;
import com.ThanhT.Final_project.repositories.course.CourseCheerRepository;
import com.ThanhT.Final_project.repositories.enrollment.EnrollmentRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class CheerEmailListener {

    private final CourseCheerRepository courseCheerRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final JavaMailSender mailSender;

    @Value("${app.urgency.mail-from}")
    private String mailFrom;

    @RabbitListener(queues = CheerMQConfig.QUEUE_CHEER_EMAIL)
    @Transactional
    public void onCheerSent(CheerSentEvent event) {

        CourseCheerEntity cheer = courseCheerRepository.findById(event.getCheerId()).orElse(null);
        if (cheer == null) return; // event khong khop ban ghi nao - bo qua thay vi crash consumer

        // Truy lai danh sach hoc vien enroll TAI THOI DIEM xu ly (khong dong goi san trong event) -
        // giong tinh than UrgentDetectedEvent chi mang id, listener tu truy van du lieu moi nhat.
        for (EnrollmentEntity enrollment : enrollmentRepository.findByCourse_Id(cheer.getCourse().getId())) {
            sendCheerEmail(cheer, enrollment);
        }
    }

    private void sendCheerEmail(CourseCheerEntity cheer, EnrollmentEntity enrollment) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(mailFrom);
            message.setTo(enrollment.getUser().getEmail());
            message.setSubject("[Unideas] %s".formatted(cheer.getMessage()));
            message.setText("""
                    Giang vien %s gui loi dong vien toi ban trong khoa hoc "%s":

                    %s

                    Tiep tuc hoc tap that tot nhe!""".formatted(
                    cheer.getInstructor().getFullName(),
                    cheer.getCourse().getTitle(),
                    cheer.getMessage()
            ));
            mailSender.send(message);
        } catch (Exception e) {
            // 1 dia chi mail loi (vd chua cau hinh SMTP that) khong duoc lam dung ca vong gui cho
            // nhung hoc vien con lai - log lai va tiep tuc, giong UrgencyServiceImpl.sendEscalationEmail.
            log.error("Could not send cheer email to user {} for cheer {}: {}",
                    enrollment.getUser().getId(), cheer.getUuid(), e.getMessage());
        }
    }
}
