package com.project.agriculturalblogapplication;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

// Guides migrations run after the legacy schema has been initialized.
@SpringBootApplication(exclude = FlywayAutoConfiguration.class)
@EnableJpaAuditing
public class AgriculturalBlogApplication {

	public static void main(String[] args) {
		SpringApplication.run(AgriculturalBlogApplication.class, args);
	}
}
