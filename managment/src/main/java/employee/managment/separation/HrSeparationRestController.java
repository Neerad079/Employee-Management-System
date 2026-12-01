package employee.managment.separation;

import employee.managment.separation.dto.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/hr")
public class HrSeparationRestController {

    private final ExitTemplateService exitTemplateService;
    private final SeparationService separationService;

    public HrSeparationRestController(
            ExitTemplateService exitTemplateService,
            SeparationService separationService) {
        this.exitTemplateService = exitTemplateService;
        this.separationService = separationService;
    }

    // ---------- Exit Checklist Templates ----------

    @GetMapping("/exit-templates")
    public ResponseEntity<List<ExitTemplateResponse>> listTemplates() {
        return ResponseEntity.ok(exitTemplateService.getAllTemplates());
    }

    @PostMapping("/exit-templates")
    public ResponseEntity<ExitTemplateResponse> createTemplate(@Valid @RequestBody ExitTemplateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(exitTemplateService.createTemplate(request));
    }

    @PutMapping("/exit-templates/{id}")
    public ResponseEntity<ExitTemplateResponse> updateTemplate(
            @PathVariable Long id,
            @Valid @RequestBody ExitTemplateRequest request) {
        return ResponseEntity.ok(exitTemplateService.updateTemplate(id, request));
    }

    @DeleteMapping("/exit-templates/{id}")
    public ResponseEntity<Void> deleteTemplate(@PathVariable Long id) {
        exitTemplateService.deleteTemplate(id);
        return ResponseEntity.noContent().build();
    }

    // ---------- Separation Requests & Exit Tasks ----------

    @GetMapping("/separations")
    public ResponseEntity<List<SeparationRequestResponse>> listSeparations(
            @RequestParam(value = "filter", defaultValue = "OPEN") String filter) {
        return ResponseEntity.ok(separationService.getSeparations(filter));
    }

    @GetMapping("/separations/{id}")
    public ResponseEntity<SeparationDetailResponse> getSeparationDetail(@PathVariable Long id) {
        return ResponseEntity.ok(separationService.getSeparationDetail(id));
    }

    @PostMapping("/separations/{id}/accept")
    public ResponseEntity<SeparationDetailResponse> acceptSeparation(
            @PathVariable Long id,
            @Valid @RequestBody AcceptSeparationRequest request) {
        return ResponseEntity.ok(separationService.acceptSeparation(id, request));
    }

    @PostMapping("/separations/{id}/reject")
    public ResponseEntity<SeparationRequestResponse> rejectSeparation(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) RejectSeparationRequest body) {
        String comment = body != null ? body.hrComment() : null;
        return ResponseEntity.ok(separationService.rejectSeparation(id, comment));
    }

    @PostMapping("/separations/{id}/start-clearance")
    public ResponseEntity<SeparationRequestResponse> startClearance(@PathVariable Long id) {
        return ResponseEntity.ok(separationService.startClearance(id));
    }

    @PostMapping("/separations/{id}/complete")
    public ResponseEntity<SeparationDetailResponse> completeSeparation(@PathVariable Long id) {
        return ResponseEntity.ok(separationService.completeSeparation(id));
    }

    @PostMapping("/exit-tasks/{taskId}/complete")
    public ResponseEntity<ExitTaskResponse> completeHrExitTask(@PathVariable Long taskId) {
        return ResponseEntity.ok(separationService.completeHrExitTask(taskId));
    }

    @PostMapping("/exit-tasks/{taskId}/verify")
    public ResponseEntity<ExitTaskResponse> verifyExitTask(@PathVariable Long taskId) {
        return ResponseEntity.ok(separationService.verifyExitTask(taskId));
    }
}
