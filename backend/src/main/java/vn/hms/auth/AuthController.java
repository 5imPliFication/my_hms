package vn.hms.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import vn.hms.room.ApiExceptionHandler.ApiError;

@RestController
@RequestMapping("/api")
public class AuthController {

    static final String WRONG_PASSWORD = "Sai mật khẩu.";
    static final String PRINCIPAL = "desk";
    /** Slows down password guessing. */
    static final long FAILURE_DELAY_MS = 1000;

    public record LoginRequest(String password) {
    }

    private final byte[] passwordHash;
    private final SecurityContextRepository contexts;
    private final CookieCsrfTokenRepository csrfTokens;

    public AuthController(DeskPasswordProperties properties, SecurityContextRepository contexts,
            CookieCsrfTokenRepository csrfTokens) {
        this.passwordHash = sha256(properties.deskPassword());
        this.contexts = contexts;
        this.csrfTokens = csrfTokens;
    }

    @PostMapping("/login")
    ResponseEntity<?> login(@RequestBody(required = false) LoginRequest body, HttpServletRequest request,
            HttpServletResponse response) throws InterruptedException {
        String password = body == null || body.password() == null ? "" : body.password();
        // Hashing first makes the comparison constant-time regardless of length.
        if (!MessageDigest.isEqual(passwordHash, sha256(password))) {
            Thread.sleep(FAILURE_DELAY_MS);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiError(WRONG_PASSWORD));
        }

        // New session id against fixation, then a fresh CSRF token for the logged-in session.
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        Authentication auth = UsernamePasswordAuthenticationToken.authenticated(PRINCIPAL, null, List.of());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        csrfTokens.saveToken(csrfTokens.generateToken(request), request, response);
        return ResponseEntity.noContent().build();
    }

    /** 204 when logged in; the security chain answers 401 otherwise. */
    @GetMapping("/session")
    ResponseEntity<Void> session() {
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(Authentication auth, HttpServletRequest request, HttpServletResponse response) {
        new SecurityContextLogoutHandler().logout(request, response, auth);
        // A fresh token, not a deleted cookie: the login screen posts next without another GET.
        csrfTokens.saveToken(csrfTokens.generateToken(request), request, response);
        return ResponseEntity.noContent().build();
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
