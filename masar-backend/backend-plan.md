# Masar: Backend and Database Plan

**Source:** `Cairo_Transit_Navigator_Requirements_Simplified (1).pdf` (Draft v3, 19 Dec 2026)
**Related:** [`frontend-plan.md`](frontend-plan.md) (API contract, screens) · [`graph-plan.md`](graph-plan.md) (full graph model, GraphRAG)
**Audience:** first-time Neo4j developer. Section 1 is the setup walkthrough; sections 2–11 are the plan.

---

## 1. Neo4j for the first time

### 1.1 What Neo4j is, in one paragraph

Neo4j is a **graph database**. Instead of tables with foreign keys, you have **nodes** (things, like a station) and **relationships** (links between things, like "the train rides from A to B"). You query it with **Cypher**, which looks a lot like ASCII art: `(a)-[:NEXT]->(b)` means "there is a `NEXT` link from node `a` to node `b`". That is it — once you can read that line, you can read most queries in this project.

### 1.2 Pick one way to run it

You have three realistic options. Pick **one** and stick with it for development. You can switch later, because our code talks to Neo4j through the standard driver — it does not care where Neo4j runs.

| Option | Good for | How long to set up | Cost |
|---|---|---|---|
| **A. Neo4j Desktop** (recommended for a first-timer) | Learning, local dev, admin GUI included | ~10 min | Free |
| **B. Docker Compose** | Matches CI, matches the final Docker Compose for the project | ~10 min if Docker is already installed | Free |
| **C. Neo4j AuraDB Free** | Zero install, works from anywhere | ~5 min signup | Free tier (50k nodes, 175k relationships — enough for us) |

> **My suggestion:** start with **A (Desktop)** this week so you can click around in the Browser UI and learn Cypher visually, then move to **B (Docker Compose)** once the backend has to run next to Neo4j in CI and in the final demo.

### 1.3 Option A — Neo4j Desktop (step by step)

1. Go to <https://neo4j.com/download/> and download **Neo4j Desktop** for Windows. (A free account is required; sign in with email.)
2. Install. Open Neo4j Desktop. It will download a bundled JDK the first time — wait for it.
3. Click **New** → **Create project** → name it `masar`.
4. Inside the project click **Add** → **Local DBMS**. Name it `masar-dev`, pick **Neo4j 5.x**, set a password (remember this — we will put it in `application.yml`). Click **Create**.
5. Click **Start**. Wait until the dot turns green.
6. Click **Open** → **Neo4j Browser**. A separate window opens — this is where you type Cypher.
7. In the project pane, click your DBMS → **Plugins** tab → install **APOC** and **Graph Data Science**. These are free; GDS is what powers the Dijkstra/centrality algorithms in section 6.
8. Verify by typing in Browser: `RETURN 1 AS ok;` then `CALL dbms.components();` (shows version) and `CALL gds.version();` (shows GDS version). All three must return a result.

Your connection string is `bolt://localhost:7687`, user `neo4j`, password = what you set.

### 1.4 Option B — Docker Compose

Create `infra/docker-compose.yml` at the repo root:

```yaml
services:
  neo4j:
    image: neo4j:5.26-community
    container_name: masar-neo4j
    ports:
      - "7474:7474"   # Browser UI
      - "7687:7687"   # Bolt (driver)
    environment:
      NEO4J_AUTH: neo4j/masar-dev-password
      NEO4J_PLUGINS: '["apoc","graph-data-science"]'
      NEO4J_dbms_security_procedures_unrestricted: 'gds.*,apoc.*'
    volumes:
      - neo4j-data:/data
      - neo4j-logs:/logs
volumes:
  neo4j-data:
  neo4j-logs:
```

Then: `docker compose -f infra/docker-compose.yml up -d`, open <http://localhost:7474>, log in with `neo4j` / `masar-dev-password`, change the password when prompted (save the new one for `application.yml`).

### 1.5 Option C — Neo4j AuraDB Free

1. <https://console.neo4j.io/> → sign up → **Create free instance**.
2. Download the generated `.env` (it contains the Bolt URL and password). **Save it now** — the password is shown only once.
3. The URL will be `neo4j+s://<id>.databases.neo4j.io` (note the `+s` for TLS). Use this in `application.yml`.
4. GDS on Aura Free is limited — most algorithms we need are available, but the "AuraDS" paid tier has the full set. For this project we only need `shortestPath`, `dijkstra`, `yens`, `betweenness` — those are available.

### 1.6 Learn Cypher in 30 minutes (minimum you need)

Open Browser, paste each block, run it with `Ctrl+Enter`.

