package com.ThanhT.Final_project.service.implementation;

import com.ThanhT.Final_project.service.interfaces.AiModerationService;
import lombok.AccessLevel;
import lombok.extern.slf4j.Slf4j;
import lombok.experimental.FieldDefaults;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Slf4j
@Service
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AiModerationServiceImpl implements AiModerationService {

    record TextPayload(String content) {}

    record ModerateApiResponse(String status, double score) {}

    // The AI service is Python/Pydantic - the JSON it returns uses snake_case field names ("is_urgent"),
    // which differs from the Java-side camelCase convention, so it must be mapped explicitly rather than
    // letting Jackson guess.
    record UrgencyApiResponse(@com.fasterxml.jackson.annotation.JsonProperty("is_urgent") boolean isUrgent, String reason, double confidence) {}

    RestClient restClient;

    public AiModerationServiceImpl(
            @Value("${app.ai-service.base-url}") String baseUrl,
            @Value("${app.ai-service.timeout-seconds}") int timeoutSeconds
    ) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(timeoutSeconds));
        requestFactory.setReadTimeout(Duration.ofSeconds(timeoutSeconds));

        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    // ================= MODERATE =================
    @Override
    public ModerationResult moderate(String content) {
        try {
            ModerateApiResponse response = restClient.post()
                    .uri("/api/v1/moderate")
                    .body(new TextPayload(content))
                    .retrieve()
                    .body(ModerateApiResponse.class);

            boolean approved = response == null || !"rejected".equals(response.status());
            return new ModerationResult(approved);
        } catch (Exception e) {
            log.error("AI moderate call failed, failing open to approved: {}", e.getMessage());
            return new ModerationResult(true);
        }
    }

    // ================= DETECT URGENCY =================
    @Override
    public UrgencyResult detectUrgency(String content) {
        try {
            UrgencyApiResponse response = restClient.post()
                    .uri("/api/v1/detect-urgency")
                    .body(new TextPayload(content))
                    .retrieve()
                    .body(UrgencyApiResponse.class);

            if (response == null) return new UrgencyResult(false, "");
            return new UrgencyResult(response.isUrgent(), response.reason());
        } catch (Exception e) {
            log.error("AI detect-urgency call failed, failing open to not-urgent: {}", e.getMessage());
            return new UrgencyResult(false, "");
        }
    }
}
