package com.leeanh.badminton.service;

import com.leeanh.badminton.dto.request.LoginRequest;
import com.leeanh.badminton.dto.request.LogoutRequest;
import com.leeanh.badminton.dto.request.RefreshTokenRequest;
import com.leeanh.badminton.dto.response.LoginResponse;

public interface AuthService {
    LoginResponse login(LoginRequest request);

    void logout(String authorizationHeader, LogoutRequest logoutRequest);

    LoginResponse refreshToken(RefreshTokenRequest request);
}
