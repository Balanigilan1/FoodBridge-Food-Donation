package com.foodbridge.controller;
import com.foodbridge.service.AuthService; 
import com.foodbridge.service.AuthService.RegisterData;
import jakarta.mail.MessagingException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    public record RegisterForm(@NotBlank String fullName, @Email @NotBlank String email,
                               @Size(min = 7) String password, Integer age,
                               @NotBlank String phone, @NotBlank String address) { 
    	
    }
    public record LoginForm(@Email @NotBlank String email, @NotBlank String password) { 
    	
    }
    public record EmailForm(@Email @NotBlank String email) { 
    	
    }
    public record VerifyEmailForm(@Email @NotBlank String email, @NotBlank @Size(min = 6, max = 6) String otp) { 
    	
    }
    public record ResetForm(@NotBlank String token, @NotBlank String password) { 
    	
    }
    public record GoogleForm(@NotBlank String credential) { 
    	
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterForm form) {
        var result = authService.register(new RegisterData(form.fullName(), form.email(), form.password(),
                form.age(), form.phone(), form.address()));
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
        
    }

    @PostMapping("/verify-email")
    public ResponseEntity<?> verifyEmail(@Valid @RequestBody VerifyEmailForm form) {
        return ResponseEntity.ok(authService.verifyEmail(form.email(), form.otp()));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginForm form) {
        return ResponseEntity.ok(authService.login(form.email(), form.password()));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@Valid @RequestBody EmailForm form) throws MessagingException {
        authService.sendPasswordReset(form.email());
        return ResponseEntity.accepted().body(Map.of("message", "Password reset link sent to your registered email address."));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@Valid @RequestBody ResetForm form) {
        authService.resetPassword(form.token(), form.password());
        return ResponseEntity.ok(Map.of("message", "Password updated. You can now sign in."));
    }

    @PostMapping("/google")
    public ResponseEntity<?> googleLogin(@Valid @RequestBody GoogleForm form) {
        return ResponseEntity.ok(authService.googleLogin(form.credential()));
    }
}