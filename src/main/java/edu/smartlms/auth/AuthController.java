package edu.smartlms.auth;

import edu.smartlms.security.JwtService;
import edu.smartlms.user.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.security.authentication.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwt;

    public AuthController(UserRepository users, PasswordEncoder encoder,
                          AuthenticationManager authenticationManager, JwtService jwt) {
        this.users = users; this.encoder = encoder;
        this.authenticationManager = authenticationManager; this.jwt = jwt;
    }

    public record RegisterRequest(@NotBlank String fullName, @Email @NotBlank String email,
                                  @Size(min=8) String password, Role role) {}
    public record LoginRequest(@Email @NotBlank String email, @NotBlank String password) {}

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request) {
        if (users.existsByEmail(request.email().toLowerCase())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "Email is already registered"));
        }
        // Public registration is restricted to students. Staff accounts must be provisioned by an administrator.
        Role role = Role.STUDENT;
        AppUser user = users.save(new AppUser(request.fullName().trim(),
                request.email().toLowerCase().trim(), encoder.encode(request.password()), role));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "token", jwt.generate(user), "id", user.getId(), "name", user.getFullName(),
                "email", user.getEmail(), "role", user.getRole().name()));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email().toLowerCase(), request.password()));
        AppUser user = users.findByEmail(request.email().toLowerCase()).orElseThrow();
        return ResponseEntity.ok(Map.of("token", jwt.generate(user), "id", user.getId(),
                "name", user.getFullName(), "email", user.getEmail(), "role", user.getRole().name()));
    }
}
