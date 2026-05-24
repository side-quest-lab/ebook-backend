package com.ebook.backend.storage.service;

import com.ebook.backend.config.FileStorageConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.time.Duration;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileStorageService {

    private final FileStorageConfig config;
    private volatile S3Presigner presigner;
    private volatile S3Client s3Client;

    public Mono<String> generatePresignedGetUrl(String key) {
        return Mono.fromCallable(() -> {
            GetObjectPresignRequest request = GetObjectPresignRequest.builder()
                    .signatureDuration(Duration.ofMinutes(config.getPresignedUrlExpirationMinutes()))
                    .getObjectRequest(builder -> builder
                            .bucket(config.getBucket())
                            .key(key))
                    .build();
            return getPresigner().presignGetObject(request).url().toString();
        }).subscribeOn(Schedulers.boundedElastic());
    }

    public Mono<String> generatePresignedPutUrl(String key, String contentType) {
        return Mono.fromCallable(() -> {
            PutObjectRequest putRequest = PutObjectRequest.builder()
                    .bucket(config.getBucket())
                    .key(key)
                    .contentType(contentType)
                    .build();
            PutObjectPresignRequest request = PutObjectPresignRequest.builder()
                    .signatureDuration(Duration.ofMinutes(config.getPresignedUrlExpirationMinutes()))
                    .putObjectRequest(putRequest)
                    .build();
            return getPresigner().presignPutObject(request).url().toString();
        }).subscribeOn(Schedulers.boundedElastic());
    }

    public Mono<Void> deleteObject(String key) {
        return Mono.fromRunnable(() -> {
            DeleteObjectRequest request = DeleteObjectRequest.builder()
                    .bucket(config.getBucket())
                    .key(key)
                    .build();
            getS3Client().deleteObject(request);
        }).subscribeOn(Schedulers.boundedElastic()).then();
    }

    private S3Presigner getPresigner() {
        if (presigner == null) {
            synchronized (this) {
                if (presigner == null) {
                    var builder = S3Presigner.builder()
                            .region(Region.of(config.getRegion()))
                            .credentialsProvider(StaticCredentialsProvider.create(
                                    AwsBasicCredentials.create(config.getAccessKey(), config.getSecretKey())));
                    if (config.getEndpoint() != null && !config.getEndpoint().isBlank()) {
                        builder.endpointOverride(java.net.URI.create(config.getEndpoint()));
                    }
                    presigner = builder.build();
                }
            }
        }
        return presigner;
    }

    private S3Client getS3Client() {
        if (s3Client == null) {
            synchronized (this) {
                if (s3Client == null) {
                    var builder = S3Client.builder()
                            .region(Region.of(config.getRegion()))
                            .credentialsProvider(StaticCredentialsProvider.create(
                                    AwsBasicCredentials.create(config.getAccessKey(), config.getSecretKey())));
                    if (config.getEndpoint() != null && !config.getEndpoint().isBlank()) {
                        builder.endpointOverride(java.net.URI.create(config.getEndpoint()))
                                .forcePathStyle(true);
                    }
                    s3Client = builder.build();
                }
            }
        }
        return s3Client;
    }
}
