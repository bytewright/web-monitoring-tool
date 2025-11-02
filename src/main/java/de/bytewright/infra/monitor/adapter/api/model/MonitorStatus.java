package de.bytewright.infra.monitor.adapter.api.model;

/** Represents the high-level status of a monitor for the dashboard. */
public enum MonitorStatus {
  UP, // Last check was successful
  DOWN, // Last check failed
  UNKNOWN // No check results found yet
}