```cypher
// 1. Create two nodes and a relationship
CREATE (sadat:Station {nameEn: 'Sadat'})
CREATE (ataba:Station {nameEn: 'Attaba'})
CREATE (sadat)-[:NEXT {travelTimeSec: 120}]->(ataba);

// 2. Find them
MATCH (s:Station) RETURN s;

// 3. Find the relationship
MATCH (a:Station)-[r:NEXT]->(b:Station) RETURN a.nameEn, r.travelTimeSec, b.nameEn;

// 4. MERGE is "find or create" — safer than CREATE for imports
MERGE (:Station {nameEn: 'Sadat'});   // does nothing, already exists

// 5. Shortest path — the whole reason we picked a graph DB
MATCH (a:Station {nameEn: 'Sadat'}), (b:Station {nameEn: 'Attaba'})
MATCH p = shortestPath((a)-[:NEXT*]-(b))
RETURN p;

// 6. Clean up
MATCH (n) DETACH DELETE n;
```

**Mental model for the rest of the project:**
- `(x)` = node
- `[r]` = relationship, `[r:TYPE]` = relationship of that type, `[r:TYPE*]` = any number of hops
- `-[]->` = directed, `-[]-` = either direction
- `MATCH` = find existing, `CREATE` = always make new, `MERGE` = find-or-create
- `WHERE` is the same as SQL
- `RETURN` is the same as SQL `SELECT`
- Properties are JSON-like maps: `{name: 'x', count: 2}`

### 1.7 Official docs to bookmark

- **Cypher manual**: <https://neo4j.com/docs/cypher-manual/current/>
- **Spring Data Neo4j reference**: <https://docs.spring.io/spring-data/neo4j/reference/>
- **GDS algorithms**: <https://neo4j.com/docs/graph-data-science/current/algorithms/>
- **Driver docs (Java)**: <https://neo4j.com/docs/java-manual/current/>
- **APOC**: <https://neo4j.com/labs/apoc/5/>

---

## 2. Backend tech stack (fixed by the PDF)

| Layer | Choice | Notes |
|---|---|---|
| Language | Java 21 (LTS) | PDF section 3 |
| Framework | Spring Boot 3.3.x | REST, DI, security |
| DB access | Spring Data Neo4j 7.x | Repositories + Cypher |
| DB | Neo4j 5.x Community + GDS plugin | Section 1 |
| Security | Spring Security + JWT (jjwt) + BCrypt | PDF section 7, option A |
| Validation | Jakarta Bean Validation (Hibernate Validator) | Request DTOs |
| Mapping | MapStruct (optional) or manual DTO constructors | Entities never leak through controllers |
| API docs | springdoc-openapi | Generates OpenAPI JSON for the frontend |
| Build | Maven (simpler for a solo student) or Gradle | Pick Maven unless you already know Gradle |
| Tests | JUnit 5, Mockito, **Testcontainers** for Neo4j, RestAssured | Testcontainers spins up a real Neo4j for integration tests |
| DevOps | Docker Compose, GitHub Actions | PDF section 3 |

**Modular monolith (one Spring Boot app, many packages).** Do not build microservices — the PDF says one deployable app, and that is correct for a solo project.

```
backend/
  src/main/java/eg/masar/
    MasarApplication.java
    config/           # Neo4j, Security, CORS, OpenAPI
    station/          # controller, service, repository, dto
    line/
    routing/          # journey planner, GDS calls
    transfer/
    fare/
    map/              # GeoJSON export
    user/             # account + profile
    auth/             # login, register, JWT filter
    admin/
    ingestion/        # CSV / GTFS / GeoJSON importers
    analytics/        # usage + network queries
    common/           # DTOs, errors, Cypher constants
  src/main/resources/
    application.yml
    cypher/           # .cypher files for constraints and seed
  src/test/java/...
```

---

## 3. Project bootstrap (concrete steps)

1. Go to <https://start.spring.io/>. Pick:
   - Maven, Java 21, Spring Boot 3.3.x, Jar
   - Group `eg.masar`, Artifact `masar-backend`, Package `eg.masar`
   - Dependencies: **Spring Web**, **Spring Security**, **Spring Data Neo4j**, **Validation**, **Lombok**, **Spring Boot Actuator**, **Testcontainers**
2. Download, unzip into `backend/` at repo root.
3. Open in IntelliJ IDEA Community (free). Let it import Maven.
4. Add these extra dependencies in `pom.xml`:

```xml
<dependency>
  <groupId>io.jsonwebtoken</groupId>
  <artifactId>jjwt-api</artifactId>
  <version>0.12.6</version>
</dependency>
<dependency>
  <groupId>io.jsonwebtoken</groupId>
  <artifactId>jjwt-impl</artifactId>
  <version>0.12.6</version>
  <scope>runtime</scope>
</dependency>
<dependency>
  <groupId>io.jsonwebtoken</groupId>
  <artifactId>jjwt-jackson</artifactId>
  <version>0.12.6</version>
  <scope>runtime</scope>
</dependency>
<dependency>
  <groupId>org.springdoc</groupId>
  <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
  <version>2.6.0</version>
</dependency>
<dependency>
  <groupId>org.testcontainers</groupId>
  <artifactId>neo4j</artifactId>
  <scope>test</scope>
</dependency>
```

5. `src/main/resources/application.yml`:

