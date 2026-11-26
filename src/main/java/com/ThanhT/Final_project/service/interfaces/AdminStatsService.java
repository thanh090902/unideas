package com.ThanhT.Final_project.service.interfaces;

import com.ThanhT.Final_project.dto.response.AdminOverviewResponse;
import com.ThanhT.Final_project.dto.response.CourseStatsResponse;

import java.util.List;

public interface AdminStatsService {

    // Tong quan toan he thong: so lieu + top-5 theo thanh vien / bai post / rating trung binh
    // (xem AdminStatsServiceImpl ve nguong toi thieu de vao bang xep hang "duoc yeu thich nhat").
    AdminOverviewResponse getOverview();

    // Thong ke day du cho tung khoa hoc - hau thuan bang sap xep duoc tren trang admin stats.
    List<CourseStatsResponse> getCourseStats();

    // Render 1 bao cao PDF thuong hieu Unideas tu cung du lieu voi getOverview()/getCourseStats().
    byte[] generateReportPdf();
}
