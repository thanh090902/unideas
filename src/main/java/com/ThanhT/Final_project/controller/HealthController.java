package com.ThanhT.Final_project.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// Endpoint kiem tra tinh trang tren cac nen tang free-tier (Render...) - service bi coi la "down"
// va bi khoi dong lai neu endpoint nay khong tra 200. Khong dung ApiResponse<T> chuan cua du an vi
// day khong phai API nghiep vu, chi la health check ha tang, khong can dang nhap.
@RestController
public class HealthController {

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
