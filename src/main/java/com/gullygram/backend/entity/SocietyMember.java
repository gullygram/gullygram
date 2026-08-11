package com.gullygram.backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@Table(name = "society_members")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SocietyMember {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "society_sport_id")
    private SocietySport societySport;

    @Enumerated(EnumType.STRING)
    private Status status = Status.ACTIVE;

    private Integer age;

    public enum Status {
        ACTIVE, INACTIVE, TRIAL
    }

    public User getUser() {
        return user;
    }

    public SocietySport getSocietySport() {
        return societySport;
    }

    public Status getStatus() {
        return status;
    }

    public Integer getAge() {
        return age;
    }
}