```yaml
spring:
  neo4j:
    uri: ${NEO4J_URI:bolt://localhost:7687}
    authentication:
      username: ${NEO4J_USER:neo4j}
      password: ${NEO4J_PASSWORD:masar-dev-password}
  data:
    neo4j:
      database: neo4j

server:
  port: 8080
  servlet:
    context-path: /

app:
  jwt:
    secret: ${JWT_SECRET:change-me-in-env-at-least-32-bytes-long-xxxxxx}
    access-token-ttl-minutes: 15
    refresh-token-ttl-days: 30
  cors:
    allowed-origins: http://localhost:5173
```

6. Create `backend/.env.example` (never commit the real `.env`):

```
NEO4J_URI=bolt://localhost:7687
NEO4J_USER=neo4j
NEO4J_PASSWORD=change-me
JWT_SECRET=generate-with-openssl-rand-base64-48
```

7. Add `backend/` and `backend/.env` to `.gitignore` (root `.gitignore` likely already covers `target/` but check `.env`).
8. Run `mvn spring-boot:run`. Visit <http://localhost:8080/actuator/health> → should return `{"status":"UP"}`. If not, check the Neo4j connection in the logs.

---

## 4. Database setup: constraints, indexes, seed

The PDF lists five things that must exist in Neo4j before any data is loaded. Put them in `src/main/resources/cypher/01-constraints.cypher`:

```cypher
// --- Unique IDs (PDF section 4) ---
CREATE CONSTRAINT station_id        IF NOT EXISTS FOR (s:Station)        REQUIRE s.stationId IS UNIQUE;
CREATE CONSTRAINT line_id           IF NOT EXISTS FOR (l:Line)           REQUIRE l.lineId IS UNIQUE;
CREATE CONSTRAINT stop_id           IF NOT EXISTS FOR (x:StopOnLine)     REQUIRE x.stopOnLineId IS UNIQUE;
CREATE CONSTRAINT user_id           IF NOT EXISTS FOR (u:User)           REQUIRE u.userId IS UNIQUE;
CREATE CONSTRAINT user_email        IF NOT EXISTS FOR (u:User)           REQUIRE u.email IS UNIQUE;
CREATE CONSTRAINT datasource_id     IF NOT EXISTS FOR (d:DataSource)     REQUIRE d.name IS UNIQUE;
CREATE CONSTRAINT faretable_id      IF NOT EXISTS FOR (f:FareTable)      REQUIRE (f.mode, f.version) IS UNIQUE;

// --- Full-text search on station and line names (Arabic + English) ---
CREATE FULLTEXT INDEX station_names IF NOT EXISTS
  FOR (s:Station) ON EACH [s.nameEn, s.nameAr];
CREATE FULLTEXT INDEX line_names    IF NOT EXISTS
  FOR (l:Line)    ON EACH [l.nameEn, l.nameAr];

// --- Point index for "nearest station" (PDF section 9) ---
CREATE POINT INDEX station_location IF NOT EXISTS
  FOR (s:Station) ON (s.location);

// --- Btree indexes for common lookups ---
CREATE INDEX station_status  IF NOT EXISTS FOR (s:Station)    ON (s.status);
CREATE INDEX line_status     IF NOT EXISTS FOR (l:Line)       ON (l.status);
CREATE INDEX stop_sequence   IF NOT EXISTS FOR (x:StopOnLine) ON (x.sequence);
```

**Run these constraints at application startup.** Spring Data Neo4j doesn't do DDL migrations the way JPA does, so use a `CommandLineRunner`:

```java
@Component
@RequiredArgsConstructor
public class SchemaInitializer implements CommandLineRunner {
    private final Neo4jClient neo4jClient;
    private final ResourceLoader resourceLoader;

    @Override
    public void run(String... args) throws Exception {
        var resource = resourceLoader.getResource("classpath:cypher/01-constraints.cypher");
        var sql = resource.getContentAsString(StandardCharsets.UTF_8);
        for (var stmt : sql.split(";")) {
            var trimmed = stmt.trim();
            if (!trimmed.isEmpty()) neo4jClient.query(trimmed).run();
        }
    }
}
```

> **Why not Flyway / Liquibase?** Both have Neo4j support, but for a university project with one developer, plain `.cypher` files run on startup are simpler and easier to explain in the report. Add Flyway-Neo4j later if migrations get painful.

### Seeding sample data

The frontend already has sample Cairo data in [`frontend/src/mocks/network.ts`](../frontend/src/mocks/network.ts). We will mirror it as a JSON file the backend reads on startup when the DB is empty. Create `backend/src/main/resources/seed/network.json` (same stations, lines, coords) and add a `SeedLoader` that only runs when `MATCH (n:Station) RETURN count(n)` returns 0.

**Important:** the PDF README says the sample names and coordinates are unverified. Keep a `DataSource {name: 'SAMPLE', version: 'dev-only'}` on every seeded station so the admin UI shows it as sample data.

---

## 5. Domain model (Spring Data Neo4j entities)

