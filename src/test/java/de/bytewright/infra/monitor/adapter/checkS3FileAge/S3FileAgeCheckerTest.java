package de.bytewright.infra.monitor.adapter.checkS3FileAge;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.awscore.exception.AwsErrorDetails;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.S3Object;

import java.time.Instant;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class S3FileAgeCheckerTest {

  @Mock private S3Client s3Client;

  private S3FileAgeChecker checker;

  private S3FileAgeConfig config;

  @BeforeEach
  void setUp() {
    checker =
        new S3FileAgeChecker() {
          @Override
          protected S3Client buildS3Client(S3FileAgeConfig config) {
            return s3Client;
          }
        };
    config =
        S3FileAgeConfig.builder()
            .bucketName("test-bucket")
            .prefix("test/")
            .maxAgeHours(24)
            .region("us-east-1")
            .build();
  }

  @Test
  void testSuccessfulCheckRecentFile() {
    // Arrange
    Instant recentTime = Instant.now().minusSeconds(3600); // 1 hour ago
    S3Object recentFile =
        S3Object.builder().key("test/recent.txt").lastModified(recentTime).size(1000L).build();
    ListObjectsV2Response response =
        ListObjectsV2Response.builder().contents(List.of(recentFile)).build();
    when(s3Client.listObjectsV2(any(ListObjectsV2Request.class))).thenReturn(response);

    // Act
    var result = checker.executeCheck(config);

    // Assert
    assertThat(result.success()).isTrue();
    assertThat(result.errorMessage()).isNull();
    assertThat(result.information()).contains("recent.txt");
    assertThat(result.information()).contains("1 hour");
    assertThat(result.information()).contains("1000 bytes");
    assertThat(result.information()).contains("Files checked: 1");
  }

  @Test
  void testFileTooOld() {
    // Arrange
    Instant oldTime = Instant.now().minusSeconds(36 * 3600); // 36 hours ago
    S3Object oldFile =
        S3Object.builder().key("test/old.txt").lastModified(oldTime).size(2000L).build();
    ListObjectsV2Response response =
        ListObjectsV2Response.builder().contents(List.of(oldFile)).build();
    when(s3Client.listObjectsV2(any(ListObjectsV2Request.class))).thenReturn(response);

    // Act
    var result = checker.executeCheck(config);

    // Assert
    assertThat(result.success()).isFalse();
    assertThat(result.errorMessage()).contains("File too old");
    assertThat(result.errorMessage()).contains("36 hours");
    assertThat(result.information()).contains("old.txt");
    assertThat(result.information()).contains("36 hours");
    assertThat(result.information()).contains("2000 bytes");
    assertThat(result.information()).contains("Files checked: 1");
  }

  @Test
  void testNoFilesFound() {
    // Arrange
    ListObjectsV2Response response =
        ListObjectsV2Response.builder().contents(Collections.emptyList()).build();
    when(s3Client.listObjectsV2(any(ListObjectsV2Request.class))).thenReturn(response);

    // Act
    var result = checker.executeCheck(config);

    // Assert
    assertThat(result.success()).isFalse();
    assertThat(result.errorMessage())
        .isEqualTo("No files found in bucket 'test-bucket' with prefix 'test/'");
    assertThat(result.information()).isEqualTo("Files found: 0");
  }

  @Test
  void testNoValidTimestamps() {
    // Arrange
    S3Object fileWithoutTimestamp =
        S3Object.builder().key("test/no-timestamp.txt").size(1000L).build();
    ListObjectsV2Response response =
        ListObjectsV2Response.builder().contents(List.of(fileWithoutTimestamp)).build();
    when(s3Client.listObjectsV2(any(ListObjectsV2Request.class))).thenReturn(response);

    // Act
    var result = checker.executeCheck(config);

    // Assert
    assertThat(result.success()).isFalse();
    assertThat(result.errorMessage()).isEqualTo("No files with valid timestamps found");
    assertThat(result.information()).isEqualTo("Files found: 1");
  }

  @Test
  void testBucketNotFound() {
    // Arrange
    when(s3Client.listObjectsV2(any(ListObjectsV2Request.class)))
        .thenThrow(NoSuchBucketException.builder().message("Bucket not found").build());

    // Act
    var result = checker.executeCheck(config);

    // Assert
    assertThat(result.success()).isFalse();
    assertThat(result.errorMessage()).isEqualTo("Bucket not found: test-bucket");
  }

  @Test
  void testS3Error() {
    // Arrange

    when(s3Client.listObjectsV2(any(ListObjectsV2Request.class)))
        .thenThrow(
            S3Exception.builder()
                .statusCode(403)
                .awsErrorDetails(AwsErrorDetails.builder().errorMessage("Access Denied").build())
                .build());

    // Act
    var result = checker.executeCheck(config);

    // Assert
    assertThat(result.success()).isFalse();
    assertThat(result.errorMessage()).contains("Access Denied");
    assertThat(result.errorMessage()).contains("Status: 403");
  }

  @Test
  void testGenericException() {
    // Arrange
    when(s3Client.listObjectsV2(any(ListObjectsV2Request.class)))
        .thenThrow(new RuntimeException("Unexpected error"));

    // Act
    var result = checker.executeCheck(config);

    // Assert
    assertThat(result.success()).isFalse();
    assertThat(result.errorMessage()).isEqualTo("Check failed: Unexpected error");
  }
}
