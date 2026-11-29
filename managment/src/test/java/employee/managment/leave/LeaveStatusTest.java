package employee.managment.leave;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LeaveStatusTest {

    @Test
    void pendingCanTransitionToApprovedRejectedOrCancelled() {
        assertThat(LeaveStatus.PENDING.canTransitionTo(LeaveStatus.APPROVED)).isTrue();
        assertThat(LeaveStatus.PENDING.canTransitionTo(LeaveStatus.REJECTED)).isTrue();
        assertThat(LeaveStatus.PENDING.canTransitionTo(LeaveStatus.CANCELLED)).isTrue();
        assertThat(LeaveStatus.PENDING.canTransitionTo(LeaveStatus.PENDING)).isFalse();
        assertThat(LeaveStatus.PENDING.canTransitionTo(null)).isFalse();
    }

    @Test
    void decidedOrCancelledStatesAreFinal() {
        for (LeaveStatus terminal : new LeaveStatus[]{LeaveStatus.APPROVED, LeaveStatus.REJECTED, LeaveStatus.CANCELLED}) {
            for (LeaveStatus target : LeaveStatus.values()) {
                assertThat(terminal.canTransitionTo(target)).isFalse();
            }
        }
    }
}