All entities live under `eg.masar.<module>.domain`. Match the graph diagram in PDF section 5.

### 5.1 Station

```java
@Node("Station")
public class Station {
    @Id private String stationId;             // "SADAT"
    private String nameEn;
    private String nameAr;
    private Point location;                   // org.springframework.data.neo4j.types.GeographicPoint2d
    private String type;                      // "STATION", "TERMINAL"
    private String status;                    // OPEN | CLOSED | PLANNED | UNDER_CONSTRUCTION | UNKNOWN

    @Relationship(type = "NEAR", direction = OUTGOING)
    private List<NearRel> landmarks;

    @Relationship(type = "SOURCED_FROM", direction = OUTGOING)
    private DataSource source;
    // no incoming StopOnLine link in the entity — we traverse it in Cypher instead
}
```

### 5.2 Line

```java
@Node("Line")
public class Line {
    @Id private String lineId;                // "L1"
    private String nameEn;
    private String nameAr;
    private String color;                     // "#0072BC"
    private String mode;                      // METRO | MONORAIL
    private String status;

    @Relationship(type = "HAS_STOP", direction = OUTGOING)
    private List<StopOnLine> stops;

    @Relationship(type = "USES_FARE", direction = OUTGOING)
    private FareTable fareTable;
}
```

### 5.3 StopOnLine — **the key trick**

PDF section 4 explains why: one physical station can serve multiple lines. We need separate `StopOnLine` nodes per line so counting transfers is simply counting `TRANSFER_TO` relationships.

```java
@Node("StopOnLine")
public class StopOnLine {
    @Id private String stopOnLineId;          // "SADAT_L1" — composite
    private int sequence;
    private String direction;                 // NORTHBOUND / SOUTHBOUND / etc.
    private String platform;
    private String branch;                    // for L3 branching (PDF omits, graph-plan.md adds)

    @Relationship(type = "AT_STATION", direction = OUTGOING)
    private Station station;

    @Relationship(type = "NEXT", direction = OUTGOING)
    private List<NextRel> nextStops;

    @Relationship(type = "TRANSFER_TO", direction = OUTGOING)
    private List<TransferRel> transfers;
}
```

### 5.4 Relationship properties

Use `@RelationshipProperties` for links that carry data (`NEXT`, `TRANSFER_TO`, `NEAR`).

```java
@RelationshipProperties
public class NextRel {
    @RelationshipId private Long id;
    private Integer travelTimeSec;            // nullable — PDF rule: never invent
    private Integer distanceM;
    @TargetNode private StopOnLine to;
}

@RelationshipProperties
public class TransferRel {
    @RelationshipId private Long id;
    private Integer walkingTimeSec;
    private Boolean accessible;
    @TargetNode private StopOnLine to;
}
```

### 5.5 Fares

```java
@Node("FareTable")
public class FareTable {
    @Id @GeneratedValue private String id;
    private String mode;
    private String currency;                  // "EGP"
    private LocalDate effectiveFrom;
    private String version;
    @Relationship(type = "HAS_BAND", direction = OUTGOING)
    private List<FareBand> bands;
}

@Node("FareBand")
public class FareBand {
    @Id @GeneratedValue private String id;
    private int maxStations;
    private int priceEgp;
}
```

### 5.6 User, Credential (PDF section 7, Option A)

```java
@Node("User")
public class User {
    @Id private String userId;                // UUID
    private String name;
    @Property("email") private String email;
    private String role;                      // USER | ADMIN
    private String language;                  // ar | en
    private Instant createdAt;
    // NO password field here — see Credential below
}

@Node("Credential")
public class Credential {
    @Id @GeneratedValue private String id;
    private String passwordHash;              // BCrypt
    private Instant lastLoginAt;
}
```

**Key rule from PDF section 7:** a `User` has `[:HAS_CREDENTIAL]->(:Credential)`. Repositories that return `User` must **never** touch the `Credential` node. Create a separate `CredentialRepository` used only by `AuthService`.

### 5.7 Usage tracking

```java
@Node("TripSearch")
public class TripSearch {
    @Id private String searchId;
    private Instant at;
    private String optimization;
    private String originMethod;              // GPS | MAP | MANUAL
    private int hour;                         // for peak-hour analytics
    private int dayOfWeek;
    // relationships: FROM, TO, RESULTED_IN
}

@Node("Route")
public class Route {
    @Id private String routeId;
    private Integer durationSec;
    private int stopCount;
    private int transferCount;
    private String estimateType;              // SCHEDULE_BASED | ESTIMATED | TOPOLOGY_ONLY
    private Integer fareEgp;
}
```

> **Why `Integer` not `int` for nullable numbers:** the PDF's rule is "unknown travel time, fare or accessibility stays `null`. We never invent values." Boxing matters here.

---

## 6. Routing (the hard part)

PDF section 8 lists four algorithms. Use GDS where possible, Cypher where not.

