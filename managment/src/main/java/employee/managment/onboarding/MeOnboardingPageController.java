package employee.managment.onboarding;

import employee.managment.common.TaskStatus;
import employee.managment.common.exception.InvalidStateException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.onboarding.dto.OnboardingTaskResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/ui/me/onboarding")
public class MeOnboardingPageController {

    private final OnboardingService onboardingService;

    public MeOnboardingPageController(OnboardingService onboardingService) {
        this.onboardingService = onboardingService;
    }

    @GetMapping
    public String myOnboardingPage(Model model) {
        List<OnboardingTaskResponse> tasks = onboardingService.getMyOnboardingTasks();
        long verifiedCount = tasks.stream().filter(t -> t.status() == TaskStatus.VERIFIED).count();
        int percent = tasks.isEmpty() ? 0 : (int) Math.round((verifiedCount * 100.0) / tasks.size());

        model.addAttribute("tasks", tasks);
        model.addAttribute("verifiedCount", verifiedCount);
        model.addAttribute("progressPercent", percent);
        return "me/onboarding";
    }

    @PostMapping("/tasks/{taskId}/complete")
    public String completeMyTask(
            @PathVariable Long taskId,
            RedirectAttributes redirectAttributes) {
        try {
            onboardingService.completeMyTask(taskId);
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Task marked as Done! HR will review and verify it."
            );
        } catch (InvalidStateException | ResourceNotFoundException | AccessDeniedException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/ui/me/onboarding";
    }
}
