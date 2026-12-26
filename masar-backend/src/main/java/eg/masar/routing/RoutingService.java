package eg.masar.routing;

import eg.masar.common.ApiException;
import eg.masar.common.ErrorCode;
import eg.masar.routing.dto.OriginMethod;
import eg.masar.routing.dto.RoutePlanRequest;
import eg.masar.routing.dto.RoutePlanResponse;
import eg.masar.station.StationQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RoutingService {

    private final StationQueryService stations;
    private final PathFinder pathFinder;
    private final LegBuilder legBuilder;
    private final FareCalculator fareCalculator;
    private final UsageRecorder usageRecorder;
    private final DurationEstimator durationEstimator;

    public RoutePlanResponse plan(RoutePlanRequest req, String authenticatedUserId) {
        if (req.originStationId().equals(req.destinationStationId())) {
            throw ApiException.badRequest(ErrorCode.SAME_ORIGIN_AND_DESTINATION,
                    "Origin and destination are the same");
        }

        for (var id : List.of(req.originStationId(), req.destinationStationId())) {
            if (!"OPEN".equals(stations.findById(id).status())) {
                throw ApiException.conflict(ErrorCode.STATION_CLOSED, "Station is not open: " + id);
            }
        }

        var pathResult = pathFinder.find(req.originStationId(), req.destinationStationId(), req.optimization());
        if (pathResult.isEmpty()) {
            throw ApiException.notFound(ErrorCode.NO_ROUTE,
                    "No route from %s to %s".formatted(req.originStationId(), req.destinationStationId()));
        }

        var dedupedPath = pathFinder.dedupeConsecutiveStations(pathResult.steps());
        var legs = legBuilder.build(dedupedPath);
        if (legs.isEmpty()) {
            throw ApiException.notFound(ErrorCode.NO_ROUTE, "Path too short to form a route");
        }

        int transferCount = Math.max(0, legs.size() - 1);
        int stopCount = Math.max(0, legs.stream().mapToInt(l -> l.stops().size()).sum() - legs.size());
        var fare = fareCalculator.compute(legs);

        var estimate = durationEstimator.estimate(dedupedPath, legs);
        var estimateType = estimate.estimateType();
        Integer durationSec = estimate.durationSec();

        var routeId = usageRecorder.record(
                req.originStationId(), req.destinationStationId(),
                req.optimization(), req.originMethod() == null ? OriginMethod.MANUAL : req.originMethod(),
                authenticatedUserId, req.sessionId(), req.requestId(),
                legs, durationSec, stopCount, transferCount, estimateType, fare);

        return new RoutePlanResponse(
                routeId,
                req.optimization(),
                pathResult.applied(),
                estimateType,
                durationSec,
                stopCount,
                transferCount,
                legs,
                fare,
                Instant.now());
    }
}
