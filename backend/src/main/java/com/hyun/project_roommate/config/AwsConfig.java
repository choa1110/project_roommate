package com.hyun.project_roommate.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "app.video.enabled", havingValue = "true")
public class AwsConfig {
    @Value("${cloud.aws.region.static}")
    private String region;

    // SDK default credentials support temporary role credentials and local AWS profiles.
    @Bean
    public S3Client s3Client() {
        return S3Client.builder().region(Region.of(region))
                .overrideConfiguration(c -> c.apiCallTimeout(java.time.Duration.ofSeconds(6))).build();
    }

    @Bean
    public S3Presigner s3Presigner() {
        return S3Presigner.builder().region(Region.of(region)).build();
    }
}
