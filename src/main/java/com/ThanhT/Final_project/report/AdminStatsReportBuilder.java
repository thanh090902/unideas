package com.ThanhT.Final_project.report;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.ThanhT.Final_project.dto.response.AdminOverviewResponse;
import com.ThanhT.Final_project.dto.response.CourseStatsResponse;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

// Renders the admin stats report as a PDF from HTML/CSS (openhtmltopdf) instead of drawing each
// point with raw PDFBox - the same branding spirit as EmailTemplateBuilder (reusing the
// ACCENT/HEADER_BG colors + logo) so emails and the PDF report look like the same system. Not
// split into a separate interface, for the same reason as EmailTemplateBuilder: this is
// infrastructure helper code, not business logic that needs its own mock.
@Component
public class AdminStatsReportBuilder {

    private static final Resource LOGO_RESOURCE = new ClassPathResource("email/unideas-logo.png");

    private static final String ACCENT = "#e0984a";
    private static final String HEADER_BG = "#181511";
    private static final String TEXT = "#2b2621";
    private static final String MUTED = "#7a7268";
    private static final String BORDER = "#ece6dc";
    private static final String SURFACE = "#f4f1ec";

    private static final DateTimeFormatter GENERATED_AT_FORMAT = DateTimeFormatter.ofPattern("MMMM d, yyyy 'at' HH:mm");

