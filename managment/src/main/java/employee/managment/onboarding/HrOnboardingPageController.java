package employee.managment.onboarding;

import employee.managment.common.TaskOwner;
import employee.managment.common.TaskStatus;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.employee.EmployeeService;
import employee.managment.employee.EmployeeStatus;
import employee.managment.employee.dto.EmployeeResponse;
import employee.managment.onboarding.dto.OnboardingTaskResponse;
import employee.managment.onboarding.dto.OnboardingTemplateForm;
import jakarta.validation.Valid;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/ui/hr/onboarding")
public class HrOnboardingPageController {

    private final OnboardingService onboardingService;
    private final OnboardingTemplateService templateService;
    private final EmployeeService employeeService;

    public HrOnboardingPageController(
            OnboardingService onboardingService,
            OnboardingTemplateService templateService,
            EmployeeService employeeService) {
        this.onboardingService = onboardingService;
        this.templateService = templateService;
        this.employeeService = employeeService;
    }

    @GetMapping
    public String onboardingOverview(
            @RequestParam(value = "filter", defaultValue = "ONBOARDING") String filter,
            Model model) {
        boolean onlyOnboarding = !"ALL".equalsIgnoreCase(filter);
        model.addAttribute("selectedFilter", onlyOnboarding ? "ONBOARDING" : "ALL");
        model.addAttribute("summaries", onboardingService.getOnboardingOverview(onlyOnboarding));
        return "hr/onboarding";
    }

    @GetMapping("/employees/{employeeId}")
    public String employeeChecklist(@PathVariable Long employeeId, Model model) {
        EmployeeResponse employee = employeeService.getEmployeeById(employeeId);
        List<OnboardingTaskResponse> tasks = onboardingService.getTasksForEmployee(employeeId);
        long verifiedCount = tasks.stream().filter(t -> t.status() == TaskStatus.VERIFIED).count();
        int percent = tasks.isEmpty() ? 0 : (int) Math.round((verifiedCount * 100.0) / tasks.size());

        model.addAttribute("employee", employee);
        model.addAttribute("tasks", tasks);
        model.addAttribute("verifiedCount", verifiedCount);
        model.addAttribute("progressPercent", percent);
        return "hr/onboarding-detail";
    }

    @PostMapping("/tasks/{taskId}/complete")
    public String completeHrTask(
            @PathVariable Long taskId,
            @RequestParam("employeeId") Long employeeId,
            RedirectAttributes redirectAttributes) {
        try {
            onboardingService.completeHrTask(taskId);
            redirectAttributes.addFlashAttribute("successMessage", "HR task marked as Done. You can now verify it.");
        } catch (InvalidStateException | ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/onboarding/employees/" + employeeId;
    }

    @PostMapping("/tasks/{taskId}/verify")
    public String verifyTask(
            @PathVariable Long taskId,
            @RequestParam("employeeId") Long employeeId,
            RedirectAttributes redirectAttributes) {
        try {
            OnboardingTaskResponse updated = onboardingService.verifyTask(taskId);
            if (updated.employeeStatus() == EmployeeStatus.ACTIVE) {
                redirectAttributes.addFlashAttribute(
                        "successMessage",
                        "All onboarding tasks verified! Employee has automatically been promoted to ACTIVE."
                );
            } else {
                redirectAttributes.addFlashAttribute("successMessage", "Task verified successfully.");
            }
        } catch (InvalidStateException | ResourceNotFoundException | AccessDeniedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/onboarding/employees/" + employeeId;
    }

    // ---------- Templates CRUD ----------

    @GetMapping("/templates")
    public String templatesPage(Model model) {
        model.addAttribute("templates", templateService.getAllTemplates());
        model.addAttribute("owners", TaskOwner.values());
        if (!model.containsAttribute("templateForm")) {
            model.addAttribute("templateForm", new OnboardingTemplateForm());
        }
        return "hr/onboarding-templates";
    }

    @PostMapping("/templates")
    public String createTemplate(
            @Valid @ModelAttribute("templateForm") OnboardingTemplateForm form,
            BindingResult result,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            model.addAttribute("templates", templateService.getAllTemplates());
            model.addAttribute("owners", TaskOwner.values());
            return "hr/onboarding-templates";
        }

        templateService.createTemplate(form.toRequest());
        redirectAttributes.addFlashAttribute("successMessage", "Onboarding template added.");
        return "redirect:/ui/hr/onboarding/templates";
    }

    @PostMapping("/templates/{id}/edit")
    public String updateTemplate(
            @PathVariable Long id,
            @Valid @ModelAttribute OnboardingTemplateForm form,
            BindingResult result,
            RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Valid title, owner, and due days (>= 0) are required.");
            return "redirect:/ui/hr/onboarding/templates";
        }

        try {
            templateService.updateTemplate(id, form.toRequest());
            redirectAttributes.addFlashAttribute("successMessage", "Onboarding template updated.");
        } catch (ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/onboarding/templates";
    }

    @PostMapping("/templates/{id}/delete")
    public String deleteTemplate(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {
        try {
            templateService.deleteTemplate(id);
            redirectAttributes.addFlashAttribute("successMessage", "Onboarding template deleted.");
        } catch (ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/onboarding/templates";
    }
}
