package employee.managment.timesheet;

import employee.managment.timesheet.dto.ProjectResponse;
import employee.managment.timesheet.dto.TimesheetEntryRequest;
import employee.managment.timesheet.dto.TimesheetEntryResponse;
import employee.managment.timesheet.dto.TimesheetWeekResponse;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/me")
public class MeTimesheetRestController {

    private final TimesheetService timesheetService;
    private final ProjectService projectService;

    public MeTimesheetRestController(TimesheetService timesheetService, ProjectService projectService) {
        this.timesheetService = timesheetService;
        this.projectService = projectService;
    }

    @GetMapping("/projects")
    public ResponseEntity<List<ProjectResponse>> getBookableProjects() {
        return ResponseEntity.ok(projectService.getActiveProjects());
    }

    /** The week containing {@code week} (defaults to the current week). */
    @GetMapping("/timesheet")
    public ResponseEntity<TimesheetWeekResponse> getMyWeek(
            @RequestParam(value = "week", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week) {
        return ResponseEntity.ok(timesheetService.getMyWeek(week));
    }

    @PostMapping("/timesheet/entries")
    public ResponseEntity<TimesheetEntryResponse> addEntry(@Valid @RequestBody TimesheetEntryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(timesheetService.addMyEntry(request));
    }

    @DeleteMapping("/timesheet/entries/{id}")
    public ResponseEntity<Void> deleteEntry(@PathVariable Long id) {
        timesheetService.deleteMyEntry(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/timesheet/submit")
    public ResponseEntity<TimesheetWeekResponse> submitWeek(
            @RequestParam("week") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week) {
        return ResponseEntity.ok(timesheetService.submitMyWeek(week));
    }
}
