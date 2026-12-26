package eg.masar.admin;

import eg.masar.admin.dto.AdminUserDto;
import eg.masar.admin.dto.UserStationUsageDto;
import eg.masar.common.ApiException;
import eg.masar.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class AdminUserService {

    private final Neo4jClient neo4j;

    public List<AdminUserDto> list(int limit) {
        return neo4j.query("""
                MATCH (u:User)
                OPTIONAL MATCH (u)-[:HAS_CREDENTIAL]->(c:Credential)
                OPTIONAL MATCH (u)-[:SEARCHED]->(t:TripSearch)
                OPTIONAL MATCH (u)-[:FAVORITE]->(fav:Station)
                OPTIONAL MATCH (u)-[:SAVED]->(sr:Route)
                WITH u, c, count(DISTINCT t) AS searches, count(DISTINCT fav) AS favs, count(DISTINCT sr) AS saved
                RETURN u.userId AS userId, u.name AS name, u.email AS email, u.role AS role,
                       u.language AS language, u.createdAt AS createdAt, c.lastLoginAt AS lastLoginAt,
                       searches, favs, saved
                ORDER BY u.createdAt DESC
                LIMIT $limit
                """)
                .bind(limit).to("limit")
                .fetch().all().stream()
                .map(AdminUserService::toUser)
                .toList();
    }

    public AdminUserDto findById(String userId) {
        var opt = neo4j.query("""
                MATCH (u:User {userId: $uid})
                OPTIONAL MATCH (u)-[:HAS_CREDENTIAL]->(c:Credential)
                OPTIONAL MATCH (u)-[:SEARCHED]->(t:TripSearch)
                OPTIONAL MATCH (u)-[:FAVORITE]->(fav:Station)
                OPTIONAL MATCH (u)-[:SAVED]->(sr:Route)
                RETURN u.userId AS userId, u.name AS name, u.email AS email, u.role AS role,
                       u.language AS language, u.createdAt AS createdAt, c.lastLoginAt AS lastLoginAt,
                       count(DISTINCT t) AS searches, count(DISTINCT fav) AS favs, count(DISTINCT sr) AS saved
                """)
                .bind(userId).to("uid")
                .fetch().one();
        return opt.map(AdminUserService::toUser)
                .orElseThrow(() -> ApiException.notFound(ErrorCode.USER_NOT_FOUND, "User not found: " + userId));
    }

    public List<UserStationUsageDto> topStationsForUser(String userId, int limit) {
        return neo4j.query("""
                MATCH (:User {userId: $uid})-[r:USES_STATION]->(s:Station)
                RETURN s.stationId AS id, s.nameEn AS nameEn, s.nameAr AS nameAr,
                       r.count AS c, r.lastUsedAt AS lastUsedAt
                ORDER BY r.count DESC, r.lastUsedAt DESC
                LIMIT $limit
                """)
                .bindAll(Map.of("uid", userId, "limit", limit))
                .fetch().all().stream()
                .map(r -> new UserStationUsageDto(
                        (String) r.get("id"),
                        (String) r.get("nameEn"),
                        (String) r.get("nameAr"),
                        r.get("c") == null ? 0L : ((Number) r.get("c")).longValue(),
                        toInstant(r.get("lastUsedAt"))))
                .toList();
    }

    private static AdminUserDto toUser(Map<String, Object> r) {
        return new AdminUserDto(
                (String) r.get("userId"),
                (String) r.get("name"),
                (String) r.get("email"),
                (String) r.get("role"),
                (String) r.get("language"),
                toInstant(r.get("createdAt")),
                toInstant(r.get("lastLoginAt")),
                ((Number) r.get("searches")).longValue(),
                ((Number) r.get("favs")).longValue(),
                ((Number) r.get("saved")).longValue());
    }

    private static java.time.Instant toInstant(Object v) {
        if (v == null) return null;
        if (v instanceof ZonedDateTime z) return z.toInstant();
        if (v instanceof java.time.OffsetDateTime o) return o.toInstant();
        if (v instanceof java.time.Instant i) return i;
        return null;
    }
}
