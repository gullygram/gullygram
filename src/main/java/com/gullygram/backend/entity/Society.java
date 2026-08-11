package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@Table(name = "societies")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Society {
    @Id
    private UUID id;

    private String name;
    private String fullAddress;
    private String bannerUrl;
}
