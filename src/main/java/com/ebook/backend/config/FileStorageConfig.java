package com.ebook.backend.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "storage.s3")
public class FileStorageConfig {

    private String bucket = "ebook-media";
    private String region = "us-east-1";
    private String accessKey;
    private String secretKey;
    private String endpoint;
    private int presignedUrlExpirationMinutes = 60;
}
