package de.bytewright.infra;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class WebHealthMonitoringToolApp {
  public static void main(String[] args) {
    SpringApplication.run(WebHealthMonitoringToolApp.class, args);
  }
}
