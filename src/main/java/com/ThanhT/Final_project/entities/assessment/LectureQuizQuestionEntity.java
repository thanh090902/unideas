package com.ThanhT.Final_project.entities.assessment;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;

@Entity
@Table(
        name = "lecture_quiz_questions",
        indexes = {
                @Index(name = "idx_lecture_quiz_questions_quiz_id", columnList = "quiz_id")
        }
)
@Getter
@Setter
public class LectureQuizQuestionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quiz_id", nullable = false)
    private LectureQuizEntity quiz;

    @Column(name = "question_text", nullable = false, columnDefinition = "text")
    private String questionText;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private List<String> options;

    // Never include this field in the response DTO before the student submits the quiz - see QuizMapper.
    @Column(name = "correct_option_index", nullable = false)
    private Integer correctOptionIndex;

    @Column(name = "order_index", nullable = false)
    private Integer orderIndex;
}
