package com.navigation.tracker;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import com.navigation.tracker.Controller.TripController;
import com.navigation.tracker.Entity.LocationPoint;
import com.navigation.tracker.Entity.Status;
import com.navigation.tracker.Repository.LocationPointRepository;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:tracker;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class TrackerApplicationTests {

    @Autowired
    private TripController tripController;

    @Autowired
    private LocationPointRepository locationPointRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void contextLoads() {
    }

    @Test
    void tablesCreatedAndTripLifecycleWorks() {
        Integer tripsTable = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE LOWER(TABLE_NAME) = 'trips'",
                Integer.class);
        Integer pointsTable = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE LOWER(TABLE_NAME) = 'location_points'",
                Integer.class);
        assertThat(tripsTable).isEqualTo(1);
        assertThat(pointsTable).isEqualTo(1);

        var created = tripController.create(new TripController.CreateRequest("Test Ride"));
        assertThat(created.id()).isNotNull();
        assertThat(created.name()).isEqualTo("Test Ride");
        assertThat(created.senderToken()).isNotBlank();

        locationPointRepository.save(
                new LocationPoint(created.id(), 12.9716, 77.5946, 5.5, Instant.now()));

        var points = tripController.history(created.id());
        assertThat(points).hasSize(1);
        assertThat(points.get(0).lat()).isEqualTo(12.9716);
        assertThat(points.get(0).lng()).isEqualTo(77.5946);

        var ended = tripController.end(created.id(), created.senderToken());
        assertThat(ended.status()).isEqualTo(Status.ENDED);
        assertThat(ended.endedAt()).isNotNull();
    }

}
