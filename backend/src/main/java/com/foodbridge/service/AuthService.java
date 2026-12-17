package com.foodbridge.service;

import com.foodbridge.model.PasswordResetToken; 
import com.foodbridge.model.RegistrationOtp;
import com.foodbridge.model.Role;
import com.foodbridge.model.User;
import com.foodbridge.repo.PasswordResetTokenRepository;
import com.foodbridge.repo.RegistrationOtpRepository;
import com.foodbridge.repo.UserRepository;
import com.foodbridge.security.JwtService;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import javax.management.RuntimeErrorException;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final PasswordResetTokenRepository resetTokens;
    private final RegistrationOtpRepository otpRepository;
    
    private final JavaMailSender mailSender;
    
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.frontend-url}")
    private String frontendUrl;

    @Value("${spring.mail.host:}")
    private String mailHost;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${app.mail.from:no-reply@foodbridge.local}")
    private String mailFrom;

    @Value("${app.google.client-id:}")
    private String googleClientId;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder,
                       JwtService jwtService, PasswordResetTokenRepository resetTokens,
                       RegistrationOtpRepository otpRepository, JavaMailSender mailSender) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.resetTokens = resetTokens;
        this.otpRepository = otpRepository;
        this.mailSender = mailSender;
    }

    @Transactional
    public Map<String, String> register(RegisterData data) {
        ensureMailConfigured();
        String email = normalizeEmail(data.email());
        User user=users.findByEmail(data.email).orElse(null);
        if (users.existsByEmail(email) && user.isEmailVerified() ) {
        	throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
        }
        if (data.password() == null || data.password().length() <= 6) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must contain more than 6 characters");
        }
        if (data.phone() == null || !data.phone().matches("\\d{10}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Phone number must contain exactly 10 digits");
        }
        if (data.age() == null || data.age() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid age"); 
             }
        if (!users.existsByEmail(email)) {	
        	 user = new User(data.fullName().trim(),email,data.password(),data.age(),data.phone());
        	 }
        user.setFullName(data.fullName().trim());
        user.setEmail(data.email());
        user.setPassword(passwordEncoder.encode( data.password()));
        user.setAge(data.age());
        user.setPhone(data.phone());
        user.setAddress(data.address().trim());
        user.setRole(Role.BOTH);
        user.setEmailVerified(false);
        user.setAccountStatus("PENDING_VERIFICATION");
       
        String otp = String.format("%06d", secureRandom.nextInt(1_000_000));
        user=users.save(user);
        RegistrationOtp regiOtp = otpRepository.findByEmail(email);
        if (regiOtp == null) {
			regiOtp=new RegistrationOtp(email,user, otp, LocalDateTime.now());
        }
        regiOtp.setEmail(email);
        regiOtp.setOtpHash(otp);
        regiOtp.setExpiresAt(LocalDateTime.now());
        otpRepository.save(regiOtp);
        
        sendEmail(user.getEmail(), "Verify your FoodBridge email", "Your FoodBridge verification code is " + otp + ". It expires in 5 minutes.");
        return Map.of("message", "Successfully Registration received. Check your email for the six-digit verification code.");
    }

    @Transactional
    public Map<String, String> verifyEmail(String emailValue, String otp) {
        String email = normalizeEmail(emailValue);
        User user = users.findByEmail(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Email is not registered"));
        if (user.isEmailVerified()) {
            return Map.of("message", "Email is already verified. Please log in.");
        }
        RegistrationOtp savedOtp = otpRepository.findFirstByUserIdAndUsedFalseOrderByIdDesc(user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Verification code was not found. Please register again."));
       
        if (Duration.between(savedOtp.getExpiresAt(), LocalDateTime.now()).toMinutes() >5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "OTP has expired. Please register again to receive a new code.");
        }
        
        if (savedOtp.getAttempts() >= 5) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many incorrect attempts. Please register again.");
        }
        if (!savedOtp.getOtpHash().equals(otp)) {
            savedOtp.setAttempts(savedOtp.getAttempts() + 1);
            otpRepository.save(savedOtp);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Incorrect OTP. Please check the code and try again.");
        } 
        savedOtp.setUsed(true);
        user.setEmailVerified(true);
        user.setAccountStatus("ACTIVE");
        users.save(user);
        otpRepository.save(savedOtp);
        return Map.of("message", "Email verified successfully. Please log in.");
    }

    public Map<String, Object> login(String emailValue, String password) {
        String email = normalizeEmail(emailValue);
        User user = users.findByEmail(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Email is not registered"));
        if (!user.isEmailVerified() || (!"ACTIVE".equals(user.getAccountStatus())
                && !"DEACTIVATION_PENDING".equals(user.getAccountStatus()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This account is not available for login. Please verify your email.");
        }
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid password");
        }
        return createPayload(user);
    }

    @Transactional
    public void sendPasswordReset(String emailValue) throws MessagingException {
        ensureMailConfigured();
        String email = normalizeEmail(emailValue);
       RegistrationOtp regOtp = otpRepository.findByEmail(email);
       
        if ( otpRepository.findByEmail(email) == null  ||!regOtp.isUsed() ) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "This account is not exists");
		}
        User user = users.findByEmail(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Email is not registered"));
        resetTokens.deleteByUserId(user.getId());
        String rawToken = UUID.randomUUID() + "-" + UUID.randomUUID();
        PasswordResetToken savedToken = new PasswordResetToken(hashToken(rawToken), user, LocalDateTime.now().plusMinutes(15));
        resetTokens.save(savedToken);
        String link = frontendUrl + "/reset-password?token=" + rawToken;
        MimeMessage message= mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message , true);
        
        helper.setFrom(mailFrom);
        helper.setTo(email);
        helper.setSubject("FoodBridge password reset");
        String htmlContent="<p>Hello,</p>"
				+"<p>You requested to reset your password. Click the link below to set a new password:</p>"
				+"<p><a href=\""+link+"\">Reset My Password</a></p>"
				+"<br><p>This link will expire in 15 mintues.</p>";
        helper.setText(htmlContent, true);
        
        mailSender.send(message);
    }

    @Transactional
    public void resetPassword(String rawToken, String password) {
        if (password == null || password.length() <= 6) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must contain more than 6 characters");
        }
        PasswordResetToken token = resetTokens.findByToken(hashToken(rawToken)).orElse(null);
        if (token == null || token.isUsed() || token.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reset link is invalid, expired or already used");
        }
        token.getUser().setPassword(passwordEncoder.encode(password));
        users.save(token.getUser());
        token.setUsed(true);
        resetTokens.save(token);
    }

    public Map<String, Object> googleLogin(String credential) {
        if (googleClientId == null || googleClientId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Google sign-in is not configured on the server");
        }
        try {
            GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance())
                    .setAudience(Collections.singletonList(googleClientId)).build();
            GoogleIdToken idToken = verifier.verify(credential);
            if (idToken == null) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Google credential could not be verified");
            }
            GoogleIdToken.Payload payload = idToken.getPayload();
            String email = normalizeEmail(payload.getEmail());
            if (!Boolean.TRUE.equals(payload.getEmailVerified())) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Google email is not verified");
            }
            User user = users.findByEmail(email).orElseGet(() -> {
                User newUser = null;
                newUser.setEmail(email);
                newUser.setFullName((String) payload.get("name"));
                newUser.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
                newUser.setRole(Role.BOTH);
                newUser.setEmailVerified(true);
                newUser.setAccountStatus("ACTIVE");
                return users.save(newUser);
            });
            if (!user.isEmailVerified()) {
                user.setEmailVerified(true);
                user.setAccountStatus("ACTIVE");
                users.save(user);
            }
            return createPayload(user);
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Google sign-in could not be verified");
        }
    }

    private void ensureMailConfigured() {
        if (mailHost == null || mailHost.isBlank() || mailUsername == null || mailUsername.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Email delivery is not configured. Set the SMTP environment variables first.");
        }
    }

    private void sendEmail(String to, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);
        mailSender.send(message);
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }

    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not secure the reset token", exception);
        }
    }

    private Map<String, Object> createPayload(User user) {
        return Map.of("token", jwtService.generate(user.getEmail()), "user", Map.of(
                "id", user.getId(),
                "fullName", user.getFullName(),
                "email", user.getEmail(),
                "role", "BOTH",
                "age", user.getAge() == null ? 0 : user.getAge(),
                "phone", user.getPhone() == null ? "" : user.getPhone(),
                "address", user.getAddress() == null ? "" : user.getAddress()
        ));
    }

    public record RegisterData(String fullName, String email, String password,
                               Integer age, String phone, String address) { }
}
