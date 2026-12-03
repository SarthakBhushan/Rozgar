package com.rozgar.backend.auth.service;

import com.rozgar.backend.auth.dto.*;
import com.rozgar.backend.auth.entity.User;
import com.rozgar.backend.auth.repository.UserRepository;
import com.rozgar.backend.common.enums.Role;
import com.rozgar.backend.common.exception.BadRequestException;
import com.rozgar.backend.common.exception.ConflictException;
import com.rozgar.backend.common.exception.ResourceNotFoundException;
import com.rozgar.backend.common.exception.TooManyRequestsException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final OtpService otpService;
    private final BrevoMailService mailService;

    // ── Register
    public RegisterInitiatedResponse register(RegisterRequest request){
        if(userRepository.existsByEmail(request.email())){
            throw new BadRequestException("An account with this email already exists");
        }
        if (otpService.isOnCooldown(request.email())) {
            throw new TooManyRequestsException("Please wait a bit before requesting another code.");
        }
        String otp = otpService.generateOtp();
        PendingRegistration pending = new PendingRegistration(
                request.name(),
                request.email(),
                passwordEncoder.encode(request.password())
        );

        otpService.storePendingRegistration(request.email(), otp, pending);
        mailService.sendOtpEmail(request.email(), request.name(), otp);
        otpService.setCooldown(request.email());
        return new RegisterInitiatedResponse(request.email(), otpService.getExpiryMinutes());
    }
    // Otp verify
    public AuthResponse verifyOtp(VerifyOtpRequest request) {
        if(!otpService.verifyOtp(request.email(), request.otp())){
            throw new BadRequestException("Invalid or expired OTP");
        }

        PendingRegistration pending = otpService.getPending(request.email());
        if(pending == null)throw new BadRequestException("Your registration session has expired please register again.");

        if(userRepository.existsByEmail(request.email())){
            otpService.clear(request.email());
            throw new ConflictException("An account with this mail already exists");
        }

        User user = User.builder()
                .name(pending.name())
                .email(pending.email())
                .password(pending.passwordHash())
                .role(Role.CUSTOMER)
                .emailVerified(true)
                .build();

        userRepository.save(user);
        otpService.clear(request.email());

        String token = jwtService.generateToken(user);
        return new AuthResponse(token, user.getId(), user.getName(), user.getEmail(), user.getRole().name());
    }

    // Resend otp
    public void resendOtp(ResendOtpRequest request) {
        if (otpService.isOnCooldown(request.email())) {
            throw new TooManyRequestsException("Please wait a bit before requesting another code.");
        }

        PendingRegistration pending = otpService.getPending(request.email());
        if (pending == null) {
            throw new BadRequestException("Your registration session expired. Please register again.");
        }

        String otp = otpService.generateOtp();
        otpService.storePendingRegistration(request.email(), otp, pending);
        mailService.sendOtpEmail(pending.email(), pending.name(), otp);
        otpService.setCooldown(request.email());
    }

    // ── Login
    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email(), request.password())
        );

        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new ResourceNotFoundException("User", request.email()));

        String token = jwtService.generateToken(user);
        return new AuthResponse(token, user.getId(), user.getName(), user.getEmail(), user.getRole().name());
    }
}

