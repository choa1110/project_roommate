package com.hyun.project_roommate;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@EnableJpaAuditing
@SpringBootApplication
public class ProjectRoommateApplication {

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(ProjectRoommateApplication.class);
        if (System.getenv("NEON_DATABASE_URL") != null) {
            NeonStaging.configure(app, System.getenv("NEON_DATABASE_URL"));
        }
        app.run(args);
    }

}
