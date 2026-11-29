package employee.managment.employee;

import employee.managment.common.exception.InvalidStateException;
import employee.managment.employee.dto.EmployeeResponse;
import employee.managment.employee.dto.UpdateMyPhoneForm;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/ui/me/profile")
public class MeProfilePageController {

    private final EmployeeProfileService employeeProfileService;

    public MeProfilePageController(EmployeeProfileService employeeProfileService) {
        this.employeeProfileService = employeeProfileService;
    }

    @GetMapping
    public String viewMyProfile(Model model) {
        EmployeeResponse profile = employeeProfileService.getMyProfile();
        model.addAttribute("profile", profile);
        model.addAttribute("phoneForm", new UpdateMyPhoneForm(profile.phoneNo()));
        return "me/profile";
    }

    @PostMapping("/phone")
    public String updateMyPhone(
            @Valid @ModelAttribute("phoneForm") UpdateMyPhoneForm phoneForm,
            BindingResult result,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            model.addAttribute("profile", employeeProfileService.getMyProfile());
            return "me/profile";
        }

        try {
            employeeProfileService.updateMyPhone(phoneForm.toRequest());
        } catch (InvalidStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/ui/me/profile";
        }

        redirectAttributes.addFlashAttribute("successMessage", "Phone number updated successfully.");
        return "redirect:/ui/me/profile";
    }
}
