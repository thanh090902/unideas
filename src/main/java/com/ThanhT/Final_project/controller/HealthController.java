package com.ThanhT.Final_project.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// Health-check endpoint for free-tier platforms (Render...) - the service is considered "down"
// and gets restarted if this endpoint doesn't return 200. Not using the project's standard
// ApiResponse<T> here because this isn't a business API, just an infrastructure health check
// that doesn't require login.
@RestController
public class HealthController {

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
