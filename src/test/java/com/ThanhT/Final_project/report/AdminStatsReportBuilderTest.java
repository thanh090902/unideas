package com.ThanhT.Final_project.report;

import com.ThanhT.Final_project.dto.response.AdminOverviewResponse;
import com.ThanhT.Final_project.dto.response.CourseStatsResponse;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AdminStatsReportBuilderTest {

    private final AdminStatsReportBuilder builder = new AdminStatsReportBuilder();

    // Smoke test: doesn't compare pixels, just confirms it renders a valid PDF (see the docx/pdf skill's
    // "verify the output" - always look at the actual output before reporting done, but for a unit test,
    // checking the %PDF magic header is enough to catch a render that produces broken HTML/CSS).
    @Test
    void build_producesValidNonEmptyPdf_withFullData() {
        CourseStatsResponse course = new CourseStatsResponse(
                UUID.randomUUID(), "Java Fundamentals", "Instructor A",
                42L, 8L, 4.6, 5L, LocalDateTime.now()
        );
        AdminOverviewResponse overview = new AdminOverviewResponse(
                1L, 40L, 3L, 8L, 5L, 4.6,
                List.of(course), List.of(course), List.of(course)
        );

        byte[] pdf = builder.build(overview, List.of(course));

        assertThat(pdf).isNotEmpty();
        assertThat(new String(pdf, 0, 5, java.nio.charset.StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }

    @Test
    void build_handlesEmptyCourseListAndNoTopRated_withoutThrowing() {
        AdminOverviewResponse overview = new AdminOverviewResponse(
                0L, 0L, 0L, 0L, 0L, 0.0,
                List.of(), List.of(), List.of()
        );

        byte[] pdf = builder.build(overview, List.of());

        assertThat(pdf).isNotEmpty();
        assertThat(new String(pdf, 0, 5, java.nio.charset.StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    }
}
