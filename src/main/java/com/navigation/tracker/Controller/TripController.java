package com.navigation.tracker.Controller;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.navigation.tracker.Entity.Trip;
import com.navigation.tracker.Repository.LocationPointRepository;
import com.navigation.tracker.Repository.TripRepository;

import lombok.AllArgsConstructor;

import com.navigation.tracker.Entity.Status;

@RestController
@RequestMapping("/v1/trips")
@AllArgsConstructor
public class TripController {

    public record CreateRequest(String name) {
    }

    public record Created(UUID id, String name, String senderToken) {
    }

    public record TripView(UUID id, String name, Status status, Instant startedAt, Instant endedAt) {
    }

    public record PointView(double lat, double lng, Double speed, Instant recordedAt) {
    }

    private final TripRepository trips;
    private final LocationPointRepository points;

    @PostMapping({"", "/"})
    public Created create(@RequestBody(required = false) CreateRequest req) {
        String name = (req == null || req.name() == null || req.name().isBlank())
                ? "Untitled trip"
                : req.name().trim();
        if (name.length() > 100) {
            name = name.substring(0, 100);
        }
        Trip trip = new Trip(name);
        Trip tripCreated = trips.save(trip);
        return new Created(tripCreated.getId(), tripCreated.getName(), tripCreated.getSenderToken());
    }

    @GetMapping("/{id}")
    public TripView get(@PathVariable UUID id) {
        return view(find(id));
    }

    @GetMapping("/{id}/points")
    public List<PointView> history(@PathVariable UUID id) {
        find(id);
        return points.findByTripIdOrderByRecordedAtAsc(id).stream()
                .map(point -> new PointView(point.getLatitude(), point.getLongitude(),
                        point.getSpeed(), point.getRecordedAt()))
                .toList();
    }

    @GetMapping("/{id}/latest")
    public PointView latest(@PathVariable UUID id) {
        find(id);
        return points.findFirstByTripIdOrderByRecordedAtDesc(id)
                .map(point -> new PointView(point.getLatitude(), point.getLongitude(),
                        point.getSpeed(), point.getRecordedAt()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No location yet"));
    }

    @PostMapping("/{id}/end")
    public TripView end(@PathVariable UUID id, @RequestParam String token) {
        Trip trip = find(id);
        if (!trip.getSenderToken().equals(token)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        if (trip.getStatus() == Status.ACTIVE) {
            trip.setStatus(Status.ENDED);
            trip.setEndedAt(Instant.now());
            trips.save(trip);
        }
        return view(trip);
    }

    private Trip find(UUID id) {
        return trips.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Trip not found"));
    }

    private static TripView view(Trip trip) {
        return new TripView(trip.getId(), trip.getName(), trip.getStatus(),
                trip.getStartedAt(), trip.getEndedAt());
    }

}
