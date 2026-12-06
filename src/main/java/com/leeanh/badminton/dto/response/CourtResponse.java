package com.leeanh.badminton.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CourtResponse {
    private Long id;
    private String name;
    private String location;
    private String description;
    private String courtType;
    private String surfaceType;
    private BigDecimal pricePerHour;
    private boolean available;
    private List<String> imageUrls;
}
