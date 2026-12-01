package employee.managment.dashboard;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/ui/hr/dashboard")
public class HrDashboardPageController {

    private final DashboardService dashboardService;

    public HrDashboardPageController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping
    public String hrDashboard(Model model) {
        model.addAttribute("summary", dashboardService.getHrDashboard());
        return "hr/dashboard";
    }
}
