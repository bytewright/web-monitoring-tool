# SSL Certificate Checker

## Overview

The SSL Certificate Checker monitors HTTPS endpoints to ensure SSL/TLS certificates are valid, trusted, and not expiring soon. This is a critical security check to prevent:

- **Certificate expiry**: Avoid site outages due to expired certificates
- **Man-in-the-Middle attacks**: Detect unexpected certificate issuers
- **Hostname mismatches**: Identify certificate configuration errors
- **Untrusted certificates**: Verify certificates from expected providers

## Features

✅ **Comprehensive Certificate Validation**
- Expiry date checking with advance warnings
- Certificate issuer verification (TLD provider validation)
- Hostname and Subject Alternative Name (SAN) validation
- Wildcard certificate support

✅ **Security-Focused**
- Detects certificates from unexpected issuers (MitM protection)
- Validates certificate trust chain
- Configurable expected certificate authorities

✅ **Detailed Reporting**
- Days until expiry
- Certificate issuer information
- Clear validation error messages
- Connection status reporting

✅ **Robust Error Handling**
- SSL handshake failures
- Network timeout handling
- Certificate validation errors
- HTTP status code reporting

## Configuration

### Required Fields

| Field      | Type    | Description                           |
|------------|---------|---------------------------------------|
| `url`      | String  | HTTPS URL to check                    |
| `timeoutMs`| Integer | Connection timeout in milliseconds    |

### Optional Fields

| Field              | Type         | Default | Description                                    |
|--------------------|--------------|---------|------------------------------------------------|
| `alternativeTlds`  | List<String> | `null`  | Expected certificate issuers (for MitM detection) |

## Usage Examples

### 1. Basic Certificate Check

```yaml
- name: "Main Website SSL"
  type: TLD
  schedule: "0 0 2 * * *"  # Daily at 2am
  timeout: 10000
  retries: 2
  config:
    url: "https://example.com"
    timeoutMs: 5000
```

### 2. With Certificate Issuer Validation

```yaml
- name: "Production API SSL"
  type: TLD
  schedule: "0 0 */12 * * *"  # Every 12 hours
  timeout: 10000
  retries: 3
  config:
    url: "https://api.example.com"
    timeoutMs: 8000
    alternativeTlds:
      - "Let's Encrypt"
      - "DigiCert"
      - "Amazon"
```

### 3. Multiple Certificate Authorities

```yaml
- name: "Corporate Portal SSL"
  type: TLD
  schedule: "0 0 8 * * MON"  # Weekly on Monday at 8am
  timeout: 15000
  retries: 2
  config:
    url: "https://portal.company.com"
    timeoutMs: 10000
    alternativeTlds:
      - "GlobalSign"
      - "Entrust"
      - "Sectigo"
```

### 4. High-Security Endpoint

```yaml
- name: "Payment Gateway SSL"
  type: TLD
  schedule: "0 0 */6 * * *"  # Every 6 hours
  timeout: 10000
  retries: 3
  config:
    url: "https://payments.example.com"
    timeoutMs: 5000
    alternativeTlds:
      - "DigiCert"  # Only accept DigiCert certificates
```

### 5. Custom Port

```yaml
- name: "Internal Service SSL"
  type: TLD
  schedule: "0 */30 * * * *"  # Every 30 minutes
  timeout: 8000
  retries: 2
  config:
    url: "https://internal.example.com:8443"
    timeoutMs: 5000
    alternativeTlds:
      - "Internal CA"
```

## Check Results

### Success Response

```json
{
  "success": true,
  "information": "Primary: https://example.com [UP] Cert: VALID (expires in 45 days) Issuer: Let's Encrypt Authority X3",
  "errorMessage": null
}
```

### Warning Response (Expiring Soon)

```json
{
  "success": true,
  "information": "Primary: https://example.com [UP] Cert: VALID (expires in 15 days) Issuer: DigiCert SHA2 Secure Server CA",
  "errorMessage": null
}
```

