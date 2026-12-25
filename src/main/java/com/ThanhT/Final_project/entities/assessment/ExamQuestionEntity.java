package com.ThanhT.Final_project.entities.assessment;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;

@Entity
@Table(
        name = "exam_question_bank",
        indexes = {
                @Index(name = "idx_exam_question_bank_exam_id", columnList = "exam_id")
        }
)
@Getter
@Setter
public class ExamQuestionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "exam_id", nullable = false)
    private CourseExamEntity exam;

    @Column(name = "question_text", nullable = false, columnDefinition = "text")
    private String questionText;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private List<String> options;

    // Never include this field in the response DTO while the exam is in progress - see ExamMapper.
    @Column(name = "correct_option_index", nullable = false)
    private Integer correctOptionIndex;
}
