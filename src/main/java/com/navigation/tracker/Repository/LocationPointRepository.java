package com.navigation.tracker.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import com.navigation.tracker.Entity.LocationPoint;

public interface LocationPointRepository extends JpaRepository<LocationPoint, Long> {

    List<LocationPoint> findByTripIdOrderByRecordedAtAsc(UUID tripId);

    Optional<LocationPoint> findFirstByTripIdOrderByRecordedAtDesc(UUID tripId);

}