### Failure Response (Expired Certificate)

```json
{
  "success": false,
  "information": "Primary: https://example.com [UP] Cert: INVALID",
  "errorMessage": "Certificate validation failed: Certificate expired on: Fri Oct 01 12:00:00 UTC 2025"
}
```

### Failure Response (Wrong Issuer - Potential MitM)

```json
{
  "success": false,
  "information": "Primary: https://example.com [UP] Cert: INVALID (expires in 90 days) Issuer: Suspicious CA",
  "errorMessage": "Certificate validation failed: Certificate issuer 'Suspicious CA' does not match expected TLD providers: [Let's Encrypt, DigiCert]"
}
```

### Failure Response (Hostname Mismatch)

```json
{
  "success": false,
  "information": "Primary: https://example.com [UP] Cert: INVALID",
  "errorMessage": "Certificate validation failed: Hostname 'example.com' does not match certificate CN: different-site.com"
}
```

### Failure Response (Connection Failed)

```json
{
  "success": false,
  "information": "Primary: https://example.com [DOWN]",
  "errorMessage": "URL unreachable: TimeoutException: Connection timeout"
}
```

## Certificate Validation Rules

### Expiry Checking
- **Expired**: Certificate is past its expiration date → ❌ FAIL
- **Not yet valid**: Certificate validity hasn't started → ❌ FAIL
- **< 7 days**: Certificate expires in less than 7 days → ❌ FAIL
- **< 30 days**: Certificate expires in less than 30 days → ⚠️ WARNING (still passes)
- **≥ 30 days**: Certificate is healthy → ✅ PASS

### Issuer Validation (TLD Provider Check)
If `alternativeTlds` is configured, the certificate issuer must match one of the expected values:
- **Matches**: Issuer contains an expected string → ✅ PASS
- **No match**: Issuer doesn't match any expected value → ❌ FAIL (potential MitM)

The check is case-insensitive and uses substring matching:
- `"Let's Encrypt"` matches `"CN=Let's Encrypt Authority X3"`
- `"DigiCert"` matches `"CN=DigiCert SHA2 Secure Server CA"`

### Hostname Validation
- Checks certificate Common Name (CN)
- Validates Subject Alternative Names (SAN)
- Supports wildcard certificates (`*.example.com`)

## Common Certificate Issuers

### Free/Automated CAs
- `Let's Encrypt` - Popular free certificate authority
- `ZeroSSL` - Free SSL certificates

### Commercial CAs
- `DigiCert` - Enterprise-grade certificates
- `GlobalSign` - Worldwide CA
- `Sectigo` (formerly Comodo) - Popular commercial CA
- `GoDaddy` - Domain registrar CA
- `Entrust` - Enterprise security

### Cloud Provider CAs
- `Amazon` - AWS Certificate Manager (ACM)
- `Google Trust Services` - Google Cloud
- `Microsoft` - Azure certificates

### Internal/Private CAs
- Custom internal certificate authorities
- Self-signed certificates (for testing only)

## Security Best Practices

1. **Always Use Certificate Issuer Validation**: Configure `alternativeTlds` to detect MitM attacks
2. **Monitor Expiry Warnings**: Act on certificates expiring within 30 days
3. **Use Trusted CAs Only**: Avoid self-signed certificates in production
4. **Automate Certificate Renewal**: Use tools like Certbot for Let's Encrypt
5. **Check Multiple Endpoints**: Monitor all public-facing HTTPS services
6. **Set Reasonable Timeouts**: Balance between reliability and quick failure detection

## Dependencies

