import { axiosClient, unwrap } from "@/lib/axiosClient";
import type { AdminOverviewResponse, ApiResponse, CourseStatsResponse } from "@/lib/types";

export const adminStatsApi = {
  overview: () => unwrap(axiosClient.get<ApiResponse<AdminOverviewResponse>>("/admin/stats/overview")),

  courses: () => unwrap(axiosClient.get<ApiResponse<CourseStatsResponse[]>>("/admin/stats/courses")),

  // Download the PDF to the user's machine - the response is a blob (not JSON like the other APIs), so it
  // doesn't go through unwrap(). Uses a hidden <a> link + click() to trigger the download, then cleans up right after.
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
