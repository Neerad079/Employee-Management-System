package employee.managment.separation;

import employee.managment.auth.UserAccount;
import employee.managment.employee.Employee;
import employee.managment.separation.dto.ExitTaskResponse;
import employee.managment.separation.dto.ExitTemplateResponse;
import employee.managment.separation.dto.SeparationRequestResponse;

public final class SeparationMapper {

    private SeparationMapper() {
    }

    public static ExitTemplateResponse toTemplateResponse(ExitTaskTemplate template) {
        return new ExitTemplateResponse(
                template.getId(),
                template.getTitle(),
                template.getDescription(),
                template.getOwner(),
                template.getDueAfterDays()
        );
    }

    public static SeparationRequestResponse toSeparationResponse(SeparationRequest request) {
        Employee emp = request.getEmployee();
        return new SeparationRequestResponse(
                request.getId(),
                emp.getEmployeeId(),
                emp.getEmployeeCode(),
                emp.getFullName(),
                emp.getDepartment(),
                emp.getStatus(),
                request.getReason(),
                request.getRequestedLastDay(),
                request.getApprovedLastDay(),
                request.getStatus(),
                request.getHrComment(),
                request.getCreatedAt(),
                request.getDecidedAt()
        );
    }

    public static ExitTaskResponse toExitTaskResponse(ExitTask task) {
        Employee emp = task.getEmployee();
        SeparationRequest sep = task.getSeparationRequest();
        UserAccount verifier = task.getVerifiedBy();
        return new ExitTaskResponse(
                task.getId(),
                sep.getId(),
                sep.getStatus(),
                emp.getEmployeeId(),
                emp.getFullName(),
                task.getTitle(),
                task.getDescription(),
                task.getOwner(),
                task.getStatus(),
                task.getDueDate(),
                task.getCompletedAt(),
                verifier != null ? verifier.getId() : null,
                verifier != null ? verifier.getEmail() : null
        );
    }
}
