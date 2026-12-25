package com.ThanhT.Final_project.mail;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.util.Base64;
import java.util.List;
import java.util.Map;

// Shared HTML for every outgoing email (account verification, cheers...) - a single place holding
// the logo + layout, so adding a new email type doesn't require copying the HTML from scratch. Not
// split into a separate interface because this is infrastructure helper code (like
// JwtService/CurrentUserProvider), not business logic that needs its own mock.
//
// Sent via the Resend HTTP API (port 443) instead of SMTP (the old JavaMailSender) - Render's free
// tier blocks all outbound traffic on the SMTP port (confirmed: both port 587 and 465 time out the
// same way), and this can't be fixed with config. Outbound HTTPS isn't blocked (the Stripe API also
// calls out over 443 normally).
@Component
public class EmailTemplateBuilder {

    private static final String RESEND_ENDPOINT = "https://api.resend.com/emails";
    private static final String LOGO_CONTENT_ID = "unideas-logo";

    private static final String ACCENT = "#e0984a";
    private static final String HEADER_BG = "#181511";
    private static final String TEXT = "#2b2621";
    private static final String MUTED = "#7a7268";
    private static final String BORDER = "#ece6dc";

    @Value("${app.resend.api-key}")
    private String resendApiKey;

    private final RestClient restClient = RestClient.create();
    private String logoBase64;

    // Read + encode the logo once at startup (static image, never changes) - don't re-encode to
    // base64 on every email send.
    @PostConstruct
    void loadLogo() throws IOException {
        byte[] bytes = new ClassPathResource("email/unideas-logo.png").getContentAsByteArray();
        logoBase64 = Base64.getEncoder().encodeToString(bytes);
    }

    /**
     * Sends a branded HTML email with the Unideas logo, a heading, a body (HTML allowed,
     * e.g. &lt;p&gt; paragraphs), and an optional call-to-action button.
     */
    public void send(String from, String to, String subject,
                      String heading, String bodyHtml, String ctaLabel, String ctaUrl) {
        Map<String, Object> attachment = Map.of(
                "content", logoBase64,
                "filename", "logo.png",
                "content_id", LOGO_CONTENT_ID
        );
        Map<String, Object> requestBody = Map.of(
                "from", from,
                "to", to,
                "subject", subject,
                "html", buildHtml(heading, bodyHtml, ctaLabel, ctaUrl),
                "attachments", List.of(attachment)
        );
        try {
            restClient.post()
                    .uri(RESEND_ENDPOINT)
                    .header("Authorization", "Bearer " + resendApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            // Rethrown as a RuntimeException so callers (AuthenticationServiceImpl/CheerEmailListener/
            // UrgencyServiceImpl) can still catch (Exception e) as before, without breaking the
            // registration/cheer/SLA flow.
            throw new IllegalStateException("Failed to send email via Resend: " + e.getMessage(), e);
        }
    }

    private String buildHtml(String heading, String bodyHtml, String ctaLabel, String ctaUrl) {
        String cta = (ctaLabel == null || ctaUrl == null) ? "" : (
                "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" style=\"margin:28px 0;\"><tr><td "
                        + "style=\"background-color:" + ACCENT + ";border-radius:8px;\">"
                        + "<a href=\"" + ctaUrl + "\" target=\"_blank\" "
                        + "style=\"display:inline-block;padding:14px 32px;font:600 15px/1 -apple-system,Segoe UI,Arial,sans-serif;"
                        + "color:#1a1510;text-decoration:none;border-radius:8px;\">" + ctaLabel + "</a>"
                        + "</td></tr></table>"
                        + "<p style=\"margin:0 0 24px;font:13px/1.6 -apple-system,Segoe UI,Arial,sans-serif;color:" + MUTED + ";\">"
                        + "If the button doesn't work, copy and paste this link into your browser:<br>"
                        + "<a href=\"" + ctaUrl + "\" style=\"color:" + ACCENT + ";word-break:break-all;\">" + ctaUrl + "</a></p>"
        );

        return "<!doctype html><html><body style=\"margin:0;padding:0;background-color:#f4f1ec;\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"background-color:#f4f1ec;padding:32px 16px;\">"
                + "<tr><td align=\"center\">"
                + "<table role=\"presentation\" width=\"600\" cellpadding=\"0\" cellspacing=\"0\" "
                + "style=\"max-width:600px;width:100%;background-color:#ffffff;border-radius:12px;overflow:hidden;"
                + "font-family:-apple-system,Segoe UI,Arial,sans-serif;\">"
                + "<tr><td align=\"center\" style=\"background-color:" + HEADER_BG + ";padding:28px 24px;\">"
                + "<img src=\"cid:" + LOGO_CONTENT_ID + "\" width=\"44\" height=\"44\" alt=\"Unideas\" style=\"display:block;border-radius:50%;\">"
                + "<div style=\"margin-top:10px;font:700 18px/1 -apple-system,Segoe UI,Arial,sans-serif;color:#f4f1ec;letter-spacing:0.3px;\">Unideas</div>"
                + "</td></tr>"
                + "<tr><td style=\"padding:36px 40px 40px;\">"
                + "<h1 style=\"margin:0 0 16px;font:700 22px/1.3 -apple-system,Segoe UI,Arial,sans-serif;color:" + TEXT + ";\">" + heading + "</h1>"
                + "<div style=\"font:15px/1.65 -apple-system,Segoe UI,Arial,sans-serif;color:" + TEXT + ";\">" + bodyHtml + "</div>"
                + cta
                + "<hr style=\"border:none;border-top:1px solid " + BORDER + ";margin:8px 0 20px;\">"
                + "<p style=\"margin:0;font:12px/1.6 -apple-system,Segoe UI,Arial,sans-serif;color:" + MUTED + ";\">"
                + "Unideas &mdash; learn new skills, verified with a digital certificate.<br>"
                + "You're receiving this email because of activity on your Unideas account."
                + "</p>"
                + "</td></tr>"
                + "</table>"
                + "</td></tr>"
                + "</table>"
                + "</body></html>";
    }
}
