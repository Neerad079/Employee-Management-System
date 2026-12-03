package employee.managment.auth;

import employee.managment.auth.dto.ChangePasswordForm;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthPageController {

    private final PasswordService passwordService;
    private final CurrentUserService currentUserService;
    private final SecurityContextRepository securityContextRepository;

    public AuthPageController(
            PasswordService passwordService,
            CurrentUserService currentUserService,
            SecurityContextRepository securityContextRepository) {
        this.passwordService = passwordService;
        this.currentUserService = currentUserService;
        this.securityContextRepository = securityContextRepository;
    }

    @GetMapping("/login")
    public String loginPage(Authentication authentication) {
        if (authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            return "redirect:/dashboard";
        }
        return "auth/login";
    }

    @GetMapping("/dashboard")
    public String dashboardRedirect(Authentication authentication) {
        boolean isHr = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(Role.HR.asAuthority()::equals);

        if (isHr) {
            return "redirect:/ui/hr/dashboard";
        }
        return "redirect:/ui/me/dashboard";
    }

    @GetMapping("/change-password")
    public String showChangePasswordPage(Model model) {
        model.addAttribute("passwordForm", new ChangePasswordForm());
        addMustChangeFlag(model);
        return "auth/change-password";
    }

    @PostMapping("/change-password")
    public String handleChangePassword(
            @Valid @ModelAttribute("passwordForm") ChangePasswordForm form,
            BindingResult result,
            Model model,
            HttpServletRequest request,
            HttpServletResponse response,
            RedirectAttributes redirectAttributes) {

        if (!result.hasFieldErrors("newPassword")
                && !result.hasFieldErrors("confirmPassword")
                && !form.getNewPassword().equals(form.getConfirmPassword())) {
            result.rejectValue("confirmPassword", "mismatch", "New password and confirmation do not match");
        }

        if (result.hasErrors()) {
            addMustChangeFlag(model);
            return "auth/change-password";
        }

        try {
            Long currentUserId = currentUserService.getCurrentUserId();
            CustomUserDetails refreshedUser = passwordService.changePassword(
                    currentUserId,
                    form.getCurrentPassword(),
                    form.getNewPassword()
            );

            // Persist updated principal (mustChangePassword = false) into the active HTTP session
            Authentication currentAuth = SecurityContextHolder.getContext().getAuthentication();
            UsernamePasswordAuthenticationToken updatedAuth = new UsernamePasswordAuthenticationToken(
                    refreshedUser,
                    refreshedUser.getPassword(),
                    refreshedUser.getAuthorities()
            );
            updatedAuth.setDetails(currentAuth != null ? currentAuth.getDetails() : null);

            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(updatedAuth);
            SecurityContextHolder.setContext(context);
            securityContextRepository.saveContext(context, request, response);
        } catch (IllegalArgumentException ex) {
            result.rejectValue("currentPassword", "invalid", ex.getMessage());
            addMustChangeFlag(model);
            return "auth/change-password";
        }

        redirectAttributes.addFlashAttribute("successMessage", "Password updated successfully.");
        return "redirect:/dashboard";
    }

    @RequestMapping("/access-denied")
    public String accessDeniedPage(Model model) {
        model.addAttribute("statusCode", 403);
        model.addAttribute("errorTitle", "No access");
        model.addAttribute("errorMessage", "Your account doesn't have permission for this page.");
        return "error/error";
    }

    private void addMustChangeFlag(Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean mustChange = auth != null
                && auth.getPrincipal() instanceof CustomUserDetails user
                && user.isMustChangePassword();
        model.addAttribute("mustChangePassword", mustChange);
    }
}
