package com.leeanh.badminton.service;

import com.leeanh.badminton.dto.request.*;
import com.leeanh.badminton.dto.response.PageResponse;
import com.leeanh.badminton.dto.response.UserResponse;
import com.leeanh.badminton.entity.enums.Role;

public interface UserService {
    UserResponse register(RegisterRequest request);

    UserResponse getUserById(Long id);

    PageResponse<UserResponse> getAllUsers(int page, int size);

    PageResponse<UserResponse> searchUsers(String keyword, int page, int size);

    UserResponse updateUser(Long id, UserUpdateRequest request);

    UserResponse updateUserRole(Long id, Role role);

    UserResponse updateUserStatus(Long id, boolean enabled);

    void deleteUser(Long id);

    void changePassword(Long userId, ChangePasswordRequest request);

    void forgotPassword(ForgotPasswordRequest request);

    void resetPassword(ResetPasswordRequest request);
}
