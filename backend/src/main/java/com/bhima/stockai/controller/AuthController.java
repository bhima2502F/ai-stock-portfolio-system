package com.bhima.stockai.controller;

import com.bhima.stockai.dto.Dtos.AuthResponse;
import com.bhima.stockai.dto.Dtos.LoginRequest;
import com.bhima.stockai.dto.Dtos.MessageResponse;
import com.bhima.stockai.dto.Dtos.RegisterRequest;
import com.bhima.stockai.dto.Dtos.ResetPasswordRequest;
import com.bhima.stockai.dto.Dtos.SendOtpRequest;
import com.bhima.stockai.dto.Dtos.SendOtpResponse;
import com.bhima.stockai.dto.Dtos.UserProfileDto;
import com.bhima.stockai.model.Portfolio;
import com.bhima.stockai.model.UserAccount;
import com.bhima.stockai.repository.PortfolioRepository;
import com.bhima.stockai.repository.UserAccountRepository;
import com.bhima.stockai.security.AuthInterceptor;
import com.bhima.stockai.security.JwtService;
import com.bhima.stockai.security.PasswordUtil;
import com.bhima.stockai.service.OtpService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.Locale;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserAccountRepository userRepo;
    private final PortfolioRepository portfolioRepo;
    private final JwtService jwtService;
    private final OtpService otpService;

    public AuthController(
        UserAccountRepository userRepo,
        PortfolioRepository portfolioRepo,
        JwtService jwtService,
        OtpService otpService
    ) {
        this.userRepo = userRepo;
        this.portfolioRepo = portfolioRepo;
        this.jwtService = jwtService;
        this.otpService = otpService;
    }

    @PostMapping("/send-otp")
    public SendOtpResponse sendOtp(@Valid @RequestBody SendOtpRequest req) {
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        if (userRepo.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("An account with this email already exists");
        }
        String code = otpService.issueOtp(email);
        return new SendOtpResponse("4-digit OTP sent to " + email, otpService.getTtlSeconds(), code);
    }

    @PostMapping("/register")
    @Transactional
    public AuthResponse register(@Valid @RequestBody RegisterRequest req) {
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        if (userRepo.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("An account with this email already exists");
        }
        otpService.verifyAndConsume(email, req.otp());
        String risk = req.riskTolerance() != null && !req.riskTolerance().isBlank()
            ? req.riskTolerance().toUpperCase(Locale.ROOT)
            : "MODERATE";

        UserAccount user = new UserAccount();
        user.setFullName(req.fullName().trim());
        user.setEmail(email);
        user.setPasswordHash(PasswordUtil.hash(req.password()));
        user.setRiskTolerance(risk);
        user.setCashBalance(new BigDecimal("25000.00"));
        UserAccount savedUser = userRepo.save(user);

        Portfolio defaultPortfolio = new Portfolio();
        defaultPortfolio.setUser(savedUser);
        defaultPortfolio.setName("Primary AI Portfolio");
        defaultPortfolio.setDescription("Default equity & AI-recommended growth portfolio");
        defaultPortfolio.setTargetRisk(risk);
        portfolioRepo.save(defaultPortfolio);

        String token = jwtService.generateToken(savedUser.getId(), savedUser.getEmail());
        return new AuthResponse(token, toDto(savedUser));
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        UserAccount user = userRepo.findByEmailIgnoreCase(req.email().trim())
            .orElseThrow(() -> new IllegalArgumentException("Invalid email or password"));
        if (!PasswordUtil.matches(req.password(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Invalid email or password");
        }
        String token = jwtService.generateToken(user.getId(), user.getEmail());
        return new AuthResponse(token, toDto(user));
    }

    @PostMapping("/forgot-password/send-otp")
    public SendOtpResponse sendResetOtp(@Valid @RequestBody SendOtpRequest req) {
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        if (!userRepo.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("No account found with this email");
        }
        String code = otpService.issueOtp("RESET", email);
        return new SendOtpResponse("4-digit reset OTP sent to " + email, otpService.getTtlSeconds(), code);
    }

    @PostMapping("/forgot-password/reset")
    @Transactional
    public MessageResponse resetPassword(@Valid @RequestBody ResetPasswordRequest req) {
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        UserAccount user = userRepo.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new IllegalArgumentException("No account found with this email"));
        otpService.verifyAndConsume("RESET", email, req.otp());
        user.setPasswordHash(PasswordUtil.hash(req.newPassword()));
        userRepo.save(user);
        return new MessageResponse("Password reset successful! Please sign in with your new password.");
    }

    @GetMapping("/me")
    public UserProfileDto me(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.USER_ID_ATTR);
        UserAccount user = userRepo.findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("User not found"));
        return toDto(user);
    }

    private static UserProfileDto toDto(UserAccount user) {
        return new UserProfileDto(
            user.getId(),
            user.getFullName(),
            user.getEmail(),
            user.getRiskTolerance(),
            user.getCashBalance()
        );
    }
}