| User choice | Algorithm | How to call it |
|---|---|---|
| Fewest stops | `shortestPath()` in plain Cypher | Query #1 below |
| Fastest | **Dijkstra** via GDS | Query #2 below |
| Fewest transfers | **Dijkstra with huge cost on `TRANSFER_TO`** | Query #3 below |
| Alternative routes | **Yen's K-shortest** via GDS | Section 6.4 |

### 6.1 Fewest stops (BFS / shortestPath, no GDS needed)

```cypher
MATCH (a:Station {stationId: $from})<-[:AT_STATION]-(sa:StopOnLine),
      (b:Station {stationId: $to})<-[:AT_STATION]-(sb:StopOnLine)
WHERE a.status = 'OPEN' AND b.status = 'OPEN'
MATCH p = shortestPath((sa)-[:NEXT|TRANSFER_TO*..60]->(sb))
WHERE ALL (node IN nodes(p) WHERE
           [(node)-[:AT_STATION]->(s) WHERE s.status = 'OPEN' | 1] <> [])
RETURN [n IN nodes(p) WHERE n:StopOnLine | n] AS stops,
       length(p) AS edgeCount
ORDER BY edgeCount LIMIT 1;
```

The `..60` cap is a safety belt. The `ALL(...)` clause enforces PDF rule: skip closed stations.

### 6.2 Fastest (GDS Dijkstra)

First project the subgraph (only OPEN stops, only OPEN lines):

```cypher
CALL gds.graph.project.cypher(
  'transit',
  'MATCH (x:StopOnLine)-[:AT_STATION]->(s:Station {status:"OPEN"}) RETURN id(x) AS id',
  'MATCH (a:StopOnLine)-[r:NEXT|TRANSFER_TO]->(b:StopOnLine)
   RETURN id(a) AS source, id(b) AS target,
          coalesce(r.travelTimeSec, r.walkingTimeSec, 180) AS cost'
) YIELD graphName, nodeCount, relationshipCount;
```

Then run Dijkstra on it:

```cypher
MATCH (sa:StopOnLine)-[:AT_STATION]->(:Station {stationId: $from}),
      (sb:StopOnLine)-[:AT_STATION]->(:Station {stationId: $to})
CALL gds.shortestPath.dijkstra.stream('transit', {
  sourceNode: sa, targetNode: sb, relationshipWeightProperty: 'cost'
}) YIELD path, totalCost
RETURN path, totalCost ORDER BY totalCost LIMIT 1;
```

> **Important:** the projected graph is **in-memory**. Re-project after any admin edit. Set up a small `GraphProjectionService` that drops and rebuilds `transit` on startup and when `station/line/status` changes.

### 6.3 Fewest transfers

Trick: use Dijkstra, but weight `TRANSFER_TO` at `10000` (bigger than any realistic travel time sum) and `NEXT` at `1`. Ties are broken by number of stops. Add a second pass with real times if you want "transfers first, time second".

### 6.4 Alternative routes (Yen's K-shortest)

```cypher
CALL gds.shortestPath.yens.stream('transit', {
  sourceNode: sa, targetNode: sb, relationshipWeightProperty: 'cost', k: 3
}) YIELD index, path, totalCost
RETURN index, path, totalCost ORDER BY index;
```

Return the top 2–3 paths; dedupe routes that share more than 80% of edges.

### 6.5 Fare calculation (PDF section 9)

```cypher
MATCH (:Line {lineId: $lineId})-[:USES_FARE]->(:FareTable)-[:HAS_BAND]->(b:FareBand)
WHERE b.maxStations >= $stationCount
RETURN b.priceEgp AS price ORDER BY b.maxStations LIMIT 1;
```

Rules from PDF:
- Count stations **per mode** (Metro legs grouped together, Monorail separate).
- Metro + Monorail trip = two tickets added (until an integrated fare is confirmed).
- If any leg has no FareBand, the whole fare is `null`, and the UI shows "Price not available".

### 6.6 Nearest stations (PDF section 9)

```cypher
WITH point({latitude: $lat, longitude: $lon}) AS me
MATCH (s:Station {status: 'OPEN'})
WITH s, point.distance(s.location, me) AS meters
ORDER BY meters LIMIT 3
RETURN s.stationId, s.nameEn, s.nameAr, s.location.y AS lat, s.location.x AS lon, round(meters) AS meters;
```

The `station_location` POINT index (section 4) makes this fast.

### 6.7 Network analytics (PDF section 12, workstream)

GDS has these ready — call them from the admin endpoints:

```cypher
// Centrality: which stations hold the network together
CALL gds.betweenness.stream('transit')
YIELD nodeId, score
MATCH (x:StopOnLine)-[:AT_STATION]->(s:Station)
WHERE id(x) = nodeId
RETURN s.stationId, s.nameEn, sum(score) AS importance
ORDER BY importance DESC LIMIT 20;

// Closure impact: re-run routing with a station filtered out
// (easiest way: project a second graph excluding it, diff route times)
```

---

## 7. Auth and security (PDF section 7, Option A)

### 7.1 Login flow

