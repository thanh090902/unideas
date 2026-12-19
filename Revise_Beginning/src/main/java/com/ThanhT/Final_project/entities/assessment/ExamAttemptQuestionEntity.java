package com.ThanhT.Final_project.entities.assessment;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;

// "Chup" han noi dung cau hoi (da xao tron dap an) ngay luc bat dau lam bai - KHONG con giu FK toi
// ExamQuestionEntity (ngan hang) nua. Nho vay giang vien sua/xoa/thay cau hoi trong ngan hang bat
// cu luc nao cung khong anh huong gi den lich su cham diem cac luot da lam truoc do.
@Entity
@Table(
        name = "exam_attempt_questions",
        indexes = {
                @Index(name = "idx_exam_attempt_questions_attempt_id", columnList = "attempt_id")
        }
)
@Getter
@Setter
public class ExamAttemptQuestionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "attempt_id", nullable = false)
    private ExamAttemptEntity attempt;

    @Column(name = "question_text", nullable = false, columnDefinition = "text")
    private String questionText;

    // Da o dung thu tu XAO TRON cho luot lam nay.
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private List<String> options;

    // Vi tri trong "options" (da xao tron o tren) la dap an dung - so sanh truc tiep voi
    // selectedOptionIndex, khong can quy doi qua thu tu goc nua.
    @Column(name = "correct_option_index", nullable = false)
    private Integer correctOptionIndex;

    @Column(name = "selected_option_index")
    private Integer selectedOptionIndex;

    @Column(name = "order_index", nullable = false)
    private Integer orderIndex;
}
