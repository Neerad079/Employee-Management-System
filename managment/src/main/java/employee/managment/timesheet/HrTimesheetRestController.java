package employee.managment.timesheet;

import employee.managment.timesheet.dto.ProjectRequest;
import employee.managment.timesheet.dto.ProjectResponse;
import employee.managment.timesheet.dto.TimesheetReviewRequest;
import employee.managment.timesheet.dto.TimesheetWeekOverview;
import employee.managment.timesheet.dto.TimesheetWeekResponse;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/hr")
public class HrTimesheetRestController {

    private final TimesheetService timesheetService;
    private final ProjectService projectService;

    public HrTimesheetRestController(TimesheetService timesheetService, ProjectService projectService) {
        this.timesheetService = timesheetService;
        this.projectService = projectService;
    }

    @GetMapping("/timesheets")
    public ResponseEntity<TimesheetWeekOverview> getWeekOverview(
            @RequestParam(value = "week", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week) {
        return ResponseEntity.ok(timesheetService.getWeekOverview(week));
    }

    @GetMapping("/timesheets/{id}")
    public ResponseEntity<TimesheetWeekResponse> getTimesheet(@PathVariable Long id) {
        return ResponseEntity.ok(timesheetService.getTimesheet(id));
    }

    @PostMapping("/timesheets/{id}/approve")
    public ResponseEntity<TimesheetWeekResponse> approve(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) TimesheetReviewRequest review) {
        return ResponseEntity.ok(timesheetService.approve(id, review));
    }

    @PostMapping("/timesheets/{id}/reject")
    public ResponseEntity<TimesheetWeekResponse> reject(
            @PathVariable Long id,
            @Valid @RequestBody TimesheetReviewRequest review) {
        return ResponseEntity.ok(timesheetService.reject(id, review));
    }

    @GetMapping("/projects")
    public ResponseEntity<List<ProjectResponse>> getProjects() {
        return ResponseEntity.ok(projectService.getAllProjects());
    }

    @PostMapping("/projects")
    public ResponseEntity<ProjectResponse> createProject(@Valid @RequestBody ProjectRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(projectService.createProject(request));
    }

    @PatchMapping("/projects/{id}/active")
    public ResponseEntity<ProjectResponse> setProjectActive(
            @PathVariable Long id,
            @RequestParam("value") boolean active) {
        return ResponseEntity.ok(projectService.setActive(id, active));
    }
}
