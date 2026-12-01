package employee.managment.dashboard;

import employee.managment.dashboard.dto.HrDashboardSummary;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/hr/dashboard")
public class HrDashboardRestController {

    private final DashboardService dashboardService;

    public HrDashboardRestController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping
    public HrDashboardSummary getHrDashboard() {
        return dashboardService.getHrDashboard();
    }
}
