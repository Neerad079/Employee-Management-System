package employee.managment.onboarding;

import employee.managment.onboarding.dto.OnboardingTaskResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/me/onboarding")
public class MeOnboardingRestController {

    private final OnboardingService onboardingService;

    public MeOnboardingRestController(OnboardingService onboardingService) {
        this.onboardingService = onboardingService;
    }

    @GetMapping("/tasks")
    public ResponseEntity<List<OnboardingTaskResponse>> getMyTasks() {
        return ResponseEntity.ok(onboardingService.getMyOnboardingTasks());
    }

    @PostMapping("/tasks/{taskId}/complete")
    public ResponseEntity<OnboardingTaskResponse> completeMyTask(@PathVariable Long taskId) {
        return ResponseEntity.ok(onboardingService.completeMyTask(taskId));
    }
}
