package employee.managment.common;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Exposes shared view attributes to every Thymeleaf page:
 * <ul>
 *     <li>{@code brandName} / {@code brandTagline} — product branding, configurable via {@code app.brand.*}
 *     so the portal can be renamed without touching templates.</li>
 *     <li>{@code currentPath} — request path (without context path) used by the sidebar to highlight
 *     the active navigation item (Thymeleaf 3.1 no longer exposes {@code #request} to expressions).</li>
 * </ul>
 */
@ControllerAdvice(annotations = Controller.class)
public class GlobalViewModelAdvice {

    private final String brandName;
    private final String brandTagline;

    public GlobalViewModelAdvice(
            @Value("${app.brand.name:Orbit}") String brandName,
            @Value("${app.brand.tagline:Employee Lifecycle Portal}") String brandTagline) {
        this.brandName = brandName;
        this.brandTagline = brandTagline;
    }

    @ModelAttribute("brandName")
    public String brandName() {
        return brandName;
    }

    @ModelAttribute("brandTagline")
    public String brandTagline() {
        return brandTagline;
    }

    @ModelAttribute("currentPath")
    public String currentPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }
        return uri;
    }
}
