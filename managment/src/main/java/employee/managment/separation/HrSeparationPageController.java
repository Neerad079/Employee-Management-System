package employee.managment.separation;

import employee.managment.common.TaskOwner;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.separation.dto.AcceptSeparationRequest;
import employee.managment.separation.dto.ExitTemplateForm;
import employee.managment.separation.dto.SeparationDetailResponse;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
@RequestMapping("/ui/hr/separations")
public class HrSeparationPageController {

    private final SeparationService separationService;
    private final ExitTemplateService exitTemplateService;

    public HrSeparationPageController(
            SeparationService separationService,
            ExitTemplateService exitTemplateService) {
        this.separationService = separationService;
        this.exitTemplateService = exitTemplateService;
    }

    @GetMapping
    public String separationsQueue(
            @RequestParam(value = "filter", defaultValue = "OPEN") String filter,
            Model model) {
        String normalizedFilter = filter.trim().toUpperCase();
        try {
            model.addAttribute("separations", separationService.getSeparations(normalizedFilter));
            model.addAttribute("selectedFilter", normalizedFilter);
        } catch (IllegalArgumentException ex) {
            model.addAttribute("separations", separationService.getSeparations("OPEN"));
            model.addAttribute("selectedFilter", "OPEN");
        }
        model.addAttribute("openCount", separationService.countOpenSeparations());
        return "hr/separations";
    }

    @GetMapping("/{id}")
    public String separationDetail(@PathVariable Long id, Model model) {
        SeparationDetailResponse detail = separationService.getSeparationDetail(id);
        model.addAttribute("detail", detail);
        model.addAttribute("sep", detail.separation());
        model.addAttribute("exitTasks", detail.exitTasks());
        return "hr/separation-detail";
    }

    @PostMapping("/{id}/accept")
    public String acceptSeparation(
            @PathVariable Long id,
            @RequestParam("approvedLastDay") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate approvedLastDay,
            @RequestParam(value = "hrComment", required = false) String hrComment,
            RedirectAttributes redirectAttributes) {
        try {
            separationService.acceptSeparation(id, new AcceptSeparationRequest(approvedLastDay, hrComment));
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Resignation accepted. Employee moved to Notice Period and exit checklist generated."
            );
        } catch (IllegalArgumentException | InvalidStateException | ResourceNotFoundException | AccessDeniedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/separations/" + id;
    }

    @PostMapping("/{id}/reject")
    public String rejectSeparation(
            @PathVariable Long id,
            @RequestParam(value = "hrComment", required = false) String hrComment,
            RedirectAttributes redirectAttributes) {
        try {
            separationService.rejectSeparation(id, hrComment);
            redirectAttributes.addFlashAttribute("successMessage", "Separation request rejected.");
        } catch (IllegalArgumentException | InvalidStateException | ResourceNotFoundException | AccessDeniedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/separations/" + id;
    }

    @PostMapping("/{id}/start-clearance")
    public String startClearance(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {
        try {
            separationService.startClearance(id);
            redirectAttributes.addFlashAttribute("successMessage", "Separation moved to In Clearance.");
        } catch (InvalidStateException | ResourceNotFoundException | AccessDeniedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/separations/" + id;
    }

    @PostMapping("/{id}/complete")
    public String completeSeparation(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {
        try {
            separationService.completeSeparation(id);
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Offboarding completed! Employee marked Exited, login disabled, active sessions expired, and pending leaves cancelled."
            );
        } catch (InvalidStateException | ResourceNotFoundException | AccessDeniedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/separations/" + id;
    }

    @PostMapping("/tasks/{taskId}/complete")
    public String completeHrExitTask(
            @PathVariable Long taskId,
            @RequestParam("separationId") Long separationId,
            RedirectAttributes redirectAttributes) {
        try {
            separationService.completeHrExitTask(taskId);
            redirectAttributes.addFlashAttribute("successMessage", "Exit task marked as Done.");
        } catch (InvalidStateException | ResourceNotFoundException | AccessDeniedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/separations/" + separationId;
    }

    @PostMapping("/tasks/{taskId}/verify")
    public String verifyExitTask(
            @PathVariable Long taskId,
            @RequestParam("separationId") Long separationId,
            RedirectAttributes redirectAttributes) {
        try {
            separationService.verifyExitTask(taskId);
            redirectAttributes.addFlashAttribute("successMessage", "Exit task verified.");
        } catch (InvalidStateException | ResourceNotFoundException | AccessDeniedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/separations/" + separationId;
    }

    // ---------- Exit Checklist Templates CRUD ----------

    @GetMapping("/templates")
    public String exitTemplatesPage(Model model) {
        model.addAttribute("templates", exitTemplateService.getAllTemplates());
        model.addAttribute("owners", TaskOwner.values());
        if (!model.containsAttribute("templateForm")) {
            model.addAttribute("templateForm", new ExitTemplateForm());
        }
        return "hr/exit-templates";
    }

    @PostMapping("/templates")
    public String createTemplate(
            @Valid @ModelAttribute("templateForm") ExitTemplateForm form,
            BindingResult result,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            model.addAttribute("templates", exitTemplateService.getAllTemplates());
            model.addAttribute("owners", TaskOwner.values());
            return "hr/exit-templates";
        }
        exitTemplateService.createTemplate(form.toRequest());
        redirectAttributes.addFlashAttribute("successMessage", "Exit checklist template added.");
        return "redirect:/ui/hr/separations/templates";
    }

    @PostMapping("/templates/{id}/edit")
    public String updateTemplate(
            @PathVariable Long id,
            @Valid @ModelAttribute ExitTemplateForm form,
            BindingResult result,
            RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Valid title, owner, and due days (>= 0) are required.");
            return "redirect:/ui/hr/separations/templates";
        }
        try {
            exitTemplateService.updateTemplate(id, form.toRequest());
            redirectAttributes.addFlashAttribute("successMessage", "Exit checklist template updated.");
        } catch (ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/separations/templates";
    }

    @PostMapping("/templates/{id}/delete")
    public String deleteTemplate(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {
        try {
            exitTemplateService.deleteTemplate(id);
            redirectAttributes.addFlashAttribute("successMessage", "Exit checklist template deleted.");
        } catch (ResourceNotFoundException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/hr/separations/templates";
    }
}
