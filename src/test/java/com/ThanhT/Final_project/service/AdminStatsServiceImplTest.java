package com.ThanhT.Final_project.service;

import com.ThanhT.Final_project.dto.response.AdminOverviewResponse;
import com.ThanhT.Final_project.dto.response.CourseStatsResponse;
import com.ThanhT.Final_project.entities.auth.UserEntity;
import com.ThanhT.Final_project.entities.course.CourseEntity;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.report.AdminStatsReportBuilder;
import com.ThanhT.Final_project.repositories.auth.UserRepository;
import com.ThanhT.Final_project.repositories.course.CourseRatingRepository;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.repositories.discussion.CoursePostRepository;
import com.ThanhT.Final_project.repositories.enrollment.EnrollmentRepository;
import com.ThanhT.Final_project.service.implementation.AdminStatsServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminStatsServiceImplTest {

    @Mock
    CourseRepository courseRepository;
    @Mock
    UserRepository userRepository;
    @Mock
    EnrollmentRepository enrollmentRepository;
    @Mock
    CoursePostRepository coursePostRepository;
    @Mock
    CourseRatingRepository courseRatingRepository;
    @Mock
    AdminStatsReportBuilder adminStatsReportBuilder;

    AdminStatsServiceImpl adminStatsService;

    UserEntity instructor;
    CourseEntity popularCourse;
    CourseEntity quietCourse;

    @BeforeEach
    void setUp() {
        adminStatsService = new AdminStatsServiceImpl(
                courseRepository, userRepository, enrollmentRepository, coursePostRepository,
                courseRatingRepository, adminStatsReportBuilder
        );

        instructor = new UserEntity();
        instructor.setId(1L);
        instructor.setFullName("Instructor A");

        popularCourse = new CourseEntity();
        popularCourse.setId(10L);
        popularCourse.setUuid(UUID.randomUUID());
        popularCourse.setTitle("Popular Course");
        popularCourse.setInstructor(instructor);

        quietCourse = new CourseEntity();
        quietCourse.setId(20L);
        quietCourse.setUuid(UUID.randomUUID());
        quietCourse.setTitle("Quiet Course");
        quietCourse.setInstructor(instructor);

        when(courseRepository.findAll()).thenReturn(List.of(popularCourse, quietCourse));
        // Only getOverview()/generateReportPdf() use these aggregate counts, not getCourseStats() -
        // mark them lenient to avoid UnnecessaryStubbingException in tests that only call getCourseStats().
        lenient().when(courseRepository.count()).thenReturn(2L);
        lenient().when(userRepository.countByRole(UserRole.STUDENT)).thenReturn(40L);
        lenient().when(userRepository.countByRole(UserRole.INSTRUCTOR)).thenReturn(3L);
        lenient().when(coursePostRepository.count()).thenReturn(15L);

        when(enrollmentRepository.countByCourseGrouped()).thenReturn(List.<Object[]>of(
                new Object[]{10L, 30L}
        )); // quietCourse = 0 members (missing from grouped result)
        when(coursePostRepository.countByCourseGrouped()).thenReturn(List.<Object[]>of(
                new Object[]{10L, 12L}
        ));
        when(courseRatingRepository.aggregateByCourse()).thenReturn(List.<Object[]>of(
                new Object[]{10L, 4.5, 4L}
        )); // quietCourse has 0 ratings
    }

    @Test
    void getCourseStats_joinsAggregatesPerCourse_andZeroFillsMissingCourse() {
        List<CourseStatsResponse> stats = adminStatsService.getCourseStats();

        assertThat(stats).hasSize(2);

        CourseStatsResponse popular = stats.stream().filter(s -> s.courseUuid().equals(popularCourse.getUuid())).findFirst().orElseThrow();
        assertThat(popular.memberCount()).isEqualTo(30L);
        assertThat(popular.postCount()).isEqualTo(12L);
        assertThat(popular.avgRating()).isEqualTo(4.5);
        assertThat(popular.ratingCount()).isEqualTo(4L);

        CourseStatsResponse quiet = stats.stream().filter(s -> s.courseUuid().equals(quietCourse.getUuid())).findFirst().orElseThrow();
        assertThat(quiet.memberCount()).isZero();
        assertThat(quiet.postCount()).isZero();
        assertThat(quiet.avgRating()).isZero();
        assertThat(quiet.ratingCount()).isZero();
    }

    @Test
    void getOverview_ranksTopByMembersAndPosts_andExcludesUnderRatedCourseFromTopRated() {
        AdminOverviewResponse overview = adminStatsService.getOverview();

        assertThat(overview.totalCourses()).isEqualTo(2L);
        assertThat(overview.totalStudents()).isEqualTo(40L);
        assertThat(overview.totalInstructors()).isEqualTo(3L);
        assertThat(overview.totalPosts()).isEqualTo(15L);
        assertThat(overview.totalRatings()).isEqualTo(4L);
        assertThat(overview.platformAvgRating()).isEqualTo(4.5);

        assertThat(overview.topByMembers()).hasSize(2);
        assertThat(overview.topByMembers().get(0).title()).isEqualTo("Popular Course");

        // quietCourse has 0 ratings (< MIN_RATINGS_FOR_RANKING), so it must not be ranked as "most loved";
        // popularCourse has 4 ratings, so it gets ranked.
        assertThat(overview.topRated()).hasSize(1);
        assertThat(overview.topRated().get(0).title()).isEqualTo("Popular Course");
    }

    @Test
    void getOverview_topRatedIsEmpty_whenNoCourseHasEnoughRatings() {
        when(courseRatingRepository.aggregateByCourse()).thenReturn(List.<Object[]>of(
                new Object[]{10L, 5.0, 1L}
        ));

        AdminOverviewResponse overview = adminStatsService.getOverview();

        assertThat(overview.topRated()).isEmpty();
    }

    @Test
    void generateReportPdf_delegatesToReportBuilder_withOverviewAndCourseStats() {
        byte[] fakePdf = {1, 2, 3};
        when(adminStatsReportBuilder.build(any(), any())).thenReturn(fakePdf);

        byte[] result = adminStatsService.generateReportPdf();

        assertThat(result).isEqualTo(fakePdf);
        verify(adminStatsReportBuilder).build(any(AdminOverviewResponse.class), any());
    }
}