1. `POST /api/v1/auth/register` → creates `User` + `Credential`, returns access + refresh token
2. `POST /api/v1/auth/login` → verifies BCrypt, returns tokens
3. `POST /api/v1/auth/refresh` → new access token from refresh cookie
4. `POST /api/v1/auth/logout` → clears refresh cookie

### 7.2 Token storage

- **Access token:** JWT, 15 min TTL, returned in JSON body, kept in frontend memory (per frontend plan section 6).
- **Refresh token:** opaque random (32 bytes), stored as `HttpOnly; Secure; SameSite=Lax` cookie, kept in Neo4j on `(:User)-[:HAS_REFRESH_TOKEN]->(:RefreshToken {hash, expiresAt})` so logout can revoke all sessions.

### 7.3 Spring Security wiring

```java
@Configuration
@EnableWebSecurity
@EnableMethodSecurity   // enables @PreAuthorize
public class SecurityConfig {
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtAuthFilter jwtFilter) throws Exception {
        return http
            .csrf(csrf -> csrf.disable())  // JWT; refresh cookie handled separately
            .sessionManagement(s -> s.sessionCreationPolicy(STATELESS))
            .authorizeHttpRequests(a -> a
                .requestMatchers("/api/v1/auth/**", "/api/v1/lines/**",
                                 "/api/v1/stations/**", "/api/v1/fares",
                                 "/api/v1/routes/plan", "/api/v1/map/**",
                                 "/actuator/health", "/v3/api-docs/**", "/swagger-ui/**").permitAll()
                .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
            .build();
    }

    @Bean public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }
}
```

### 7.4 Rules from PDF

