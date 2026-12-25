package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.dto.response.AdminOverviewResponse;
import com.ThanhT.Final_project.dto.response.CourseStatsResponse;
import com.ThanhT.Final_project.enums.UserRole;
import com.ThanhT.Final_project.report.AdminStatsReportBuilder;
import com.ThanhT.Final_project.repositories.auth.UserRepository;
import com.ThanhT.Final_project.repositories.course.CourseRatingRepository;
import com.ThanhT.Final_project.repositories.course.CourseRepository;
import com.ThanhT.Final_project.repositories.discussion.CoursePostRepository;
import com.ThanhT.Final_project.repositories.enrollment.EnrollmentRepository;
import com.ThanhT.Final_project.service.interfaces.AdminStatsService;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminStatsServiceImpl implements AdminStatsService {

    CourseRepository courseRepository;
    UserRepository userRepository;
    EnrollmentRepository enrollmentRepository;
    CoursePostRepository coursePostRepository;
    CourseRatingRepository courseRatingRepository;
    AdminStatsReportBuilder adminStatsReportBuilder;

    private static final int TOP_N = 5;

    // A course needs >= this threshold of ratings to be ranked as "most loved" - prevents a single
    // 5-star rating from jumping to the top of the list and skewing the statistics.
    private static final long MIN_RATINGS_FOR_RANKING = 3;

    // ================= OVERVIEW (overview + top-5) =================
    @Override
    @Transactional
    public AdminOverviewResponse getOverview() {
        return buildOverview(buildCourseStats());
    }

    // ================= PER-COURSE STATS (table on the admin stats page) =================
    @Override
    @Transactional
    public List<CourseStatsResponse> getCourseStats() {
        return buildCourseStats();
    }

    // ================= EXPORT PDF =================
    @Override
    @Transactional
    public byte[] generateReportPdf() {
        List<CourseStatsResponse> allStats = buildCourseStats();
        AdminOverviewResponse overview = buildOverview(allStats);
        return adminStatsReportBuilder.build(overview, allStats);
    }

    private AdminOverviewResponse buildOverview(List<CourseStatsResponse> allStats) {
        long totalRatings = allStats.stream().mapToLong(CourseStatsResponse::ratingCount).sum();
        double weightedSum = allStats.stream().mapToDouble(s -> s.avgRating() * s.ratingCount()).sum();
        double platformAvgRating = totalRatings == 0 ? 0.0 : weightedSum / totalRatings;

        List<CourseStatsResponse> topByMembers = allStats.stream()
                .sorted(Comparator.comparingLong(CourseStatsResponse::memberCount).reversed())
                .limit(TOP_N)
                .toList();
        List<CourseStatsResponse> topByPosts = allStats.stream()
                .sorted(Comparator.comparingLong(CourseStatsResponse::postCount).reversed())
                .limit(TOP_N)
                .toList();
        List<CourseStatsResponse> topRated = allStats.stream()
                .filter(s -> s.ratingCount() >= MIN_RATINGS_FOR_RANKING)
                .sorted(Comparator.comparingDouble(CourseStatsResponse::avgRating).reversed())
                .limit(TOP_N)
                .toList();

        return new AdminOverviewResponse(
                courseRepository.count(),
                userRepository.countByRole(UserRole.STUDENT),
                userRepository.countByRole(UserRole.INSTRUCTOR),
                coursePostRepository.count(),
                totalRatings,
                platformAvgRating,
                topByMembers,
                topByPosts,
                topRated
        );
    }

    private List<CourseStatsResponse> buildCourseStats() {

        Map<Long, Long> memberCounts = toCountMap(enrollmentRepository.countByCourseGrouped());
        Map<Long, Long> postCounts = toCountMap(coursePostRepository.countByCourseGrouped());
        Map<Long, double[]> ratingAgg = toRatingMap(courseRatingRepository.aggregateByCourse());

        return courseRepository.findAll().stream()
                .map(course -> {
                    double[] rating = ratingAgg.getOrDefault(course.getId(), new double[]{0.0, 0.0});
                    return new CourseStatsResponse(
                            course.getUuid(),
                            course.getTitle(),
                            course.getInstructor().getFullName(),
                            memberCounts.getOrDefault(course.getId(), 0L),
                            postCounts.getOrDefault(course.getId(), 0L),
                            rating[0],
                            (long) rating[1],
                            course.getCreatedAt()
                    );
                })
                .toList();
    }

    private Map<Long, Long> toCountMap(List<Object[]> rows) {
        Map<Long, Long> map = new HashMap<>();
        for (Object[] row : rows) {
            map.put((Long) row[0], (Long) row[1]);
        }
        return map;
    }

    private Map<Long, double[]> toRatingMap(List<Object[]> rows) {
        Map<Long, double[]> map = new HashMap<>();
        for (Object[] row : rows) {
            Long courseId = (Long) row[0];
            double avg = ((Number) row[1]).doubleValue();
            long count = ((Number) row[2]).longValue();
            map.put(courseId, new double[]{avg, count});
        }
        return map;
    }
}
