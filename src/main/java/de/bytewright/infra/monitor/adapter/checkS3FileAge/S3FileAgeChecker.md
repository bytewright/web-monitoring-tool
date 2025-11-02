# S3 File Age Checker

## Overview

The S3 File Age Checker monitors AWS S3 buckets (or S3-compatible storage like MinIO) to ensure files are being
created/updated within expected timeframes. This is useful for:

- **Backup verification**: Ensure backups are running on schedule
- **ETL pipeline monitoring**: Verify data processing jobs are completing
- **Log aggregation**: Confirm logs are being uploaded regularly
- **Data sync validation**: Monitor file synchronization processes

## Features

✅ **Flexible Authentication**

- AWS default credential chain (IAM roles, environment variables)
- Explicit access key/secret key
- Support for S3-compatible storage (MinIO, LocalStack, etc.)

✅ **Smart File Discovery**

- Checks specific directory prefixes
- Finds the most recently modified file
- Configurable file scan limits

✅ **Detailed Reporting**

- File age in hours and minutes
- File size and name
- Total files checked
- Clear success/failure messages

✅ **Error Handling**

- Bucket not found detection
- AWS permission errors
- Network timeout handling
- Empty directory detection

## Configuration

### Required Fields

| Field         | Type    | Description                       |
|---------------|---------|-----------------------------------|
| `bucketName`  | String  | S3 bucket name                    |
| `maxAgeHours` | Integer | Maximum allowed file age in hours |

### Optional Fields

| Field             | Type    | Default     | Description                                 |
|-------------------|---------|-------------|---------------------------------------------|
| `prefix`          | String  | `""`        | Directory prefix/path to check              |
| `region`          | String  | `us-east-1` | AWS region                                  |
| `accessKeyId`     | String  | `null`      | AWS access key (uses default chain if null) |
| `secretAccessKey` | String  | `null`      | AWS secret key (uses default chain if null) |
| `endpoint`        | String  | `null`      | Custom S3 endpoint (for MinIO, etc.)        |
| `maxKeys`         | Integer | `1000`      | Maximum files to scan                       |

## Usage Examples

### 1. Basic Check (Default Credentials)

```yaml
- name: "Daily Backup Check"
  type: S3_FILE_AGE
  schedule: "0 0 8 * * *"  # Daily at 8am
  timeout: 10000
  retries: 2
  config:
    bucketName: "my-backups"
    prefix: "database/"
    maxAgeHours: 24
    region: "us-east-1"
```

### 2. With Explicit Credentials

```yaml
- name: "ETL Output Monitor"
  type: S3_FILE_AGE
  schedule: "0 */6 * * * *"  # Every 6 hours
  timeout: 15000
  retries: 3
  config:
    bucketName: "etl-bucket"
    prefix: "processed/"
    maxAgeHours: 12
    region: "eu-central-1"
    accessKeyId: "${AWS_ACCESS_KEY_ID}"
    secretAccessKey: "${AWS_SECRET_ACCESS_KEY}"
```

### 3. MinIO or S3-Compatible Storage

```yaml
- name: "MinIO Backup Check"
  type: S3_FILE_AGE
  schedule: "0 0 */12 * * *"  # Every 12 hours
  timeout: 10000
  retries: 2
  config:
    bucketName: "backups"
    prefix: "daily/"
    maxAgeHours: 24
    region: "us-east-1"
    endpoint: "https://minio.example.com:9000"
    accessKeyId: "minioadmin"
    secretAccessKey: "minioadmin"
```

### 4. High-Frequency Monitoring

```yaml
- name: "Real-time Logs Check"
  type: S3_FILE_AGE
  schedule: "0 */15 * * * *"  # Every 15 minutes
  timeout: 8000
  retries: 2
  config:
    bucketName: "app-logs"
    prefix: "production/current/"
    maxAgeHours: 1
    region: "us-west-2"
    maxKeys: 50
```

## Check Results

### Success Response

```json
{
  "success": true,
  "information": "Latest file: backups/database/backup-2025-10-11.sql.gz | Age: 2 hours 15 minutes | Size: 1048576 bytes | Files checked: 23",
  "errorMessage": null
}
```

### Failure Response (File Too Old)

```json
{
  "success": false,
  "information": "Latest file: backups/old-backup.sql.gz | Age: 36 hours 45 minutes | Size: 2097152 bytes | Files checked: 15",
  "errorMessage": "File too old: backups/old-backup.sql.gz (max allowed: 24 hours, actual: 36 hours)"
}
```

### Failure Response (No Files)

```json
{
  "success": false,
  "information": "Files found: 0",
  "errorMessage": "No files found in bucket 'my-bucket' with prefix 'backups/'"
}
```

## AWS Permissions Required

The AWS credentials used must have the following IAM permissions:

```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Action": [
        "s3:ListBucket",
        "s3:GetObject"
      ],
      "Resource": [
        "arn:aws:s3:::your-bucket-name",
        "arn:aws:s3:::your-bucket-name/*"
      ]
    }
  ]
}
```

## Dependencies

Add to your `pom.xml`:

```xml

<dependency>
    <groupId>software.amazon.awssdk</groupId>
    <artifactId>s3</artifactId>
    <version>2.20.0</version>
</dependency>
```

Or for Gradle:

```gradle
implementation 'software.amazon.awssdk:s3:2.20.0'
```

## Best Practices

1. **Use IAM Roles**: Prefer IAM instance roles over hardcoded credentials
2. **Set Appropriate Timeouts**: S3 operations can be slow; set reasonable timeouts
3. **Limit File Scans**: Use `maxKeys` to avoid scanning thousands of files
4. **Use Specific Prefixes**: Narrow down the search path for better performance
5. **Monitor Certificate Expiry**: Set alerts for files approaching max age
6. **Test Credentials**: Verify permissions before deploying

## Troubleshooting

### "Bucket not found" Error

- Verify bucket name is correct
- Check region matches bucket location
- Ensure credentials have access to the bucket

### "No files found" Error

- Check if prefix path is correct (don't use leading slash)
- Verify files exist in the specified location
- Ensure bucket isn't empty

### Timeout Errors

- Increase timeout value in monitor configuration
- Check network connectivity to AWS
- Reduce `maxKeys` value

### Permission Errors

- Verify IAM permissions include `s3:ListBucket`
- Check bucket policy doesn't block access
- Ensure credentials are valid and not expired