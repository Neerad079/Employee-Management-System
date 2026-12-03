package employee.managment.separation;

import employee.managment.separation.dto.ExitTaskResponse;
import employee.managment.separation.dto.SeparationDetailResponse;
import employee.managment.separation.dto.SeparationRequestResponse;
import employee.managment.separation.dto.SubmitSeparationRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/me/separations")
public class MeSeparationRestController {

    private final SeparationService separationService;

    public MeSeparationRestController(SeparationService separationService) {
        this.separationService = separationService;
    }

    @GetMapping
    public ResponseEntity<List<SeparationRequestResponse>> getMySeparations() {
        return ResponseEntity.ok(separationService.getMySeparations());
    }

    @GetMapping("/current")
    public ResponseEntity<SeparationDetailResponse> getMyCurrentSeparation() {
        return separationService.getMyOpenSeparationDetail()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping
    public ResponseEntity<SeparationRequestResponse> submitSeparation(
            @Valid @RequestBody SubmitSeparationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(separationService.submitSeparation(request));
    }

    @PostMapping("/{id}/withdraw")
    public ResponseEntity<SeparationRequestResponse> withdrawMySeparation(@PathVariable Long id) {
        return ResponseEntity.ok(separationService.withdrawMySeparation(id));
    }

    @PostMapping("/tasks/{taskId}/complete")
    public ResponseEntity<ExitTaskResponse> completeMyExitTask(@PathVariable Long taskId) {
        return ResponseEntity.ok(separationService.completeMyExitTask(taskId));
    }
}
