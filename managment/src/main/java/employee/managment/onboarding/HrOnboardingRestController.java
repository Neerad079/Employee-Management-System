package employee.managment.onboarding;

import employee.managment.onboarding.dto.EmployeeOnboardingSummary;
import employee.managment.onboarding.dto.OnboardingTaskResponse;
import employee.managment.onboarding.dto.OnboardingTemplateRequest;
import employee.managment.onboarding.dto.OnboardingTemplateResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/hr/onboarding")
public class HrOnboardingRestController {

    private final OnboardingTemplateService templateService;
    private final OnboardingService onboardingService;

    public HrOnboardingRestController(
            OnboardingTemplateService templateService,
            OnboardingService onboardingService) {
        this.templateService = templateService;
        this.onboardingService = onboardingService;
    }

    // ---------- Templates ----------

    @GetMapping("/templates")
    public ResponseEntity<List<OnboardingTemplateResponse>> listTemplates() {
        return ResponseEntity.ok(templateService.getAllTemplates());
    }

    @PostMapping("/templates")
    public ResponseEntity<OnboardingTemplateResponse> createTemplate(
            @Valid @RequestBody OnboardingTemplateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(templateService.createTemplate(request));
    }

    @PutMapping("/templates/{id}")
    public ResponseEntity<OnboardingTemplateResponse> updateTemplate(
            @PathVariable Long id,
            @Valid @RequestBody OnboardingTemplateRequest request) {
        return ResponseEntity.ok(templateService.updateTemplate(id, request));
    }

    @DeleteMapping("/templates/{id}")
    public ResponseEntity<Void> deleteTemplate(@PathVariable Long id) {
        templateService.deleteTemplate(id);
        return ResponseEntity.noContent().build();
    }

    // ---------- Onboarding Progress & Tasks ----------

    @GetMapping("/overview")
    public ResponseEntity<List<EmployeeOnboardingSummary>> getOverview(
            @RequestParam(value = "all", defaultValue = "false") boolean includeAll) {
        return ResponseEntity.ok(onboardingService.getOnboardingOverview(!includeAll));
    }

    @GetMapping("/employees/{employeeId}/tasks")
    public ResponseEntity<List<OnboardingTaskResponse>> getEmployeeTasks(@PathVariable Long employeeId) {
        return ResponseEntity.ok(onboardingService.getTasksForEmployee(employeeId));
    }

    @PostMapping("/tasks/{taskId}/complete")
    public ResponseEntity<OnboardingTaskResponse> completeHrTask(@PathVariable Long taskId) {
        return ResponseEntity.ok(onboardingService.completeHrTask(taskId));
    }

    @PostMapping("/tasks/{taskId}/verify")
    public ResponseEntity<OnboardingTaskResponse> verifyTask(@PathVariable Long taskId) {
        return ResponseEntity.ok(onboardingService.verifyTask(taskId));
    }
}
