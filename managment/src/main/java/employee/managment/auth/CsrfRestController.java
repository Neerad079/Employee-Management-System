package employee.managment.auth;

import employee.managment.auth.dto.CsrfTokenResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Helper endpoint for REST clients (e.g., Postman) to obtain a valid CSRF token
 * when testing mutating /api/** endpoints with session cookies or HTTP Basic.
 */
@RestController
@RequestMapping("/api/csrf")
public class CsrfRestController {

    @GetMapping
    public ResponseEntity<CsrfTokenResponse> getCsrfToken(CsrfToken csrfToken) {
        return ResponseEntity.ok(new CsrfTokenResponse(
                csrfToken.getHeaderName(),
                csrfToken.getParameterName(),
                csrfToken.getToken()
        ));
    }
}
