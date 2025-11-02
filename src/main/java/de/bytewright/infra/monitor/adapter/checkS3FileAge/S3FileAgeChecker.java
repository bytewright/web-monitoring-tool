package de.bytewright.infra.monitor.adapter.checkS3FileAge;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.S3Object;
import de.bytewright.infra.monitor.domain.service.ServiceCheck;

@Slf4j
@Service
public class S3FileAgeChecker implements ServiceCheck<S3FileAgeConfig> {

  @Override
  public String getCheckType() {
    return "S3_FILE_AGE";
  }

  @Override
  public Class<S3FileAgeConfig> getConfigClass() {
    return S3FileAgeConfig.class;
  }

  @Override
  public CheckResultData executeCheck(S3FileAgeConfig config) {
    try (S3Client s3Client = buildS3Client(config)) {
      // Build S3 client

      // List objects in the specified directory/prefix
      ListObjectsV2Request.Builder requestBuilder =
          ListObjectsV2Request.builder()
              .bucket(config.bucketName())
              .prefix(config.prefix() != null ? config.prefix() : "");

      // Add max keys limit if specified
      if (config.maxKeys() != null && config.maxKeys() > 0) {
        requestBuilder.maxKeys(config.maxKeys());
      }

      ListObjectsV2Response response = s3Client.listObjectsV2(requestBuilder.build());

      List<S3Object> objects = response.contents();

      if (objects == null || objects.isEmpty()) {
        return CheckResultData.builder()
            .success(false)
            .errorMessage(
                "No files found in bucket '%s' with prefix '%s'"
                    .formatted(config.bucketName(), config.prefix()))
            .information("Files found: 0")
            .build();
      }

      // Find the most recent file
      S3Object latestFile =
          objects.stream()
              .filter(obj -> obj.lastModified() != null)
              .max(Comparator.comparing(S3Object::lastModified))
              .orElse(null);

      if (latestFile == null) {
        return CheckResultData.builder()
            .success(false)
            .errorMessage("No files with valid timestamps found")
            .information("Files found: %d".formatted(objects.size()))
            .build();
      }

      // Calculate file age
      Instant lastModified = latestFile.lastModified();
      Instant now = Instant.now();
      Duration age = Duration.between(lastModified, now);
      long ageInHours = age.toHours();
      long ageInMinutes = age.toMinutes();

      // Check against max age
      int maxAgeHours = config.maxAgeHours();
      boolean success = ageInHours <= maxAgeHours;

      // Build information string
      String ageDisplay =
          ageInHours > 0
              ? "%d hours %d minutes".formatted(ageInHours, ageInMinutes % 60)
              : "%d minutes".formatted(ageInMinutes);

      String information =
          "Latest file: %s | Age: %s | Size: %d bytes | Files checked: %d"
              .formatted(latestFile.key(), ageDisplay, latestFile.size(), objects.size());

      // Build error message if check failed
      String errorMessage = null;
      if (!success) {
        errorMessage =
            "File too old: %s (max allowed: %d hours, actual: %d hours)"
                .formatted(latestFile.key(), maxAgeHours, ageInHours);
      }

      return CheckResultData.builder()
          .success(success)
          .information(information)
          .errorMessage(errorMessage)
          .build();

    } catch (software.amazon.awssdk.services.s3.model.NoSuchBucketException e) {
      return CheckResultData.builder()
          .success(false)
          .errorMessage("Bucket not found: " + config.bucketName())
          .build();

    } catch (software.amazon.awssdk.services.s3.model.S3Exception e) {
      return CheckResultData.builder()
          .success(false)
          .errorMessage(
              "S3 error: %s (Status: %d)"
                  .formatted(e.awsErrorDetails().errorMessage(), e.statusCode()))
          .build();

    } catch (Exception e) {
      log.error("S3 file age check failed", e);
      return CheckResultData.builder()
          .success(false)
          .errorMessage("Check failed: " + e.getMessage())
          .build();
    }
  }

  protected S3Client buildS3Client(S3FileAgeConfig config) {
    AwsCredentialsProvider credentialsProvider;

    // Use provided credentials or default credential chain
    if (config.accessKeyId() != null && config.secretAccessKey() != null) {
      credentialsProvider =
          StaticCredentialsProvider.create(
              AwsBasicCredentials.create(config.accessKeyId(), config.secretAccessKey()));
    } else {
      // Use default AWS credential provider chain (environment vars, instance profile, etc.)
      credentialsProvider = DefaultCredentialsProvider.builder().build();
    }

    // Determine region
    Region region = config.region() != null ? Region.of(config.region()) : Region.US_EAST_1;

    // Build S3 client
    var builder = S3Client.builder().region(region).credentialsProvider(credentialsProvider);

    // Add custom endpoint if specified (for MinIO, LocalStack, etc.)
    if (config.endpoint() != null && !config.endpoint().isEmpty()) {
      builder.endpointOverride(java.net.URI.create(config.endpoint()));
    }

    return builder.build();
  }
}
