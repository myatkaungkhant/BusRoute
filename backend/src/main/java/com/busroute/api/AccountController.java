package com.busroute.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AccountController {
    private final JdbcTemplate database;
    private final PasswordEncoder passwordEncoder;

    public AccountController(JdbcTemplate database, PasswordEncoder passwordEncoder) {
        this.database = database;
        this.passwordEncoder = passwordEncoder;
    }

    @PostMapping("/api/accounts")
    public ResponseEntity<?> create(@Valid @RequestBody CreateAccount request) {
        if (!request.password().equals(request.confirmPassword())) {
            return ResponseEntity.badRequest().body(new ApiError("Passwords must match."));
        }

        UUID id = UUID.randomUUID();
        String username = request.username().strip();
        try {
            database.update("""
                    INSERT INTO accounts (id, username, username_key, email, age, sex, phone_number, password_hash)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """, id, username, username.toLowerCase(Locale.ROOT), request.email(), request.age(), request.sex(),
                    request.phone().strip(), passwordEncoder.encode(request.password()));
        } catch (DuplicateKeyException exception) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError("Username or email is already taken."));
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(new CreatedAccount(id, username));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> invalidAccount(MethodArgumentNotValidException exception) {
        var fieldError = exception.getBindingResult().getFieldError();
        String message = fieldError == null ? "Invalid account details." : fieldError.getDefaultMessage();
        return ResponseEntity.badRequest().body(new ApiError(message));
    }

    public record CreateAccount(
            @NotBlank(message = "Enter a username.")
            @Size(max = 64, message = "Username must be at most 64 characters.") String username,
            @NotBlank(message = "Enter an email address.")
            @Email(message = "Enter a valid email address.")
            @Size(max = 254, message = "Email must be at most 254 characters.") String email,
            @NotNull(message = "Enter your age.")
            @Positive(message = "Age must be a positive whole number.") Integer age,
            @NotNull(message = "Select Male or Female.")
            @Pattern(regexp = "male|female", message = "Select Male or Female.") String sex,
            @NotBlank(message = "Enter a phone number.")
            @Size(max = 32, message = "Phone number must be at most 32 characters.")
            @Pattern(regexp = "\\+?(?:[ ().-]*[0-9]){7,15}[ ().-]*",
                     message = "Enter a phone number with 7 to 15 digits.") String phone,
            @NotBlank(message = "Enter a password.")
            @Size(min = 8, max = 128, message = "Password must be 8 to 128 characters.") String password,
            @NotBlank(message = "Confirm your password.")
            @Size(max = 128, message = "Confirmation must be at most 128 characters.") String confirmPassword) {
        public CreateAccount {
            if (email != null) {
                email = AccountEmail.normalize(email);
            }
        }
    }

    public record CreatedAccount(UUID id, String username) {}

    public record ApiError(String message) {}
}
