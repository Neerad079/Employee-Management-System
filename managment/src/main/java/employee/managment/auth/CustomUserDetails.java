package employee.managment.auth;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serial;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class CustomUserDetails implements UserDetails {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Long userId;
    private final String email;
    private final String passwordHash;
    private final Role role;
    private final boolean enabled;
    private final boolean mustChangePassword;
    private final Long employeeId;

    public CustomUserDetails(
            Long userId,
            String email,
            String passwordHash,
            Role role,
            boolean enabled,
            boolean mustChangePassword,
            Long employeeId) {
        this.userId = userId;
        this.email = email.toLowerCase(Locale.ROOT);
        this.passwordHash = passwordHash;
        this.role = role;
        this.enabled = enabled;
        this.mustChangePassword = mustChangePassword;
        this.employeeId = employeeId;
    }

    public static CustomUserDetails from(UserAccount user) {
        Long linkedEmployeeId = user.getEmployee() != null ? user.getEmployee().getEmployeeId() : null;
        return new CustomUserDetails(
                user.getId(),
                user.getEmail(),
                user.getPasswordHash(),
                user.getRole(),
                user.isEnabled(),
                user.isMustChangePassword(),
                linkedEmployeeId
        );
    }

    public CustomUserDetails withUpdatedPassword(String newPasswordHash) {
        return new CustomUserDetails(
                userId,
                email,
                newPasswordHash,
                role,
                enabled,
                false,
                employeeId
        );
    }

    public Long getUserId() {
        return userId;
    }

    public String getEmail() {
        return email;
    }

    public Role getRole() {
        return role;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority(role.asAuthority()));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * SessionRegistry tracks principals in a HashMap/ConcurrentHashMap.
     * Equality by normalized email ensures maximumSessions(1) and session expiration
     * reliably match the same user across logins.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CustomUserDetails other)) {
            return false;
        }
        return Objects.equals(email, other.email);
    }

    @Override
    public int hashCode() {
        return Objects.hash(email);
    }
}
