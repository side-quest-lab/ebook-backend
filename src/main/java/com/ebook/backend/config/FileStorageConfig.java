package com.ebook.backend.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "storage.s3")
public class FileStorageConfig {

    private String bucket;
    private String region;
    private String accessKey;
    private String secretKey;
    private String endpoint;
    private int presignedUrlExpirationMinutes = 60;
}