The checker uses Spring WebFlux and Reactor Netty. Ensure these dependencies are in your `pom.xml`:

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-webflux</artifactId>
</dependency>
```

Or for Gradle:

```gradle
implementation 'org.springframework.boot:spring-boot-starter-webflux'
```

## Troubleshooting

### "SSL Error" / "SSL/Certificate error"

**Possible Causes:**
- SSL handshake failure
- Untrusted certificate chain
- SSL protocol mismatch
- Cipher suite incompatibility

**Solutions:**
- Verify certificate is from a trusted CA
- Check server SSL/TLS configuration
- Ensure certificate chain is complete

### "Certificate issuer does not match expected TLD providers"

**Possible Causes:**
- Certificate was renewed with a different CA
- Potential Man-in-the-Middle attack
- Misconfigured `alternativeTlds` list

**Solutions:**
- Verify actual certificate issuer in browser
- Update `alternativeTlds` configuration if CA changed legitimately
- Investigate if issuer is unexpected (security incident)

### "Hostname does not match certificate"

**Possible Causes:**
- Wrong certificate installed on server
- Missing Subject Alternative Names
- Accessing server by IP instead of hostname

**Solutions:**
- Verify certificate CN and SAN include the hostname
- Reissue certificate with correct hostname
- Use proper hostname in monitoring URL

### "Certificate expires in X days" (< 7 days)

**Action Required:**
- Renew certificate immediately
- Update monitoring after renewal
- Set up automated renewal if using Let's Encrypt

### Timeout Errors

**Possible Causes:**
- Network connectivity issues
- Server overloaded
- Firewall blocking connection

**Solutions:**
- Increase `timeoutMs` value
- Check network path to server
- Verify firewall rules allow HTTPS traffic

### "URL unreachable"

**Possible Causes:**
- Server is down
- DNS resolution failure
- Network routing issues

**Solutions:**
- Verify server is running
- Check DNS configuration
- Test connectivity from monitoring server

## Advanced Usage

### Monitoring Certificate Renewal

Schedule checks more frequently before expected renewal:

```yaml
- name: "Pre-Renewal Check"
  type: TLD
  schedule: "0 0 */4 * * *"  # Every 4 hours
  timeout: 8000
  retries: 3
  config:
    url: "https://example.com"
    timeoutMs: 5000
    alternativeTlds:
      - "Let's Encrypt"
```

### Internal Services with Custom CAs

For services using internal certificate authorities:

```yaml
- name: "Internal API SSL"
  type: TLD
  schedule: "0 0 6 * * *"
  timeout: 10000
  retries: 2
  config:
    url: "https://internal-api.corp.local"
    timeoutMs: 5000
    alternativeTlds:
      - "Corporate Root CA"
      - "Internal Issuing CA"
```

### Load Balancer Health Checks

Monitor certificates behind load balancers:

```yaml
- name: "Load Balancer SSL"
  type: TLD
  schedule: "0 */15 * * * *"  # Every 15 minutes
  timeout: 8000
  retries: 2
  config:
    url: "https://lb.example.com"
    timeoutMs: 5000
    alternativeTlds:
      - "DigiCert"
```

## Integration Tips

### Alerting Strategy

1. **Critical Alerts** (immediate action):
    - Certificate expired
    - Certificate issuer mismatch (potential MitM)
    - Hostname mismatch

2. **Warning Alerts** (plan action):
    - Certificate expires in < 7 days
    - Certificate expires in < 30 days

3. **Info Monitoring**:
    - Regular successful checks
    - Certificate renewal confirmations

### Scheduling Recommendations

| Endpoint Type | Recommended Schedule | Rationale |
|---------------|---------------------|-----------|
| Public websites | Every 12-24 hours | Balance between cost and safety |
| Payment/Auth APIs | Every 6 hours | Critical security endpoints |
| Internal services | Daily | Lower risk, less frequent checks |
| Pre-expiry period | Every 4 hours | Catch renewal issues quickly |

### Combining with Other Checks

Pair SSL checks with other monitoring for comprehensive coverage:

```yaml
checks:
  - name: "Website SSL"
    type: TLD
    # ... SSL config
  
  - name: "Website Uptime"
    type: HTTP
    # ... HTTP config
  
  - name: "Website Performance"
    type: RESPONSE_TIME
    # ... timing config
```