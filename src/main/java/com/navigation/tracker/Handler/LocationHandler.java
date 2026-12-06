package com.navigation.tracker.Handler;

import com.navigation.tracker.Entity.LocationPoint;
import com.navigation.tracker.Entity.Status;
import com.navigation.tracker.Entity.Trip;
import com.navigation.tracker.Repository.LocationPointRepository;
import com.navigation.tracker.Repository.TripRepository;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * One "room" per trip. A connection with a valid sender token may publish
 * locations;
 * everyone else who knows the trip id can only watch.
 */
@Component
public class LocationHandler extends TextWebSocketHandler {

    private static final long SAVE_EVERY_MS = 2000;

    private final ObjectMapper mapper;
    private final TripRepository trips;
    private final LocationPointRepository points;

    private final Map<UUID, Set<WebSocketSession>> rooms = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastSaved = new ConcurrentHashMap<>();

    public LocationHandler(ObjectMapper mapper, TripRepository trips, LocationPointRepository points) {
        this.mapper = mapper;
        this.trips = trips;
        this.points = points;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        Map<String, String> q = UriComponentsBuilder.fromUri(session.getUri())
                .build().getQueryParams().toSingleValueMap();

        Trip trip = parse(q.get("trip")).flatMap(trips::findById).orElse(null);
        if (trip == null) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        boolean sender = false;
        String token = q.get("token");
        if (token != null) {
            if (!token.equals(trip.getSenderToken()) || trip.getStatus() != Status.ACTIVE) {
                session.close(CloseStatus.POLICY_VIOLATION);
                return;
            }
            sender = true;
        }

        session.getAttributes().put("tripId", trip.getId());
        session.getAttributes().put("sender", sender);
        // The decorator makes concurrent sends to one session safe
        rooms.computeIfAbsent(trip.getId(), k -> ConcurrentHashMap.newKeySet())
                .add(new ConcurrentWebSocketSessionDecorator(session, 5000, 65536));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        if (!Boolean.TRUE.equals(session.getAttributes().get("sender"))) {
            return; // viewers cannot publish
        }
        UUID tripId = (UUID) session.getAttributes().get("tripId");

        JsonNode in;
        try {
            in = mapper.readTree(message.getPayload());
        } catch (Exception e) {
            return;
        }
        if (!in.path("lat").isNumber() || !in.path("lng").isNumber())
            return;
        double lat = in.get("lat").asDouble();
        double lng = in.get("lng").asDouble();
        if (!Double.isFinite(lat) || !Double.isFinite(lng) || lat < -90 || lat > 90 || lng < -180 || lng > 180)
            return;
        Trip trip = trips.findById(tripId).orElse(null);
        if (trip == null || trip.getStatus() != Status.ACTIVE) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }
        Double speed = in.path("speed").isNumber() ? in.get("speed").asDouble() : null;
        if (speed != null && !Double.isFinite(speed)) {
            speed = null;
        }

        Instant now = Instant.now();
        long ms = now.toEpochMilli();
        Long prev = lastSaved.get(tripId);
        if (prev == null || ms - prev >= SAVE_EVERY_MS) {
            lastSaved.put(tripId, ms);
            points.save(new LocationPoint(tripId, lat, lng, speed, now));
        }

        ObjectNode out = mapper.createObjectNode();
        out.put("lat", lat);
        out.put("lng", lng);
        if (speed != null)
            out.put("speed", speed);
        out.put("t", now.toString());
        TextMessage msg = new TextMessage(mapper.writeValueAsString(out));

        Set<WebSocketSession> room = rooms.getOrDefault(tripId, Set.of());
        for (WebSocketSession s : room) {
            try {
                s.sendMessage(msg);
            } catch (Exception e) {
                room.remove(s);
            }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        UUID tripId = (UUID) session.getAttributes().get("tripId");
        if (tripId != null) {
            rooms.computeIfPresent(tripId, (id, room) -> {
                room.removeIf(s -> s.getId().equals(session.getId()));
                return room.isEmpty() ? null : room;
            });
        } else {
            rooms.values().forEach(r -> r.removeIf(s -> s.getId().equals(session.getId())));
        }
    }

    private static Optional<UUID> parse(String s) {
        try {
            return Optional.of(UUID.fromString(s));
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
