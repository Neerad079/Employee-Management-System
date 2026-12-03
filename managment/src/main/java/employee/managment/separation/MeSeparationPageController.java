package employee.managment.separation;

import employee.managment.common.exception.InvalidStateException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.employee.EmployeeProfileService;
import employee.managment.employee.EmployeeStatus;
import employee.managment.employee.dto.EmployeeResponse;
import employee.managment.separation.dto.SeparationDetailResponse;
import employee.managment.separation.dto.SubmitSeparationForm;
import jakarta.validation.Valid;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Optional;

@Controller
@RequestMapping("/ui/me/separation")
public class MeSeparationPageController {

    private final SeparationService separationService;
    private final EmployeeProfileService employeeProfileService;

    public MeSeparationPageController(
            SeparationService separationService,
            EmployeeProfileService employeeProfileService) {
        this.separationService = separationService;
        this.employeeProfileService = employeeProfileService;
    }

    @GetMapping
    public String mySeparationPage(Model model) {
        populateModel(model);
        if (!model.containsAttribute("separationForm")) {
            model.addAttribute("separationForm", new SubmitSeparationForm());
        }
        return "me/separation";
    }

    @PostMapping
    public String submitSeparation(
            @Valid @ModelAttribute("separationForm") SubmitSeparationForm form,
            BindingResult result,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            populateModel(model);
            return "me/separation";
        }

        try {
            separationService.submitSeparation(form.toRequest());
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Resignation request submitted. HR will review it shortly."
            );
            return "redirect:/ui/me/separation";
        } catch (IllegalArgumentException | InvalidStateException | ResourceNotFoundException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            populateModel(model);
            return "me/separation";
        }
    }

    @PostMapping("/{id}/withdraw")
    public String withdrawSeparation(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {
        try {
            separationService.withdrawMySeparation(id);
            redirectAttributes.addFlashAttribute("successMessage", "Separation request withdrawn.");
        } catch (InvalidStateException | ResourceNotFoundException | AccessDeniedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/me/separation";
    }

    @PostMapping("/tasks/{taskId}/complete")
    public String completeMyExitTask(
            @PathVariable Long taskId,
            RedirectAttributes redirectAttributes) {
        try {
            separationService.completeMyExitTask(taskId);
            redirectAttributes.addFlashAttribute("successMessage", "Exit task marked as Done.");
        } catch (InvalidStateException | ResourceNotFoundException | AccessDeniedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/me/separation";
    }

    private void populateModel(Model model) {
        EmployeeResponse profile = employeeProfileService.getMyProfile();
        Optional<SeparationDetailResponse> openDetail = separationService.getMyOpenSeparationDetail();
        boolean canSubmit = profile.status() == EmployeeStatus.ACTIVE && openDetail.isEmpty();

        model.addAttribute("profile", profile);
        model.addAttribute("openDetail", openDetail.orElse(null));
        model.addAttribute("history", separationService.getMySeparations());
        model.addAttribute("canSubmit", canSubmit);
    }
}
