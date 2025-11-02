package de.bytewright.infra.monitor.adapter.checkS3FileAge;

import lombok.Builder;

@Builder
public record S3FileAgeConfig(
    String bucketName,
    String prefix,
    Integer maxKeys,
    int maxAgeHours,
    String accessKeyId,
    String secretAccessKey,
    String region,
    String endpoint) {}
