package com.leeanh.badminton.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.leeanh.badminton.dto.request.BookingRequest;
import com.leeanh.badminton.dto.request.LoginRequest;
import com.leeanh.badminton.dto.request.PaymentRequest;
import com.leeanh.badminton.dto.request.RegisterRequest;
import com.leeanh.badminton.entity.enums.PaymentMethod;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BookingFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullBookingLifecycle_andRbacEnforcement() throws Exception {
        // 1. Register a new customer
        RegisterRequest registerRequest = RegisterRequest.builder()
                .username("player_it")
                .password("Player@123")
                .fullName("Integration Player")
                .email("player_it@example.com")
                .phoneNumber("0912345678")
                .build();

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.username").value("player_it"));

        // 2. Login as customer
        String customerToken = loginAndGetAccessToken("player_it", "Player@123");

        // 3. Public court search & availability check
        mockMvc.perform(get("/api/v1/courts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isNotEmpty());

        // 4. Create booking on Court 1, Slot 1, 5 days ahead
        LocalDate bookingDate = LocalDate.now().plusDays(5);
        BookingRequest bookingRequest = BookingRequest.builder()
                .courtId(1L)
                .bookingDate(bookingDate)
                .timeSlotId(1L)
                .notes("Integration test booking")
                .build();

        MvcResult createResult = mockMvc.perform(post("/api/v1/customer/bookings")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bookingRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn();

        Long bookingId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 5. Duplicate booking attempt must return 409 Conflict
        mockMvc.perform(post("/api/v1/customer/bookings")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bookingRequest)))
                .andExpect(status().isConflict());

        // 6. Customer is forbidden from manager approval endpoint
        mockMvc.perform(put("/api/v1/manager/bookings/{id}/approve", bookingId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        // 7. Manager approves the booking
        String managerToken = loginAndGetAccessToken("manager", "Manager@123");
        mockMvc.perform(put("/api/v1/manager/bookings/{id}/approve", bookingId)
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));

        // 8. Customer pays for the booking
        mockMvc.perform(post("/api/v1/customer/bookings/{id}/pay", bookingId)
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PaymentRequest(PaymentMethod.VNPAY))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("PAID"));

        // 9. Logout revokes token -> subsequent request gets 401
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/customer/bookings/my-bookings")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isUnauthorized());
    }

    private String loginAndGetAccessToken(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(username, password))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path("accessToken").asText();
    }
}
