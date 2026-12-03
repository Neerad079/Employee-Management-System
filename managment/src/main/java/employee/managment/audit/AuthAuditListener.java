package employee.managment.audit;

import employee.managment.auth.CustomUserDetails;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.InteractiveAuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Records interactive login successes (form login) and authentication failures in audit_log.
 * Uses InteractiveAuthenticationSuccessEvent so stateless HTTP Basic API calls do not clutter login logs.
 */
@Component
public class AuthAuditListener {

    private final AuditService auditService;

    public AuthAuditListener(AuditService auditService) {
        this.auditService = auditService;
    }

    @EventListener
    public void onInteractiveLoginSuccess(InteractiveAuthenticationSuccessEvent event) {
        Authentication auth = event.getAuthentication();
        if (auth == null) {
            return;
        }

        Long userId = null;
        String email = auth.getName();
        if (auth.getPrincipal() instanceof CustomUserDetails customUser) {
            userId = customUser.getUserId();
            email = customUser.getEmail();
        }

        auditService.recordWithActor(
                userId,
                normalizeEmail(email),
                AuditAction.LOGIN_SUCCESS,
                "USER_ACCOUNT",
                userId,
                "Interactive session login succeeded"
        );
    }

    @EventListener
    public void onLoginFailure(AbstractAuthenticationFailureEvent event) {
        Authentication auth = event.getAuthentication();
        String attemptedEmail = (auth != null && auth.getPrincipal() != null)
                ? String.valueOf(auth.getPrincipal())
                : "UNKNOWN";
        String reason = event.getException() != null
                ? event.getException().getMessage()
                : "Authentication failed";

        auditService.recordWithActor(
                null,
                normalizeEmail(attemptedEmail),
                AuditAction.LOGIN_FAILURE,
                "USER_ACCOUNT",
                null,
                "Authentication failed: " + reason
        );
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            return "UNKNOWN";
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
