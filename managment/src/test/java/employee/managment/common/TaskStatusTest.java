package employee.managment.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TaskStatusTest {

    @Test
    void enforcesPendingToDoneToVerifiedOrder() {
        assertThat(TaskStatus.PENDING.canTransitionTo(TaskStatus.DONE)).isTrue();
        assertThat(TaskStatus.PENDING.canTransitionTo(TaskStatus.VERIFIED)).isFalse();
        assertThat(TaskStatus.PENDING.canTransitionTo(TaskStatus.PENDING)).isFalse();

        assertThat(TaskStatus.DONE.canTransitionTo(TaskStatus.VERIFIED)).isTrue();
        assertThat(TaskStatus.DONE.canTransitionTo(TaskStatus.PENDING)).isFalse();
        assertThat(TaskStatus.DONE.canTransitionTo(TaskStatus.DONE)).isFalse();

        for (TaskStatus target : TaskStatus.values()) {
            assertThat(TaskStatus.VERIFIED.canTransitionTo(target)).isFalse();
        }
    }
}
