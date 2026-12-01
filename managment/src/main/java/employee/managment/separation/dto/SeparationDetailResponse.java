package employee.managment.separation.dto;

import employee.managment.common.TaskStatus;

import java.util.List;

public record SeparationDetailResponse(
        SeparationRequestResponse separation,
        List<ExitTaskResponse> exitTasks
) {
    public long completedTaskCount() {
        return exitTasks.stream()
                .filter(t -> t.status() == TaskStatus.DONE || t.status() == TaskStatus.VERIFIED)
                .count();
    }

    public boolean allExitTasksDone() {
        return exitTasks.stream().noneMatch(t -> t.status() == TaskStatus.PENDING);
    }

    public int progressPercent() {
        if (exitTasks.isEmpty()) {
            return 100;
        }
        return (int) Math.round((completedTaskCount() * 100.0) / exitTasks.size());
    }
}
