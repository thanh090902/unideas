package com.ThanhT.Final_project.entities.assessment;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;

// "Snapshots" the question content (with the answers already shuffled) right when the attempt starts -
// it no longer keeps an FK to ExamQuestionEntity (the question bank). Thanks to this, the instructor
// editing/deleting/replacing questions in the bank at any time never affects the grading history of
// attempts already taken.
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

    // Already in the SHUFFLED order for this attempt.
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private List<String> options;

    // The position in "options" (already shuffled above) that is the correct answer - compared directly
    // against selectedOptionIndex, no need to convert back through the original order.
    @Column(name = "correct_option_index", nullable = false)
    private Integer correctOptionIndex;

    @Column(name = "selected_option_index")
    private Integer selectedOptionIndex;

    @Column(name = "order_index", nullable = false)
    private Integer orderIndex;
}
