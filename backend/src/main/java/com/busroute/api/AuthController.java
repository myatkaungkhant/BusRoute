package com.busroute.api;

import java.time.Duration;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private static final String COOKIE_NAME = "__Host-busroute_session";
    private final JdbcTemplate database;
    private final PasswordEncoder passwords;
    private final SessionTokens tokens;
    private final String dummyHash;

    AuthController(JdbcTemplate database, PasswordEncoder passwords, SessionTokens tokens) {
        this.database = database;
        this.passwords = passwords;
        this.tokens = tokens;
        dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    @PostMapping(path = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> login(@RequestBody Login request) {
        if (request.email() == null || request.email().length() > 254
                || request.password() == null || request.password().length() > 128) {
            return unauthorized("Invalid email or password.");
        }

        var account = database.query("""
                SELECT id, username, password_hash FROM accounts WHERE email = ?
                """, (row, index) -> new Credentials(
                new User(row.getObject("id", UUID.class), row.getString("username")),
                row.getString("password_hash")), AccountEmail.normalize(request.email()))
                .stream().findFirst();

        String hash = account.map(Credentials::hash).orElse(dummyHash);
        if (!passwords.matches(request.password(), hash) || account.isEmpty()) {
            return unauthorized("Invalid email or password.");
        }

        User user = account.get().user();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookie(tokens.issue(user.id()), SessionTokens.LIFETIME))
                .body(user);
    }

    @GetMapping("/me")
    public ResponseEntity<?> currentUser(@CookieValue(name = COOKIE_NAME, required = false) String token) {
        var user = tokens.verify(token).flatMap(id -> database.query(
                "SELECT id, username FROM accounts WHERE id = ?",
                (row, index) -> new User(row.getObject("id", UUID.class), row.getString("username")), id)
                .stream().findFirst());
        if (user.isEmpty()) {
            return unauthorized("Sign in to continue.");
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(user.get());
    }

    @PostMapping(path = "/logout", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO)).build();
    }

    private static String cookie(String token, Duration lifetime) {
        return ResponseCookie.from(COOKIE_NAME, token).path("/")
                .secure(true).httpOnly(true).sameSite("Lax").maxAge(lifetime).build().toString();
    }

    private static ResponseEntity<AccountController.ApiError> unauthorized(String message) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).cacheControl(CacheControl.noStore())
                .body(new AccountController.ApiError(message));
    }

    public record Login(String email, String password) {}

    public record User(UUID id, String username) {}

    private record Credentials(User user, String hash) {}
}
