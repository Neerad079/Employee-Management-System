package employee.managment.employee;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EmployeeStatusTest {

    @Test
    void onboardingCanOnlyTransitionToActive() {
        assertThat(EmployeeStatus.ONBOARDING.canTransitionTo(EmployeeStatus.ACTIVE)).isTrue();
        assertThat(EmployeeStatus.ONBOARDING.canTransitionTo(EmployeeStatus.NOTICE_PERIOD)).isFalse();
        assertThat(EmployeeStatus.ONBOARDING.canTransitionTo(EmployeeStatus.EXITED)).isFalse();
        assertThat(EmployeeStatus.ONBOARDING.canTransitionTo(EmployeeStatus.ONBOARDING)).isFalse();
        assertThat(EmployeeStatus.ONBOARDING.canTransitionTo(null)).isFalse();
    }

    @Test
    void activeCanOnlyTransitionToNoticePeriod() {
        assertThat(EmployeeStatus.ACTIVE.canTransitionTo(EmployeeStatus.NOTICE_PERIOD)).isTrue();
        assertThat(EmployeeStatus.ACTIVE.canTransitionTo(EmployeeStatus.ONBOARDING)).isFalse();
        assertThat(EmployeeStatus.ACTIVE.canTransitionTo(EmployeeStatus.EXITED)).isFalse();
    }

    @Test
    void noticePeriodCanTransitionToActiveOrExited() {
        assertThat(EmployeeStatus.NOTICE_PERIOD.canTransitionTo(EmployeeStatus.ACTIVE)).isTrue();
        assertThat(EmployeeStatus.NOTICE_PERIOD.canTransitionTo(EmployeeStatus.EXITED)).isTrue();
        assertThat(EmployeeStatus.NOTICE_PERIOD.canTransitionTo(EmployeeStatus.ONBOARDING)).isFalse();
    }

    @Test
    void exitedIsFinal() {
        for (EmployeeStatus target : EmployeeStatus.values()) {
            assertThat(EmployeeStatus.EXITED.canTransitionTo(target)).isFalse();
        }
    }
}
