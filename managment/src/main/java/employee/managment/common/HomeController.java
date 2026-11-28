package employee.managment.common;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    @GetMapping("/")
    public String home() {
        return "redirect:/ui/hr/employees";
    }

    @GetMapping("/ui/hello")
    public String helloPage(Model model) {
        model.addAttribute("message", "Welcome to the Employee Management System!");
        return "hello";
    }
}
