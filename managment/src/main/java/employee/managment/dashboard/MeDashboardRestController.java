package employee.managment.dashboard;

import employee.managment.dashboard.dto.EmployeeDashboardSummary;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/dashboard")
public class MeDashboardRestController {

    private final DashboardService dashboardService;

    public MeDashboardRestController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping
    public EmployeeDashboardSummary getEmployeeDashboard() {
        return dashboardService.getEmployeeDashboard();
    }
}
