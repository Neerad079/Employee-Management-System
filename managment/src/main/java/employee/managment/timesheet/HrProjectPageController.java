package employee.managment.timesheet;

import employee.managment.common.exception.DuplicateFieldException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.timesheet.dto.ProjectForm;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/ui/hr/projects")
public class HrProjectPageController {

    private final ProjectService projectService;

    public HrProjectPageController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @GetMapping
    public String projects(Model model) {
        if (!model.containsAttribute("projectForm")) {
            model.addAttribute("projectForm", new ProjectForm());
        }
        populate(model);
        return "hr/projects";
    }

    @PostMapping
    public String createProject(
            @Valid @ModelAttribute("projectForm") ProjectForm form,
            BindingResult result,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            populate(model);
            return "hr/projects";
        }
        try {
            var created = projectService.createProject(form.toRequest());
            redirectAttributes.addFlashAttribute("successMessage",
                    "Project " + created.code() + " created. Employees can now book time against it.");
            return "redirect:/ui/hr/projects";
        } catch (DuplicateFieldException ex) {
            result.rejectValue(ex.getField(), "duplicate", ex.getMessage());
            populate(model);
            return "hr/projects";
        }
    }

    @PostMapping("/{id}/active")
    public String setActive(
            @PathVariable Long id,
            @RequestParam("value") boolean active,
            RedirectAttributes redirectAttributes) {
        try {
            var project = projectService.setActive(id, active);
            redirectAttributes.addFlashAttribute("successMessage",
                    project.code() + (active ? " reopened for time booking." : " closed for time booking."));
        } catch (ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/projects";
    }

    private void populate(Model model) {
        model.addAttribute("projects", projectService.getAllProjects());
        model.addAttribute("billingTypes", BillingType.values());
    }
}
