# InfraMonitor 

InfraMonitor is a lightweight, extensible health monitoring application designed to run periodic checks on your infrastructure components. It loads monitor definitions from a central configuration file and provides a simple, at-a-glance dashboard of your services' health.

> This project, including this README, was developed / "vibe coded" with significant assistance from LLMs.
> 
> The code serves as a functional example of modern application design but should be thoroughly reviewed, secured, and adapted before use in any production environment.

![img.png](docs/img.png)

## Core Features

- Configuration-driven: Define all your monitors in a single, easy-to-read monitors.yml file.

- Extensible Architecture: Built using a Hexagonal (Ports and Adapters) architecture. Adding new check types (e.g., TCP, gRPC, SELENIUM) is as simple as implementing one interface.

- Scheduled Checks: Uses a built-in scheduler to run checks periodically, with cron-based scheduling per monitor.

- Retry Logic: Built-in support for retries with configurable delay and attempt counts for each monitor.

- SSR Dashboard: A simple, server-side rendered dashboard (using Thymeleaf) for immediate, real-time status visibility.

- Alert Generation: Generates alert records on check failure. This tool is not an alerting platform itself but is designed to forward these alerts to more sophisticated tools like Grafana, Alertmanager, or PagerDuty.

## dashboard

The application provides a web interface to visualize the status of all configured monitors.

The dashboard displays:

- Current Status (UP, DOWN, UNKNOWN)

- Last Check Time and Next Scheduled Check (with a live countdown)

- Response Time for the last successful check

- The Last Error Message if the service is down

## Architecture 🏗️

The application follows the Hexagonal (Ports and Adapters) architecture. This clean separation makes the application easy to maintain and extend.

- Core Domain: Contains the core business logic (MonitorScheduler, CheckExecutor) and models (MonitorDefinition, CheckResult).

- Ports (Interfaces): The ServiceCheck interface defines the contract for any new type of check.

- Adapters (Implementations):

   - HttpChecker: An adapter that implements ServiceCheck to perform HTTP health checks.

   - ActuatorHealthChecker: Implements ServiceCheck (type: ACTUATOR_HEALTH) to poll a Spring Boot Actuator /health endpoint and verify its JSON status is "UP".

   - S3FileAgeChecker: Implements ServiceCheck (type: S3_FILE_AGE) to monitor an S3 bucket and ensure the most recent file is within a specified age limit, useful for verifying backups or ETL jobs. [See here](src/main/java/de/bytewright/infra/monitor/adapter/checkS3FileAge/S3FileAgeChecker.md).

   - SslCertChecker: Implements ServiceCheck (type: SSL) to monitor cert status of a page. [See here](src/main/java/de/bytewright/infra/monitor/adapter/checkSSLCert/sslcert.md).

   - TldChecker: Implements ServiceCheck (type: TLD) to check a primary URL and, upon failure, check a list of alternative URLs to help diagnose domain vs. provider issues.

   - WebController: An adapter that exposes the status data to the Thymeleaf frontend.

## Getting Started

Prerequisites

- Java 17+

- Maven 3.8+ (or Gradle)

### Configuration

Monitors are defined in `src/main/resources/monitors.yml`.

The application loads this file on startup. You can add as many monitors as you need, and the type field will dynamically select the correct checker.

Here is an example from `monitors.yml`:
YAML
```
monitors:
- name: "META front page"
  type: HTTP
  schedule: "0 */5 * * * *"  # Every 5 minutes
  retries: 3
  retryDelayMs: 12222
  timeoutMs: 5555
  config:
  url: "https://www.meta.com"
  expectedStatus: [200, 302]

- name: "NASA InSight: Mars Weather API"
  type: HTTP
  schedule: "0 */10 * * * *" # Every 10 minutes
  retries: 2
  timeoutMs: 3000
  config:
  url: "https://api.nasa.gov/insight_weather/?api_key=DEMO_KEY&feedtype=json"
  expectedStatus: [200]

- name: "Domain Check"
  type: TLD
  schedule: "0 0 */6 * * *"  # Every 6 hours
  config:
  url: "example.com"
```
The path to this file can be overridden in [application.yml](src/main/resources/application.yml) by setting the `app.monitor.definition-file` property.

### Running the Application

You can run the application using the standard Spring Boot Maven plugin:
Bash
```
mvn spring-boot:run
```
Once running, the dashboard will be available at http://localhost:8080/.

## Persistence

By default, the service is configured to use an in-memory database (H2).

> Switching to something more reliable should be fairly simple, see [application.yml](src/main/resources/application.yml).
> 
> The code uses JPA repositories and entities

## Extensibility: Adding a New Checker  🔌

Adding a new check type (e.g., for TCP or SSL) is the primary extension point of this application.

 - Create a Config Record/Class: This class will hold the specific configuration from the config: block in your YAML (e.g., SslConfig with a host and port field).

 - Implement the ServiceCheck Interface:

     - Create a new class (e.g., SslChecker).

     - Implement ServiceCheck<SslConfig>.

     - Annotate it with @Service so Spring can inject it.

 - Implement the Methods:

    - getCheckType(): Return the string that matches the type field in the YAML (e.g., "SSL").

    - getConfigClass(): Return SslConfig.class.

    - executeCheck(SslConfig config): Write your check logic here. Return a CheckResultData object.

    - doValidateConfig(MonitorDefinition def, SslConfig config): (Optional) Add validation logic for the config.

The MonitorScheduler and CheckExecutor will automatically find and use your new service.

## Technology Stack

 - Core: Spring Boot 3

 - Checks: Spring WebFlux (WebClient) for non-blocking HTTP checks

 - Scheduling: Spring Scheduler (@Scheduled)

 - Persistence: Spring Data JPA / Hibernate

 - Frontend: Thymeleaf (Server-Side Rendering)

 - Parsing: Jackson (for YAML and JSON)

 - Utilities: Lombok