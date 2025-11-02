package de.bytewright.infra.monitor.adapter.api.controller;

import de.bytewright.infra.monitor.adapter.api.MonitorService;
import de.bytewright.infra.monitor.adapter.api.model.MonitorStatusDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

@Controller
@RequiredArgsConstructor
public class DashboardController {

  private final MonitorService monitorService;

  @GetMapping("/")
  public String getDashboard(Model model) {
    // 1. Fetch the list of DTOs from the service
    List<MonitorStatusDto> statuses = monitorService.getDashboardStatus();

    // 2. Add the list to the model under the name "monitorStatuses"
    //    This is what Thymeleaf's th:each="monitor : ${monitorStatuses}" will use.
    model.addAttribute("monitorStatuses", statuses);

    // 3. Return the name of the Thymeleaf template file (dashboard.html)
    return "dashboard";
  }

  // Stub for the alerts page
  @GetMapping("/alerts")
  public String getAlerts(Model model) {
    // Add logic to fetch alerts here
    // model.addAttribute("alerts", alertService.getAlerts());
    return "alerts"; // Assumes you create alerts.html
  }

  // Stub for the monitor detail page
  @GetMapping("/monitor/{name}")
  public String getMonitorDetail(Model model) {
    // Add logic to fetch monitor details here
    // model.addAttribute("definition", ...);
    // model.addAttribute("history", ...);
    return "monitor-detail"; // Assumes you create monitor-detail.html
  }
}
