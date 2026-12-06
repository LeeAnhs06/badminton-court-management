package com.leeanh.badminton.controller;

import com.leeanh.badminton.dto.request.ChangePasswordRequest;
import com.leeanh.badminton.dto.request.UserUpdateRequest;
import com.leeanh.badminton.dto.response.ApiResponse;
import com.leeanh.badminton.dto.response.UserResponse;
import com.leeanh.badminton.security.CustomUserDetails;
import com.leeanh.badminton.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/customer/profile")
@RequiredArgsConstructor
@Tag(name = "Customer Profile", description = "Manage authenticated user profile and password")
public class CustomerController {

    private final UserService userService;

    @Operation(summary = "Get current authenticated user's profile")
    @GetMapping
    public ResponseEntity<ApiResponse<UserResponse>> getProfile(@AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(ApiResponse.ok("Profile retrieved successfully", userService.getUserById(principal.getId())));
    }

    @Operation(summary = "Update current authenticated user's profile")
    @PutMapping
    public ResponseEntity<ApiResponse<UserResponse>> updateProfile(
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody UserUpdateRequest request
    ) {
        UserResponse updated = userService.updateUser(principal.getId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Profile updated successfully", updated));
    }

    @Operation(summary = "Change current authenticated user's password")
    @PutMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        userService.changePassword(principal.getId(), request);
        return ResponseEntity.ok(ApiResponse.ok("Password changed successfully"));
    }
}
