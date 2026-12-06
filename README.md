# Live Tracker

Live Tracker is a real-time GPS trip-sharing web application built with **Spring Boot**, **WebSockets**, **PostgreSQL**, and **Leaflet + OpenStreetMap**.

## What This App Does

1. **Create a trip**: Anyone opens the home page, enters a trip name, and clicks **Start trip**. The backend creates a `Trip` record in PostgreSQL and returns a unique `trip` UUID plus a private `senderToken`.
2. **Share live GPS location**: The sender's browser (opened with `?trip={id}&token={senderToken}`) uses the Geolocation API (`watchPosition`) to stream latitude, longitude, and speed to the server over a WebSocket (`/ws`).
3. **Watch in real time**: The sender shares the read-only viewer link (`?trip={id}`) with anyone else. Viewers load the existing route trail from PostgreSQL and watch the live marker and polyline update on the map as points arrive.
4. **Persist trip history**: `LocationHandler` broadcasts every valid coordinate to all viewers in that trip's WebSocket room and saves points to PostgreSQL at most once every 2 seconds (`SAVE_EVERY_MS = 2000`). Refreshing the page or opening a completed trip reloads the full saved trail from the database.
5. **End a trip**: The sender clicks **End trip** (requiring the secret `senderToken`), which marks the trip `ENDED`, records `ended_at`, and stops further location publishing.

## Tech Stack

- **Backend**: Java 21, Spring Boot 4.2.0 (Web MVC, WebSocket, Spring Data JPA / Hibernate)
- **Database**: PostgreSQL 16 (H2 in PostgreSQL compatibility mode for tests)
- **Frontend**: Vanilla HTML/CSS/JS with Leaflet 1.9.4 and OpenStreetMap tiles

## Database Tables

When the application starts against PostgreSQL, Hibernate (`spring.jpa.hibernate.ddl-auto: update` and `generate-ddl: true`) automatically creates and updates:

- `public.trips`: `id` (UUID), `name`, `sender_token`, `status` (`ACTIVE`, `INACTIVE`, `ENDED`), `started_at`, `ended_at`
- `public.location_points`: `id` (identity bigint), `trip_id` (UUID), `latitude`, `longitude`, `speed`, `recorded_at`, with index `idx_points_trip_time (trip_id, recorded_at)`

Both `docker-compose.yml` and `src/main/resources/application.yml` are configured to use:

- **Database**: `tracker`
- **Username**: `tracker`
- **Password**: `tracker`
- **Port**: `5432`

## How to Run

### Option 1: Full Stack with Docker Compose

Start Docker Desktop, then build and start PostgreSQL + the Spring Boot app:

```powershell
docker compose up --build
```

Open [http://localhost:8080](http://localhost:8080). Stop with `Ctrl+C`, or run `docker compose down` (add `-v` only if you want to wipe the `pgdata` volume).

### Option 2: Run PostgreSQL in Docker and App Locally

Start only PostgreSQL:

```powershell
docker compose up -d postgres
```

Then run the Spring Boot application from your IDE or with Maven:

```powershell
mvn spring-boot:run
```

> **Note on pgAdmin / local PostgreSQL**: Connect pgAdmin to host `localhost`, port `5432`, database `tracker`, username `tracker`, password `tracker`. If you already have a local Windows PostgreSQL service running on port `5432`, stop it or change the host port mapping so `localhost:5432` reaches the Docker `postgres` container instead of the local instance.

Verify the created tables with:

```powershell
docker compose exec postgres psql -U tracker -d tracker -c "\dt public.*"
```

## API Reference

| Method | Endpoint | Purpose |
| --- | --- | --- |
| `POST` | `/v1/trips/` | Create a trip (`{ "name": "Morning ride" }`) and return `id`, `name`, `senderToken` |
| `GET` | `/v1/trips/{id}` | Get trip metadata and status |
| `GET` | `/v1/trips/{id}/points` | Get ordered location history (`lat`, `lng`, `speed`, `recordedAt`) |
| `GET` | `/v1/trips/{id}/latest` | Get the most recent saved point (or `404` if none yet) |
| `POST` | `/v1/trips/{id}/end?token=...` | End an active trip (requires valid `senderToken`) |

**WebSocket endpoint**: `/ws?trip={id}` (viewer) or `/ws?trip={id}&token={senderToken}` (sender).

## Testing GPS Without Moving

1. Open [http://localhost:8080](http://localhost:8080), create a trip, and copy the viewer link into a second browser tab.
2. In Chrome DevTools (`F12`), open **More tools -> Sensors** and change the **Location** override to simulate movement.
3. Grant browser location permission when prompted (required by browsers; works on `localhost`, and requires HTTPS when deployed).
