package com.ThanhT.Final_project;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.scheduling.annotation.EnableScheduling;

// UserDetailsServiceAutoConfiguration bi loai vi app dung JWT stateless (JwtAuthFilter tu dung
// SecurityContextHolder) - khong can InMemoryUserDetailsManager mac dinh cua Spring Boot.
// EnableScheduling: can cho ExamServiceImpl.autoSubmitExpiredAttempts() tu nop bai khi het gio.
@EnableScheduling
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class FinalProjectApplication {

	public static void main(String[] args) {
		SpringApplication.run(FinalProjectApplication.class, args);
	}

}
