package com.rozgar.backend.auth.controller;


import com.rozgar.backend.auth.dto.*;
import com.rozgar.backend.auth.service.AuthService;
import com.rozgar.backend.common.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<RegisterInitiatedResponse>> register(
            @RequestBody @Valid RegisterRequest request){
        RegisterInitiatedResponse response = authService.register(request);
        return ResponseEntity
                .ok(ApiResponse.success("OTP sent to your email. Verify to complete registration.", response));
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<ApiResponse<AuthResponse>> verifyOtp(
            @RequestBody @Valid VerifyOtpRequest request){
        AuthResponse response = authService.verifyOtp(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Email verified. Registration complete!", response));
    }

    @PostMapping("/resend-otp")
    public ResponseEntity<ApiResponse<Void>> resendOtp(
            @RequestBody @Valid ResendOtpRequest request){
        authService.resendOtp(request);
        return ResponseEntity.ok(ApiResponse.success("A new OTP has been sent to your email."));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @RequestBody @Valid LoginRequest request) {
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok(ApiResponse.success("Login successful", response));
    }

}
