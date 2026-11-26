import { axiosClient, unwrap } from "@/lib/axiosClient";
import type { AdminOverviewResponse, ApiResponse, CourseStatsResponse } from "@/lib/types";

export const adminStatsApi = {
  overview: () => unwrap(axiosClient.get<ApiResponse<AdminOverviewResponse>>("/admin/stats/overview")),

  courses: () => unwrap(axiosClient.get<ApiResponse<CourseStatsResponse[]>>("/admin/stats/courses")),

  // Tai PDF ve may nguoi dung - response dang blob (khong phai JSON nhu cac API khac) nen khong
  // qua unwrap(). Dung link <a> an + click() de trigger download, roi don dep ngay sau do.
  async downloadReportPdf(): Promise<void> {
    const res = await axiosClient.get<Blob>("/admin/stats/report.pdf", { responseType: "blob" });
    const url = URL.createObjectURL(res.data);
    const link = document.createElement("a");
    link.href = url;
    link.download = `unideas-statistics-report-${new Date().toISOString().slice(0, 10)}.pdf`;
    document.body.appendChild(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(url);
  },
};
