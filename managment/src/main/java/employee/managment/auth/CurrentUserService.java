package employee.managment.auth;

import employee.managment.common.exception.InvalidStateException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class CurrentUserService {

    public CustomUserDetails getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof CustomUserDetails userDetails)) {
            throw new AccessDeniedException("Authenticated user account is required");
        }
        return userDetails;
    }

    public Long getCurrentUserId() {
        return getCurrentUser().getUserId();
    }

    public Long getCurrentEmployeeId() {
        Long employeeId = getCurrentUser().getEmployeeId();
        if (employeeId == null) {
            throw new InvalidStateException("Current user account is not linked to an employee profile");
        }
        return employeeId;
    }
}
