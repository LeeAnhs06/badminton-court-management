package com.leeanh.badminton.service.impl;

import com.leeanh.badminton.dto.request.LoginRequest;
import com.leeanh.badminton.dto.request.LogoutRequest;
import com.leeanh.badminton.dto.request.RefreshTokenRequest;
import com.leeanh.badminton.dto.response.LoginResponse;
import com.leeanh.badminton.dto.response.UserResponse;
import com.leeanh.badminton.entity.User;
import com.leeanh.badminton.exception.BadRequestException;
import com.leeanh.badminton.exception.UnauthorizedException;
import com.leeanh.badminton.security.CustomUserDetails;
import com.leeanh.badminton.security.CustomUserDetailsService;
import com.leeanh.badminton.security.JwtUtil;
import com.leeanh.badminton.service.AuthService;
import com.leeanh.badminton.service.TokenBlacklistService;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;
    private final CustomUserDetailsService userDetailsService;
    private final TokenBlacklistService tokenBlacklistService;

    @Override
    public LoginResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword())
        );

        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        return buildLoginResponse(userDetails);
    }

    @Override
    public void logout(String authorizationHeader, LogoutRequest logoutRequest) {
        String accessToken = extractBearerToken(authorizationHeader);
        if (accessToken == null) {
            throw new BadRequestException("Authorization Bearer token is required");
        }

        Claims accessClaims = jwtUtil.parseToken(accessToken);
        if (accessClaims == null || !jwtUtil.isAccessToken(accessClaims)) {
            throw new BadRequestException("Invalid or expired access token");
        }

        blacklistTokenIfActive(accessToken, accessClaims);

        if (logoutRequest != null && logoutRequest.getRefreshToken() != null && !logoutRequest.getRefreshToken().isBlank()) {
            Claims refreshClaims = jwtUtil.parseToken(logoutRequest.getRefreshToken());
            if (refreshClaims != null && jwtUtil.isRefreshToken(refreshClaims)) {
                blacklistTokenIfActive(logoutRequest.getRefreshToken(), refreshClaims);
            }
        }
    }

    @Override
    public LoginResponse refreshToken(RefreshTokenRequest request) {
        String refreshToken = request.getRefreshToken();
        Claims claims = jwtUtil.parseToken(refreshToken);

        if (claims == null || !jwtUtil.isRefreshToken(claims)) {
            throw new UnauthorizedException("Invalid or expired refresh token");
        }

        if (tokenBlacklistService.isBlacklisted(refreshToken)) {
            throw new UnauthorizedException("Refresh token has been revoked");
        }

        String username = claims.getSubject();
        CustomUserDetails userDetails = (CustomUserDetails) userDetailsService.loadUserByUsername(username);
        if (!userDetails.isEnabled()) {
            throw new UnauthorizedException("User account is disabled");
        }

        blacklistTokenIfActive(refreshToken, claims);
        return buildLoginResponse(userDetails);
    }

    private LoginResponse buildLoginResponse(CustomUserDetails userDetails) {
        String accessToken = jwtUtil.generateAccessToken(userDetails);
        String refreshToken = jwtUtil.generateRefreshToken(userDetails);
        User user = userDetails.getUser();

        return LoginResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresInMs(jwtUtil.getAccessExpirationMs())
                .user(UserResponse.builder()
                        .id(user.getId())
                        .username(user.getUsername())
                        .fullName(user.getFullName())
                        .email(user.getEmail())
                        .phoneNumber(user.getPhoneNumber())
                        .role(user.getRole().name())
                        .enabled(user.isEnabled())
                        .createdAt(user.getCreatedAt())
                        .build())
                .build();
    }

    private void blacklistTokenIfActive(String token, Claims claims) {
        long remainingMs = claims.getExpiration().getTime() - System.currentTimeMillis();
        if (remainingMs > 0 && !tokenBlacklistService.isBlacklisted(token)) {
            tokenBlacklistService.blacklist(token, remainingMs);
        }
    }

    private String extractBearerToken(String authorizationHeader) {
        if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
            return authorizationHeader.substring(7).trim();
        }
        return null;
    }
}
