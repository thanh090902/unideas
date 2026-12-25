package com.ThanhT.Final_project;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.scheduling.annotation.EnableScheduling;

// UserDetailsServiceAutoConfiguration is excluded because the app uses stateless JWT (JwtAuthFilter
// sets SecurityContextHolder itself) - no need for Spring Boot's default InMemoryUserDetailsManager.
// EnableScheduling: needed by ExamServiceImpl.autoSubmitExpiredAttempts() to auto-submit when time runs out.
@EnableScheduling
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class FinalProjectApplication {

	public static void main(String[] args) {
		SpringApplication.run(FinalProjectApplication.class, args);
	}

}
