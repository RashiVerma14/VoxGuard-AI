package com.voxguard.security;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final VoxGuardUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthController(VoxGuardUserRepository userRepository,
                          PasswordEncoder passwordEncoder,
                          JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthDtos.LoginResponse> login(@Valid @RequestBody AuthDtos.LoginRequest request) {
        VoxGuardUser user = userRepository.findByUsername(request.username().trim())
                .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));

        if (!user.isEnabled() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid credentials");
        }

        String token = jwtService.generateToken(user.getUsername(), user.getRole(), user.getDisplayName());
        return ResponseEntity.ok(new AuthDtos.LoginResponse(
                token,
                "Bearer",
                jwtService.getExpirationMs(),
                new AuthDtos.UserProfile(user.getUsername(), user.getDisplayName(), user.getRole())
        ));
    }

    @GetMapping("/me")
    public ResponseEntity<AuthDtos.UserProfile> me(Authentication authentication) {
        if (authentication == null) {
            throw new BadCredentialsException("Not authenticated");
        }
        VoxGuardUser user = userRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new BadCredentialsException("User not found"));
        return ResponseEntity.ok(new AuthDtos.UserProfile(user.getUsername(), user.getDisplayName(), user.getRole()));
    }
}
