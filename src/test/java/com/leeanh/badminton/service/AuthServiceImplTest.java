package com.leeanh.badminton.service;

import com.leeanh.badminton.dto.request.LoginRequest;
import com.leeanh.badminton.dto.request.LogoutRequest;
import com.leeanh.badminton.dto.request.RefreshTokenRequest;
import com.leeanh.badminton.dto.response.LoginResponse;
import com.leeanh.badminton.entity.User;
import com.leeanh.badminton.entity.enums.Role;
import com.leeanh.badminton.exception.UnauthorizedException;
import com.leeanh.badminton.security.CustomUserDetails;
import com.leeanh.badminton.security.CustomUserDetailsService;
import com.leeanh.badminton.security.JwtUtil;
import com.leeanh.badminton.service.impl.AuthServiceImpl;
import com.leeanh.badminton.service.impl.InMemoryTokenBlacklistService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private CustomUserDetailsService userDetailsService;

    private JwtUtil jwtUtil;
    private TokenBlacklistService tokenBlacklistService;
    private AuthServiceImpl authService;
    private CustomUserDetails userDetails;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil(
                "unit-test-jwt-secret-key-with-more-than-thirty-two-bytes!",
                1_800_000L,
                604_800_000L
        );
        tokenBlacklistService = new InMemoryTokenBlacklistService();
        authService = new AuthServiceImpl(authenticationManager, jwtUtil, userDetailsService, tokenBlacklistService);

        User user = User.builder()
                .id(1L)
                .username("customer")
                .password("encoded")
                .fullName("Minh Anh")
                .email("customer@example.com")
                .role(Role.CUSTOMER)
                .enabled(true)
                .build();
        userDetails = new CustomUserDetails(user);
    }

    @Test
    void login_returnsAccessAndRefreshTokens() {
        when(authenticationManager.authenticate(any()))
                .thenReturn(new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities()));

        LoginResponse response = authService.login(new LoginRequest("customer", "Customer@123"));

        assertThat(response.getAccessToken()).isNotBlank();
        assertThat(response.getRefreshToken()).isNotBlank();
        assertThat(response.getUser().getUsername()).isEqualTo("customer");
    }

    @Test
    void logout_blacklistsAccessAndRefreshTokens() {
        String accessToken = jwtUtil.generateAccessToken(userDetails);
        String refreshToken = jwtUtil.generateRefreshToken(userDetails);

        authService.logout("Bearer " + accessToken, new LogoutRequest(refreshToken));

        assertThat(tokenBlacklistService.isBlacklisted(accessToken)).isTrue();
        assertThat(tokenBlacklistService.isBlacklisted(refreshToken)).isTrue();
    }

    @Test
    void refreshToken_withAccessToken_throwsUnauthorized() {
        String accessToken = jwtUtil.generateAccessToken(userDetails);

        assertThatThrownBy(() -> authService.refreshToken(new RefreshTokenRequest(accessToken)))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Invalid or expired refresh token");
    }

    @Test
    void refreshToken_rotatesTokenAndRejectsReplay() {
        String refreshToken = jwtUtil.generateRefreshToken(userDetails);
        when(userDetailsService.loadUserByUsername("customer")).thenReturn(userDetails);

        LoginResponse refreshed = authService.refreshToken(new RefreshTokenRequest(refreshToken));

        assertThat(refreshed.getAccessToken()).isNotBlank();
        assertThat(tokenBlacklistService.isBlacklisted(refreshToken)).isTrue();

        assertThatThrownBy(() -> authService.refreshToken(new RefreshTokenRequest(refreshToken)))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("revoked");
    }
}
