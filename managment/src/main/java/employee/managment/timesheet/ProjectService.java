package employee.managment.timesheet;

import employee.managment.audit.AuditAction;
import employee.managment.audit.AuditService;
import employee.managment.common.exception.DuplicateFieldException;
import employee.managment.common.exception.ResourceNotFoundException;
import employee.managment.timesheet.dto.ProjectRequest;
import employee.managment.timesheet.dto.ProjectResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/** HR-managed charge codes that timesheet entries are booked against. */
@Service
@Transactional(readOnly = true)
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final AuditService auditService;

    public ProjectService(ProjectRepository projectRepository, AuditService auditService) {
        this.projectRepository = projectRepository;
        this.auditService = auditService;
    }

    @PreAuthorize("hasRole('HR')")
    public List<ProjectResponse> getAllProjects() {
        return projectRepository.findAllByOrderByActiveDescCodeAsc().stream()
                .map(TimesheetMapper::toProjectResponse)
                .toList();
    }

    @PreAuthorize("isAuthenticated()")
    public List<ProjectResponse> getActiveProjects() {
        return projectRepository.findByActiveTrueOrderByCodeAsc().stream()
                .map(TimesheetMapper::toProjectResponse)
                .toList();
    }

    @Transactional
    @PreAuthorize("hasRole('HR')")
    public ProjectResponse createProject(ProjectRequest request) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (projectRepository.existsByCodeIgnoreCase(code)) {
            throw new DuplicateFieldException("code", "Project code " + code + " already exists");
        }
        Project project = projectRepository.save(Project.builder()
                .code(code)
                .name(request.name().trim())
                .clientName(request.clientName() == null || request.clientName().isBlank() ? null : request.clientName().trim())
                .defaultBillingType(request.defaultBillingType())
                .active(true)
                .build());
        auditService.record(AuditAction.PROJECT_CREATED, "PROJECT", project.getId(),
                project.getCode() + " - " + project.getName() + " (" + project.getDefaultBillingType().getDisplayName() + ")");
        return TimesheetMapper.toProjectResponse(project);
    }

    @Transactional
    @PreAuthorize("hasRole('HR')")
    public ProjectResponse setActive(Long projectId, boolean active) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project with id " + projectId + " not found"));
        project.setActive(active);
        projectRepository.save(project);
        auditService.record(AuditAction.PROJECT_UPDATED, "PROJECT", project.getId(),
                project.getCode() + (active ? " reopened for time booking" : " closed for time booking"));
        return TimesheetMapper.toProjectResponse(project);
    }
}
