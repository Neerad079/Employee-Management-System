package employee.managment.separation.dto;

import employee.managment.common.TaskOwner;

public record ExitTemplateResponse(
        Long id,
        String title,
        String description,
        TaskOwner owner,
        Integer dueAfterDays
) {
}
