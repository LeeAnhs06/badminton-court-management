package com.leeanh.badminton.dto.request;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BookingActionRequest {

    @Size(max = 300, message = "Reason must not exceed 300 characters")
    private String reason;
}
