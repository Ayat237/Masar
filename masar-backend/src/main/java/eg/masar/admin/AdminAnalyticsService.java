package eg.masar.admin;

import eg.masar.admin.dto.AdminOverviewDto;
import eg.masar.admin.dto.InterchangeDto;
import eg.masar.admin.dto.LandmarkDto;
import eg.masar.admin.dto.PeakHourDto;
import eg.masar.admin.dto.TopStationDto;
import eg.masar.admin.dto.TopTripDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class AdminAnalyticsService {

    private final Neo4jClient neo4j;

    public AdminOverviewDto overview() {
        var opt = neo4j.query("""
                OPTIONAL MATCH (u:User)   WITH count(u) AS users
                OPTIONAL MATCH (a:User {role: 'ADMIN'}) WITH users, count(a) AS admins
                OPTIONAL MATCH (s:Station) WITH users, admins, count(s) AS stations
                OPTIONAL MATCH (l:Line)   WITH users, admins, stations, count(l) AS lines
                OPTIONAL MATCH (t:TripSearch) WITH users, admins, stations, lines, count(t) AS searches
                OPTIONAL MATCH (r:Route)  WITH users, admins, stations, lines, searches, count(r) AS routes
                OPTIONAL MATCH (ses:AnonymousSession) WITH users, admins, stations, lines, searches, routes, count(ses) AS anon
                RETURN users, admins, stations, lines, searches, routes, anon
                """).fetch().one();
        if (opt.isEmpty()) return new AdminOverviewDto(0, 0, 0, 0, 0, 0, 0);
        var r = opt.get();
        return new AdminOverviewDto(
                ((Number) r.get("users")).longValue(),
                ((Number) r.get("admins")).longValue(),
                ((Number) r.get("stations")).longValue(),
                ((Number) r.get("lines")).longValue(),
                ((Number) r.get("searches")).longValue(),
                ((Number) r.get("routes")).longValue(),
                ((Number) r.get("anon")).longValue());
    }

    public List<TopStationDto> topStations(int limit) {
        return neo4j.query("""
                MATCH (t:TripSearch)-[:FROM|TO]->(s:Station)
                RETURN s.stationId AS id, s.nameEn AS nameEn, s.nameAr AS nameAr, count(t) AS c
                ORDER BY c DESC LIMIT $limit
                """)
                .bind(limit).to("limit")
                .fetch().all().stream()
                .map(r -> new TopStationDto(
                        (String) r.get("id"),
                        (String) r.get("nameEn"),
                        (String) r.get("nameAr"),
                        ((Number) r.get("c")).longValue()))
                .toList();
    }

    public List<TopTripDto> topTrips(int limit) {
        return neo4j.query("""
                MATCH (t:TripSearch)-[:FROM]->(a:Station)
                MATCH (t)-[:TO]->(b:Station)
                WITH a, b, count(t) AS c
                ORDER BY c DESC LIMIT $limit
                RETURN a.stationId AS fromId, a.nameEn AS fromEn, a.nameAr AS fromAr,
                       b.stationId AS toId,   b.nameEn AS toEn,   b.nameAr AS toAr,
                       c
                """)
                .bind(limit).to("limit")
                .fetch().all().stream()
                .map(r -> new TopTripDto(
                        (String) r.get("fromId"),
                        (String) r.get("fromEn"),
                        (String) r.get("fromAr"),
                        (String) r.get("toId"),
                        (String) r.get("toEn"),
                        (String) r.get("toAr"),
                        ((Number) r.get("c")).longValue()))
                .toList();
    }

    public List<PeakHourDto> peakHours() {
        return neo4j.query("""
                MATCH (t:TripSearch)
                WITH t.hour AS hour, t.dayOfWeek AS dow, count(*) AS c
                RETURN hour, dow, c
                ORDER BY dow ASC, hour ASC
                """)
                .fetch().all().stream()
                .map(r -> new PeakHourDto(
                        toInt(r.get("hour")),
                        toInt(r.get("dow")),
                        ((Number) r.get("c")).longValue()))
                .toList();
    }

    public List<InterchangeDto> busiestInterchanges(int limit) {
        return neo4j.query("""
                MATCH (s:Station)<-[:AT_STATION]-(:StopOnLine)<-[:HAS_STOP]-(l:Line)
                WITH s, count(DISTINCT l) AS lineCount
                WHERE lineCount > 1
                OPTIONAL MATCH (r:Route)-[:PASSES_THROUGH]->(s)
                WITH s, lineCount, count(r) AS routeCount
                RETURN s.stationId AS id, s.nameEn AS nameEn, s.nameAr AS nameAr,
                       lineCount, routeCount
                ORDER BY routeCount DESC, lineCount DESC
                LIMIT $limit
                """)
                .bind(limit).to("limit")
                .fetch().all().stream()
                .map(r -> new InterchangeDto(
                        (String) r.get("id"),
                        (String) r.get("nameEn"),
                        (String) r.get("nameAr"),
                        ((Number) r.get("lineCount")).longValue(),
                        ((Number) r.get("routeCount")).longValue()))
                .toList();
    }

    public List<LandmarkDto> landmarks(int limit) {
        return neo4j.query("""
                MATCH (l:Landmark)
                OPTIONAL MATCH (l)<-[near:NEAR]-(s:Station)
                WITH l, collect({station: s, dist: near.distanceM, main: coalesce(near.main, false)}) AS near
                WITH l, near, size([x IN near WHERE x.station IS NOT NULL]) AS stationCount
                WITH l, stationCount,
                     head([x IN near WHERE x.main = true | x]) AS mainOne,
                     head([x IN near WHERE x.station IS NOT NULL | x]) AS firstOne
                WITH l, stationCount, coalesce(mainOne, firstOne) AS chosen
                RETURN l.landmarkId AS id, l.nameEn AS nameEn, l.nameAr AS nameAr,
                       l.visitorStatus AS visitorStatus, stationCount,
                       chosen.station.stationId AS stationId,
                       chosen.station.nameEn   AS stationNameEn,
                       chosen.station.nameAr   AS stationNameAr,
                       chosen.dist             AS distanceM
                ORDER BY stationCount DESC, nameEn ASC
                LIMIT $limit
                """)
                .bind(limit).to("limit")
                .fetch().all().stream()
                .map(r -> new LandmarkDto(
                        (String) r.get("id"),
                        (String) r.get("nameEn"),
                        (String) r.get("nameAr"),
                        (String) r.get("stationId"),
                        (String) r.get("stationNameEn"),
                        (String) r.get("stationNameAr"),
                        r.get("distanceM") == null ? null : ((Number) r.get("distanceM")).intValue(),
                        (String) r.get("visitorStatus"),
                        ((Number) r.get("stationCount")).longValue()))
                .toList();
    }

    private static int toInt(Object v) {
        return v == null ? 0 : ((Number) v).intValue();
    }
}
