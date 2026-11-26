package com.ThanhT.Final_project.mail;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

// HTML chung cho moi email gui di (xac thuc tai khoan, cheer...) - mot noi duy nhat giu logo +
// bo cuc, de them loai email moi khong phai copy lai HTML tu dau. Khong tach interface rieng vi
// day la helper ha tang (giong JwtService/CurrentUserProvider), khong phai nghiep vu can mock rieng.
@Component
public class EmailTemplateBuilder {

    private static final String LOGO_CID = "unideas-logo";
    private static final Resource LOGO_RESOURCE = new ClassPathResource("email/unideas-logo.png");

    private static final String ACCENT = "#e0984a";
    private static final String HEADER_BG = "#181511";
    private static final String TEXT = "#2b2621";
    private static final String MUTED = "#7a7268";
    private static final String BORDER = "#ece6dc";

    /**
     * Sends a branded HTML email with the Unideas logo, a heading, a body (HTML allowed,
     * e.g. &lt;p&gt; paragraphs), and an optional call-to-action button.
     */
    // Nem lai MessagingException (checked) duoi dang MailException (unchecked, da la kieu
    // JavaMailSender.send that nem) de noi goi khong can khai bao throws rieng cho builder nay -
    // van catch (Exception e) nhu cu de khong lam dung vong gui cho nguoi nhan con lai.
    public void send(JavaMailSender mailSender, String from, String to, String subject,
                      String heading, String bodyHtml, String ctaLabel, String ctaUrl) {
        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
            helper.setFrom(from);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(buildHtml(heading, bodyHtml, ctaLabel, ctaUrl), true);
            helper.addInline(LOGO_CID, LOGO_RESOURCE);
            mailSender.send(mimeMessage);
        } catch (MessagingException e) {
            throw new MailPreparationException(e);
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
                + "<img src=\"cid:" + LOGO_CID + "\" width=\"44\" height=\"44\" alt=\"Unideas\" style=\"display:block;border-radius:50%;\">"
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
