package com.navigation.tracker.Entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "location_points", indexes = @Index(name = "idx_points_trip_time", columnList = "trip_id, recorded_at"))
@Setter
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class LocationPoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "trip_id", nullable = false)
    private UUID tripId;

    private double latitude;

    private double longitude;

    @Column(name = "speed", nullable = true)
    private Double speed;

    @Column(name = "recorded_at", nullable = false, updatable = false)
    private Instant recordedAt;

    public LocationPoint(UUID tripId, double latitude, double longitude, Double speed, Instant recordedAt) {
        this.tripId = tripId;
        this.latitude = latitude;
        this.longitude = longitude;
        this.speed = speed;
        this.recordedAt = recordedAt;
    }

}
