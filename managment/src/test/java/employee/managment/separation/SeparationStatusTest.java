package employee.managment.separation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SeparationStatusTest {

    @Test
    void enforcesAllAllowedAndBlockedSeparationTransitions() {
        assertThat(SeparationStatus.SUBMITTED.canTransitionTo(SeparationStatus.ACCEPTED)).isTrue();
        assertThat(SeparationStatus.SUBMITTED.canTransitionTo(SeparationStatus.REJECTED)).isTrue();
        assertThat(SeparationStatus.SUBMITTED.canTransitionTo(SeparationStatus.WITHDRAWN)).isTrue();
        assertThat(SeparationStatus.SUBMITTED.canTransitionTo(SeparationStatus.IN_CLEARANCE)).isFalse();
        assertThat(SeparationStatus.SUBMITTED.canTransitionTo(SeparationStatus.COMPLETED)).isFalse();

        assertThat(SeparationStatus.ACCEPTED.canTransitionTo(SeparationStatus.IN_CLEARANCE)).isTrue();
        assertThat(SeparationStatus.ACCEPTED.canTransitionTo(SeparationStatus.WITHDRAWN)).isTrue();
        assertThat(SeparationStatus.ACCEPTED.canTransitionTo(SeparationStatus.COMPLETED)).isFalse();
        assertThat(SeparationStatus.ACCEPTED.canTransitionTo(SeparationStatus.REJECTED)).isFalse();

        assertThat(SeparationStatus.IN_CLEARANCE.canTransitionTo(SeparationStatus.COMPLETED)).isTrue();
        assertThat(SeparationStatus.IN_CLEARANCE.canTransitionTo(SeparationStatus.WITHDRAWN)).isTrue();
        assertThat(SeparationStatus.IN_CLEARANCE.canTransitionTo(SeparationStatus.ACCEPTED)).isFalse();

        for (SeparationStatus terminal : new SeparationStatus[]{
                SeparationStatus.COMPLETED, SeparationStatus.REJECTED, SeparationStatus.WITHDRAWN}) {
            assertThat(terminal.isOpen()).isFalse();
            for (SeparationStatus target : SeparationStatus.values()) {
                assertThat(terminal.canTransitionTo(target)).isFalse();
            }
        }
        assertThat(SeparationStatus.SUBMITTED.canTransitionTo(null)).isFalse();
    }
}
