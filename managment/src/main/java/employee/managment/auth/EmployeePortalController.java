package employee.managment.auth;

import employee.managment.dashboard.DashboardService;
import employee.managment.dashboard.dto.EmployeeDashboardSummary;
import employee.managment.timesheet.TimesheetService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/ui/me")
public class EmployeePortalController {

    private final DashboardService dashboardService;
    private final TimesheetService timesheetService;

    public EmployeePortalController(DashboardService dashboardService, TimesheetService timesheetService) {
        this.dashboardService = dashboardService;
        this.timesheetService = timesheetService;
    }

    @GetMapping("/dashboard")
    public String employeeDashboard(Authentication authentication, Model model) {
        EmployeeDashboardSummary summary = dashboardService.getEmployeeDashboard();
        model.addAttribute("userEmail", authentication.getName());
        model.addAttribute("summary", summary);
        model.addAttribute("profile", summary.profile());
        model.addAttribute("week", timesheetService.getMyCurrentWeekOrNull());
        model.addAttribute("today", timesheetService.today());
        return "me/dashboard";
    }
}
