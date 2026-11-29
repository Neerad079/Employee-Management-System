package employee.managment.auth;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/ui/me")
public class EmployeePortalController {

    @GetMapping("/dashboard")
    public String employeeDashboard(Authentication authentication, Model model) {
        model.addAttribute("userEmail", authentication.getName());
        if (authentication.getPrincipal() instanceof CustomUserDetails customUser) {
            model.addAttribute("employeeId", customUser.getEmployeeId());
        }
        return "me/dashboard";
    }
}
