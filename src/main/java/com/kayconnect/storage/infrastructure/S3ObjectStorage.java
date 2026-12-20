package com.kayconnect.storage.infrastructure;

import com.kayconnect.storage.ObjectStorage;
import com.kayconnect.storage.config.StorageProperties;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * Adaptateur S3 (AWS SDK v2), compatible MinIO.
 */
@Component
public class S3ObjectStorage implements ObjectStorage {

    private static final Logger log = LoggerFactory.getLogger(S3ObjectStorage.class);

    private final S3Client s3Client;
    private final S3Presigner presigner;
    private final StorageProperties properties;

    S3ObjectStorage(S3Client s3Client, S3Presigner presigner, StorageProperties properties) {
        this.s3Client = s3Client;
        this.presigner = presigner;
        this.properties = properties;
    }

    /** En développement et en test, crée le bucket s'il n'existe pas ; jamais en production. */
    @PostConstruct
    void ensureBucket() {
        if (!properties.createBucketIfMissing()) {
            return;
        }
        try {
            s3Client.headBucket(request -> request.bucket(properties.bucket()));
        } catch (NoSuchBucketException ex) {
            log.info("Creating storage bucket {}", properties.bucket());
            s3Client.createBucket(request -> request.bucket(properties.bucket()));
        }
    }

    @Override
    public void put(String key, byte[] content, String contentType, String contentDisposition) {
        PutObjectRequest.Builder request = PutObjectRequest.builder()
                .bucket(properties.bucket())
                .key(key)
                .contentType(contentType)
                .contentLength((long) content.length);
        if (contentDisposition != null) {
            request.contentDisposition(contentDisposition);
        }
        s3Client.putObject(request.build(), RequestBody.fromBytes(content));
    }

    @Override
    public void delete(String key) {
        s3Client.deleteObject(request -> request.bucket(properties.bucket()).key(key));
    }

    @Override
    public byte[] get(String key) {
        return s3Client.getObjectAsBytes(request -> request.bucket(properties.bucket()).key(key)).asByteArray();
    }

    @Override
    public String presignedGetUrl(String key) {
        return presigner.presignGetObject(request -> request
                        .signatureDuration(properties.presignedUrlTtl())
                        .getObjectRequest(get -> get.bucket(properties.bucket()).key(key)))
                .url()
                .toString();
    }
}