    public byte[] build(AdminOverviewResponse overview, List<CourseStatsResponse> courseStats) {
        String html = buildHtml(overview, courseStats);

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            builder.withHtmlContent(html, null);
            builder.toStream(out);
            builder.run();
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String buildHtml(AdminOverviewResponse overview, List<CourseStatsResponse> courseStats) {
        String logoBase64 = encodeLogo();
        long maxMembers = courseStats.stream().mapToLong(CourseStatsResponse::memberCount).max().orElse(0);
        long maxPosts = courseStats.stream().mapToLong(CourseStatsResponse::postCount).max().orElse(0);

        return "<!DOCTYPE html><html xmlns=\"http://www.w3.org/1999/xhtml\"><head><meta charset=\"UTF-8\"/><style>" + css() + "</style></head><body>"
                + header(logoBase64)
                + "<div class=\"content\">"
                + statTiles(overview)
                + barSection("Top courses by members", overview.topByMembers(), CourseStatsResponse::memberCount, Math.max(maxMembers, 1))
                + barSection("Top courses by posts", overview.topByPosts(), CourseStatsResponse::postCount, Math.max(maxPosts, 1))
                + topRatedCourses(overview.topRated())
                + allCoursesTable(courseStats)
                + "</div>"
                + footer()
                + "</body></html>";
    }

    private String header(String logoBase64) {
        return "<table class=\"header\" width=\"100%\"><tr>"
                + "<td class=\"header-logo\"><img src=\"data:image/png;base64," + logoBase64 + "\" width=\"44\" height=\"44\" alt=\"Unideas\"/></td>"
                + "<td class=\"header-text\">"
                + "<div class=\"header-title\">Unideas</div>"
                + "<div class=\"header-subtitle\">Platform Statistics Report</div>"
                + "</td>"
                + "<td class=\"header-date\">Generated " + LocalDateTime.now().format(GENERATED_AT_FORMAT) + "</td>"
                + "</tr></table>";
    }

    private String statTiles(AdminOverviewResponse overview) {
        return "<table class=\"tiles\" width=\"100%\"><tr>"
                + tile("Courses", String.valueOf(overview.totalCourses()))
                + tile("Students", String.valueOf(overview.totalStudents()))
                + tile("Instructors", String.valueOf(overview.totalInstructors()))
                + tile("Discussion posts", String.valueOf(overview.totalPosts()))
                + tile("Platform avg. rating", formatRating(overview.platformAvgRating()) + " / 5")
                + "</tr></table>";
    }

    private String tile(String label, String value) {
        return "<td class=\"tile\"><div class=\"tile-value\">" + value + "</div><div class=\"tile-label\">" + label + "</div></td>";
    }

    private String barSection(String title, List<CourseStatsResponse> top, java.util.function.ToLongFunction<CourseStatsResponse> valueOf, long maxValue) {
        if (top.isEmpty()) {
            return "<h2 class=\"section-title\">" + title + "</h2><p class=\"muted-note\">No data yet.</p>";
        }

        StringBuilder rows = new StringBuilder();
        for (CourseStatsResponse course : top) {
            long value = valueOf.applyAsLong(course);
            int barPercent = (int) Math.round((value * 100.0) / maxValue);
            rows.append("<div class=\"bar-row\">")
                    .append("<div class=\"bar-label\">").append(escape(course.title())).append("</div>")
                    .append("<div class=\"bar-track\"><div class=\"bar-fill\" style=\"width:").append(barPercent).append("%;\"></div></div>")
                    .append("<div class=\"bar-value\">").append(value).append("</div>")
                    .append("</div>");
        }

        return "<h2 class=\"section-title\">" + title + "</h2>" + rows;
    }

    private String topRatedCourses(List<CourseStatsResponse> topRated) {
        if (topRated.isEmpty()) {
            return "<h2 class=\"section-title\">Most loved courses</h2>"
                    + "<p class=\"muted-note\">No course has enough ratings yet to be ranked.</p>";
        }

        StringBuilder rows = new StringBuilder();
        int rank = 1;
        for (CourseStatsResponse course : topRated) {
            rows.append("<div class=\"loved-row\">")
                    .append("<div class=\"loved-rank\">#").append(rank++).append("</div>")
                    .append("<div class=\"loved-title\">").append(escape(course.title())).append("</div>")
                    .append("<div class=\"loved-rating\">").append(formatRating(course.avgRating())).append("/5 (").append(course.ratingCount()).append(" ratings)</div>")
                    .append("</div>");
        }

        return "<h2 class=\"section-title\">Most loved courses</h2>" + rows;
    }

    private String allCoursesTable(List<CourseStatsResponse> courseStats) {
        StringBuilder rows = new StringBuilder();
        for (CourseStatsResponse course : courseStats) {
            rows.append("<tr>")
                    .append("<td>").append(escape(course.title())).append("</td>")
                    .append("<td>").append(escape(course.instructorName())).append("</td>")
                    .append("<td class=\"num\">").append(course.memberCount()).append("</td>")
                    .append("<td class=\"num\">").append(course.postCount()).append("</td>")
                    .append("<td class=\"num\">").append(course.ratingCount() == 0 ? "—" : formatRating(course.avgRating()) + "/5").append("</td>")
                    .append("</tr>");
        }

        return "<h2 class=\"section-title\">All courses</h2>"
                + "<table class=\"data-table\" width=\"100%\">"
                + "<thead><tr><th>Course</th><th>Instructor</th><th class=\"num\">Members</th><th class=\"num\">Posts</th><th class=\"num\">Rating</th></tr></thead>"
                + "<tbody>" + rows + "</tbody>"
                + "</table>";
    }

    private String footer() {
        return "<div class=\"footer\">Unideas — learn new skills, verified with a digital certificate.</div>";
    }

    private String formatRating(double rating) {
        return String.format(Locale.US, "%.1f", rating);
    }

    private String escape(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private String encodeLogo() {
        try {
            byte[] bytes = LOGO_RESOURCE.getContentAsByteArray();
            return Base64.getEncoder().encodeToString(bytes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String css() {
        return "@page { size: A4; margin: 28px 36px; }"
                + "body { font-family: 'Helvetica', 'Arial', sans-serif; color: " + TEXT + "; margin: 0; }"
                + ".header { border-bottom: 3px solid " + ACCENT + "; padding-bottom: 14px; margin-bottom: 20px; }"
                + ".header-logo { width: 54px; }"
                + ".header-logo img { border-radius: 50%; }"
                + ".header-title { font-size: 20px; font-weight: bold; color: " + HEADER_BG + "; }"
                + ".header-subtitle { font-size: 12px; color: " + MUTED + "; margin-top: 2px; }"
                + ".header-date { text-align: right; font-size: 11px; color: " + MUTED + "; vertical-align: bottom; }"
                + ".content { }"
                + ".tiles { margin-bottom: 22px; }"
                + ".tile { background-color: " + SURFACE + "; border: 1px solid " + BORDER + "; border-radius: 8px; padding: 12px 10px; text-align: center; }"
                + ".tile-value { font-size: 20px; font-weight: bold; color: " + HEADER_BG + "; }"
                + ".tile-label { font-size: 10px; color: " + MUTED + "; margin-top: 4px; text-transform: uppercase; letter-spacing: 0.4px; }"
                + ".section-title { font-size: 14px; color: " + HEADER_BG + "; border-bottom: 1px solid " + BORDER + "; padding-bottom: 6px; margin: 22px 0 12px; }"
                + ".bar-row { display: block; margin-bottom: 8px; }"
                + ".bar-label { font-size: 11px; color: " + TEXT + "; margin-bottom: 3px; }"
                + ".bar-track { background-color: " + SURFACE + "; border-radius: 4px; height: 10px; width: 100%; }"
                + ".bar-fill { background-color: " + ACCENT + "; border-radius: 4px; height: 10px; }"
                + ".bar-value { font-size: 10px; color: " + MUTED + "; text-align: right; margin-top: 2px; }"
                + ".loved-row { display: block; padding: 8px 0; border-bottom: 1px solid " + BORDER + "; font-size: 12px; }"
                + ".loved-rank { display: inline-block; width: 30px; color: " + ACCENT + "; font-weight: bold; }"
                + ".loved-title { display: inline-block; width: 380px; }"
                + ".loved-rating { display: inline-block; color: " + MUTED + "; }"
                + ".data-table { border-collapse: collapse; font-size: 11px; }"
                + ".data-table th { text-align: left; background-color: " + HEADER_BG + "; color: #f4f1ec; padding: 6px 8px; }"
                + ".data-table td { padding: 6px 8px; border-bottom: 1px solid " + BORDER + "; }"
                + ".data-table .num { text-align: right; }"
                + ".muted-note { font-size: 11px; color: " + MUTED + "; }"
                + ".footer { margin-top: 30px; padding-top: 10px; border-top: 1px solid " + BORDER + "; font-size: 10px; color: " + MUTED + "; }";
    }
}
