package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.response.AdminOverviewResponse;
import com.ThanhT.Final_project.dto.response.CourseStatsResponse;

import java.util.List;

public interface AdminStatsService {

    // System-wide overview: figures + top-5 by members / posts / average rating
    // (see AdminStatsServiceImpl for the minimum threshold to enter the "most popular" ranking).
    AdminOverviewResponse getOverview();

    // Full per-course stats - backs the sortable table on the admin stats page.
    List<CourseStatsResponse> getCourseStats();

    // Renders a Unideas-branded PDF report from the same data as getOverview()/getCourseStats().
    byte[] generateReportPdf();
}
