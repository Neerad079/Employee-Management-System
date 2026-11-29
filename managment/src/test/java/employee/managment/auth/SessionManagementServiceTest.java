package employee.managment.auth;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;

import static org.assertj.core.api.Assertions.assertThat;

class SessionManagementServiceTest {

    @Test
    void expireUserSessionsExpiresOnlyTargetUserSessions() {
        SessionRegistry registry = new SessionRegistryImpl();
        SessionManagementService service = new SessionManagementService(registry);

        CustomUserDetails exitingUser = new CustomUserDetails(
                1L, "exiting@company.com", "hash", Role.EMPLOYEE, true, false, 10L
        );
        CustomUserDetails otherUser = new CustomUserDetails(
                2L, "staying@company.com", "hash", Role.EMPLOYEE, true, false, 11L
        );

        registry.registerNewSession("session-exit-1", exitingUser);
        registry.registerNewSession("session-stay-1", otherUser);

        int expired = service.expireUserSessions("EXITING@company.com");

        assertThat(expired).isEqualTo(1);
        SessionInformation exitSession = registry.getSessionInformation("session-exit-1");
        SessionInformation staySession = registry.getSessionInformation("session-stay-1");
        assertThat(exitSession).isNotNull();
        assertThat(exitSession.isExpired()).isTrue();
        assertThat(staySession).isNotNull();
        assertThat(staySession.isExpired()).isFalse();
    }
}
