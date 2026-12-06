package com.navigation.tracker.Repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.navigation.tracker.Entity.Trip;

public interface TripRepository extends JpaRepository<Trip, UUID> {

}
