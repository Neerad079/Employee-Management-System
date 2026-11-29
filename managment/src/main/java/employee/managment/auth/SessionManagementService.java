package employee.managment.auth;

import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
public class SessionManagementService {

    private final SessionRegistry sessionRegistry;

    public SessionManagementService(SessionRegistry sessionRegistry) {
        this.sessionRegistry = sessionRegistry;
    }

    /**
     * Immediately expires all active HTTP sessions for the given user email.
     * Used during offboarding so an exited employee loses access right away.
     */
    public int expireUserSessions(String email) {
        if (email == null || email.isBlank()) {
            return 0;
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        int expiredCount = 0;

        for (Object principal : sessionRegistry.getAllPrincipals()) {
            if (principal instanceof CustomUserDetails user
                    && normalizedEmail.equals(user.getEmail())) {
                List<SessionInformation> sessions = sessionRegistry.getAllSessions(principal, false);
                for (SessionInformation session : sessions) {
                    session.expireNow();
                    expiredCount++;
                }
            }
        }
        return expiredCount;
    }
}
