package employee.managment.dashboard;

import employee.managment.timesheet.TimesheetService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/ui/hr/dashboard")
public class HrDashboardPageController {

    private final DashboardService dashboardService;
    private final TimesheetService timesheetService;

    public HrDashboardPageController(DashboardService dashboardService, TimesheetService timesheetService) {
        this.dashboardService = dashboardService;
        this.timesheetService = timesheetService;
    }

    @GetMapping
    public String hrDashboard(Model model) {
        model.addAttribute("summary", dashboardService.getHrDashboard());
        model.addAttribute("weekHours", timesheetService.getWeekOverview(null));
        model.addAttribute("today", timesheetService.today());
        return "hr/dashboard";
    }
}
