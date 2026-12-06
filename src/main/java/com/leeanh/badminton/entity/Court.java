package com.leeanh.badminton.entity;

import com.leeanh.badminton.entity.enums.CourtType;
import com.leeanh.badminton.entity.enums.SurfaceType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "courts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Court extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 255)
    private String location;

    @Column(length = 500)
    private String description;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "court_type", nullable = false, length = 20)
    private CourtType courtType = CourtType.STANDARD;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "surface_type", nullable = false, length = 30)
    private SurfaceType surfaceType = SurfaceType.SYNTHETIC_MAT;

    @Column(name = "price_per_hour", nullable = false, precision = 12, scale = 2)
    private BigDecimal pricePerHour;

    @Builder.Default
    @Column(name = "is_available", nullable = false)
    private boolean available = true;

    @Builder.Default
    @OneToMany(mappedBy = "court", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CourtImage> images = new ArrayList<>();
}