- Rate-limit `/auth/login` (e.g. Bucket4j, 5 attempts per IP per minute).
- Every API response uses DTOs. **A `User` entity is never serialised.**
- `@PreAuthorize("hasRole('ADMIN')")` on admin controllers.
- Secrets live in `.env`, never committed.
- Analytics queries must **never** read `Credential`. Enforce by code review and by keeping `CredentialRepository` in the `auth/` package (don't expose it).

---

## 8. API endpoints (PDF section 11 + gaps from frontend plan)

**All responses are DTOs. Nullable numbers are `null`, never `0`.**

### Public

| Method | Path | Request | Response | Notes |
|---|---|---|---|---|
| GET  | `/api/v1/lines` | — | `LineRef[]` | Short list |
| GET  | `/api/v1/lines/{lineId}` | — | `LineDetail` | Includes ordered stops per service (branches) |
| GET  | `/api/v1/stations` | `?q=&mode=&lineId=` | `Station[]` | Full-text search on `nameEn`+`nameAr` |
| GET  | `/api/v1/stations/{id}` | — | `StationDetail` | Lines, interchanges, nearby landmarks |
| POST | `/api/v1/stations/nearby` | `{lat, lon, limit?}` | `NearbyStation[]` | **POST** not GET, to keep coords out of server logs |
| GET  | `/api/v1/stations/{id}/transfers` | — | `TransferOption[]` | |
| POST | `/api/v1/routes/plan` | `RoutePlanRequest` | `RoutePlanResponse` | Records a `TripSearch`; accepts a client `requestId` to dedupe (frontend plan #10) |
| GET  | `/api/v1/fares` | — | `FareTable[]` | |
| GET  | `/api/v1/map/network` | `?bbox=` optional | GeoJSON `FeatureCollection` | For the map; cached long |

### Auth

| Method | Path | Notes |
|---|---|---|
| POST | `/api/v1/auth/register` | email + password + name + language |
| POST | `/api/v1/auth/login` | sets refresh cookie, returns access token |
| POST | `/api/v1/auth/refresh` | new access token |
| POST | `/api/v1/auth/logout` | clears cookie, revokes refresh |

### Authenticated user

| Method | Path | Notes |
|---|---|---|
| GET/POST/DELETE | `/api/v1/me/favorites` | station favourites |
| GET/POST/DELETE | `/api/v1/me/routes` | saved routes |
| GET | `/api/v1/me/searches` | recent searches |

### Admin (ADMIN only)

| Method | Path | Notes |
|---|---|---|
| GET  | `/api/v1/admin/users` | paged |
| GET  | `/api/v1/admin/users/{id}/stations` | per-user top stations |
| POST/PATCH/DELETE | `/api/v1/admin/stations`, `/lines`, `/transfers` | CRUD; writes `AuditEvent` |
| PATCH | `/api/v1/admin/stations/{id}/status` | status change triggers graph reprojection |
| PUT | `/api/v1/admin/fares/{fareTableId}` | audited |
| POST | `/api/v1/admin/imports` | multipart: GTFS zip / CSV / GeoJSON |
| GET  | `/api/v1/admin/imports/{jobId}` | poll validation results |
| GET  | `/api/v1/admin/audit` | audit log, paged |
| GET  | `/api/v1/admin/analytics/stations` | top stations / top trips / peak hours |
| GET  | `/api/v1/admin/analytics/network` | centrality, closure impact |

### Example: `POST /api/v1/routes/plan`

```jsonc
// Request
{
  "originStationId": "SADAT",
  "destinationStationId": "JUSTICE_CITY",
  "optimization": "FASTEST",             // FASTEST | FEWEST_TRANSFERS | FEWEST_STOPS
  "allowedModes": ["METRO", "MONORAIL"],
  "originMethod": "GPS",                 // GPS | MAP | MANUAL
  "requestId": "f3c1...-uuid"            // client-generated; dedupes repeat clicks
}

// Response
{
  "requestedPreference": "FASTEST",
  "appliedPreference": "FASTEST",
  "estimateType": "TOPOLOGY_ONLY",
  "durationSec": null,
  "stopCount": 14,
  "transferCount": 2,
  "legs": [
    { "line": { "id": "L1", "nameEn": "Metro Line 1", "nameAr": "الخط الأول", "badge": "1",
                "color": "#0072BC", "mode": "METRO", "status": "OPEN" },
      "towards": { "id": "NEW_EL_MARG", ... },
      "stops": [ { "id":"SADAT", ... }, ... ] }
  ],
  "fare": {
    "currency": "EGP",
    "total": 30,
    "legs": [
      { "mode": "METRO",    "stationsCounted": 10, "price": 12 },
      { "mode": "MONORAIL", "stationsCounted": 5,  "price": 20 }
    ]
  },
  "dataUpdatedAt": "2026-12-18T00:00:00Z"
}
```

### Error format (frontend plan #8)

```json
{
  "code": "NO_ROUTE",              // stable, UI translates it
  "message": "No route found",     // developer-facing English
  "requestId": "f3c1..."
}
```

Codes to define: `STATION_NOT_FOUND`, `STATION_CLOSED`, `NO_ROUTE`, `SAME_ORIGIN_AND_DESTINATION`, `INVALID_COORDINATES`, `RATE_LIMITED`, `UNAUTHORIZED`, `FORBIDDEN`, `VALIDATION_FAILED`, `INTERNAL_ERROR`.

---

## 9. Usage tracking (PDF section 6)

The planner service writes one `TripSearch` + `Route` per `/routes/plan` call. **Transactional**, in the same Cypher as the planning, to keep analytics honest.

```cypher
MATCH (u:User {userId: $uid})           // or (:AnonymousSession {sessionId: $sid})
MATCH (from:Station {stationId: $from}), (to:Station {stationId: $to})
CREATE (t:TripSearch {
  searchId: $searchId, at: datetime(), optimization: $opt,
  originMethod: $originMethod, hour: datetime().hour, dayOfWeek: datetime().dayOfWeek
})
CREATE (u)-[:SEARCHED]->(t)
CREATE (t)-[:FROM]->(from)
CREATE (t)-[:TO]->(to)
CREATE (r:Route { routeId: $routeId, durationSec: $dur, stopCount: $stops,
                  transferCount: $tx, estimateType: $et, fareEgp: $fare })
CREATE (t)-[:RESULTED_IN]->(r)
WITH t, r, $pathStations AS stations
UNWIND range(0, size(stations)-1) AS i
MATCH (s:Station {stationId: stations[i]})
CREATE (r)-[:PASSES_THROUGH {order: i}]->(s);
```

Then update the fast counter:

```cypher
MATCH (u:User {userId: $uid}), (s:Station)
WHERE s.stationId IN $stationIds
MERGE (u)-[r:USES_STATION]->(s)
  ON CREATE SET r.count = 1, r.lastUsedAt = datetime()
  ON MATCH  SET r.count = r.count + 1, r.lastUsedAt = datetime();
```

Analytics queries are in PDF section 6 — copy them into `AnalyticsRepository` as `@Query` methods.

**Privacy rule (PDF section 9, page 16):** GPS coords are used for the one request and are **not stored**. `TripSearch` only remembers `originMethod`, not the coordinates.

---

## 10. Testing strategy

| Level | Tool | What to test |
|---|---|---|
| Unit | JUnit + Mockito | Fare calculator, request validation, DTO mapping |
| **Cypher / algorithm** | **Testcontainers (real Neo4j)** | Each routing algorithm against a **small hand-built graph** where you know the correct answer (PDF section 8) |
| Integration | Testcontainers + RestAssured | Full HTTP flow with real Neo4j |
| Contract | OpenAPI + schemathesis (optional) | Catches breaking contract changes against the frontend |

### Example Testcontainers setup

```java
@SpringBootTest
@Testcontainers
abstract class Neo4jIntegrationTest {
    @Container
    static Neo4jContainer<?> neo4j = new Neo4jContainer<>("neo4j:5.26-community")
        .withPlugins("apoc", "graph-data-science")
        .withEnv("NEO4J_dbms_security_procedures_unrestricted", "gds.*,apoc.*")
        .withAdminPassword("test-password");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry reg) {
        reg.add("spring.neo4j.uri", neo4j::getBoltUrl);
        reg.add("spring.neo4j.authentication.username", () -> "neo4j");
        reg.add("spring.neo4j.authentication.password", () -> "test-password");
    }
}
```

**Golden rule from the PDF section 8:** every routing algorithm has a test like "on this 5-station graph, Sadat → Attaba via `FEWEST_STOPS` must return exactly `[SADAT, X, ATTABA]` in 2 hops".

---

## 11. Build phases (mirrors PDF section 12)

Each phase ends with something demonstrable. Must-haves first.

### B0. Foundation (Must — week 1)
- [ ] Neo4j running locally (section 1)
- [ ] Spring Boot project boots, connects to Neo4j (`/actuator/health` green)
- [ ] `docker-compose.yml` runs Neo4j + backend together
- [ ] Constraints and indexes created on startup (section 4)
- [ ] GitHub Actions CI: `mvn verify` with Testcontainers

**Done when:** `docker compose up` brings up Neo4j + backend, health check green, one empty `GET /api/v1/lines` returns `[]`.

### B1. Network data (Must — week 2)
- [ ] Domain entities for Station, Line, StopOnLine, DataSource, Fare (section 5)
- [ ] `SeedLoader` imports the sample Cairo network from JSON
- [ ] Repositories + `GET /lines`, `GET /lines/{id}`, `GET /stations`, `GET /stations/{id}`, `GET /fares`
- [ ] Full-text station search
- [ ] Point-based `POST /stations/nearby`

**Done when:** frontend can swap its mock handler for the real backend and all explorer pages work.

### B2. Journey planner (Must — week 3)
- [ ] `TRANSFER_TO` edges created between `StopOnLine`s at the same station
- [ ] `GraphProjectionService` builds the `transit` GDS graph on startup
- [ ] `POST /routes/plan` with `FEWEST_STOPS` (plain Cypher)
- [ ] Add `FASTEST` and `FEWEST_TRANSFERS` (GDS Dijkstra)
- [ ] Fare calculation per leg, Metro + Monorail split
- [ ] `TripSearch` + `Route` recording, dedupe by `requestId`
- [ ] Hand-built graph tests for all three algorithms

**Done when:** frontend planner works end-to-end on real backend; Playwright E2E "Sadat → Abbassia" is green.

### B3. Accounts (Should — week 4)
- [ ] `User` + `Credential` + registration + BCrypt
- [ ] JWT access + refresh cookie
- [ ] Spring Security filter + role-based routes
- [ ] Favourites, saved routes, recent searches endpoints
- [ ] Rate limit on login

### B4. Admin (Should — week 5)
- [ ] CRUD for stations, lines, transfers
- [ ] `PATCH /stations/{id}/status` triggers graph reprojection
- [ ] Fare update with audit event
- [ ] CSV / GTFS / GeoJSON importer with validation report
- [ ] Audit log endpoint

### B5. Analytics (Should / Could — week 6)
- [ ] Top stations, top trips, peak hours queries
- [ ] Per-user station usage
- [ ] GDS betweenness for "important stations"
- [ ] Closure impact (re-run routing with station excluded)

### B6. Polish (Must — week 7)
- [ ] OpenAPI published at `/v3/api-docs`
- [ ] All endpoints return the unified error format
- [ ] Logging doesn't leak coords, passwords, tokens
- [ ] README: "how to run the backend" with Neo4j Desktop + Docker options
- [ ] Load test one end-to-end route plan with k6 or JMeter

### B7. GraphRAG assistant (Experimental — parallel track)
- [ ] See `graph-plan.md` section 5 — can start as a Python PoC in `graphrag-poc/`
- [ ] Spring Boot integration behind feature flag, after B4

---

## 12. Decisions I need from you

| # | Question | My suggestion |
|---|---|---|
| 1 | Neo4j Desktop or Docker or Aura for your dev machine? | **Desktop now, Docker for final demo** |
| 2 | Maven or Gradle? | **Maven** — more tutorials, simpler for a first backend |
| 3 | GDS Community edition OK? | Yes — covers all algorithms we need |
| 4 | Where does `AnonymousSession.sessionId` come from? | A first-party cookie set by the backend on first request |
| 5 | Do we need Flyway-Neo4j for schema migrations? | No for v1, revisit if the constraint set changes often |
| 6 | Logout: revoke all refresh tokens or just this one? | Just this one; add "logout everywhere" later |

---

## References

- Neo4j Desktop download: <https://neo4j.com/download/>
- Spring Data Neo4j reference: <https://docs.spring.io/spring-data/neo4j/reference/>
- Cypher manual: <https://neo4j.com/docs/cypher-manual/current/>
- GDS algorithms catalogue: <https://neo4j.com/docs/graph-data-science/current/algorithms/>
- Spring Security docs: <https://docs.spring.io/spring-security/reference/>
- Testcontainers Neo4j: <https://java.testcontainers.org/modules/databases/neo4j/>
- springdoc-openapi: <https://springdoc.org/>
- JWT (jjwt) guide: <https://github.com/jwtk/jjwt>
