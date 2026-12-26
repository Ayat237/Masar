package eg.masar.seed;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Benchmark-derived timing for the sample network (UNVERIFIED, dev-only).
 *
 * <p>End-to-end benchmarks supplied for this project:
 * <ul>
 *   <li>Line 1 (Helwan - New El-Marg): 79 min over 44 km, 4 min headway.</li>
 *   <li>Line 2 (Shubra El-Kheima - El Mounib): 38 min, 2.45-3 min headway.</li>
 *   <li>Line 3: 4-8 min headway depending on time of day.</li>
 *   <li>East Nile Line: ~60 min from the New Administrative Capital to eastern Cairo
 *       (that is a partial corridor, so the seeded 22-station Cairo Stadium - Justice
 *       City service uses the base speed derived from Lines 1 and 2 instead).</li>
 * </ul>
 */
public final class LineTiming {

    private static final double EARTH_RADIUS_M = 6_371_000.0;
    private static final int L1_BENCHMARK_SEC = 79 * 60;
    private static final int L2_BENCHMARK_SEC = 38 * 60;
    private static final int MIN_HOP_SEC = 30;

    /** Assumed interchange walk time; not part of the supplied benchmarks. */
    public static final int TRANSFER_WALK_SEC = 180;

    private static final double L1_SEC_PER_METRE = L1_BENCHMARK_SEC / polylineM(SampleNetwork.L1);
    private static final double L2_SEC_PER_METRE = L2_BENCHMARK_SEC / polylineM(SampleNetwork.L2);

    /**
     * ~31 km/h, derived from the Line 1 (44 km / 79 min) and Line 2 (19.3 km / 38 min)
     * benchmarks. Used for lines without a matching end-to-end benchmark.
     */
    public static final double BASE_SEC_PER_METRE = (L1_SEC_PER_METRE + L2_SEC_PER_METRE) / 2.0;

    private LineTiming() {}

    /** Average platform wait in seconds; half of the line's headway. */
    public static int headwaySec(String lineId) {
        return switch (lineId) {
            case "L1" -> 240;           // 4 min
            case "L2" -> 165;           // 2.45-3 min, midpoint 2.75 min
            case "L3" -> 360;           // 4-8 min, midpoint 6 min
            case "MRE" -> 240;          // assumed 4 min; no headway supplied for East Nile
            default -> 0;               // planned lines have no service
        };
    }

    /** Haversine distance in metres between consecutive stations of a service. */
    public static List<Double> hopDistancesM(List<SampleNetwork.StationRow> service) {
        var distances = new ArrayList<Double>(Math.max(0, service.size() - 1));
        for (int i = 1; i < service.size(); i++) {
            distances.add(distanceM(service.get(i - 1), service.get(i)));
        }
        return distances;
    }

    /** Per-hop ride times in seconds, calibrated so the whole service matches its benchmark. */
    public static List<Integer> hopTravelTimesSec(String lineId, List<SampleNetwork.StationRow> service) {
        var distances = hopDistancesM(service);
        return switch (lineId) {
            case "L1" -> allocate(L1_BENCHMARK_SEC, distances);
            case "L2" -> allocate(L2_BENCHMARK_SEC, distances);
            default -> distances.stream()
                    .map(d -> Math.max(MIN_HOP_SEC, (int) Math.round(d * BASE_SEC_PER_METRE)))
                    .toList();
        };
    }

    /** Rounded per-hop distances in metres, matching {@link #hopTravelTimesSec}. */
    public static List<Integer> hopDistanceIntsM(List<SampleNetwork.StationRow> service) {
        return hopDistancesM(service).stream().map(d -> (int) Math.round(d)).toList();
    }

    /** Backfill value for pre-existing edges with no travelTimeSec. */
    public static int estimateFromMetres(double metres) {
        return Math.max(MIN_HOP_SEC, (int) Math.round(metres * BASE_SEC_PER_METRE));
    }

    private static double polylineM(List<SampleNetwork.StationRow> service) {
        return hopDistancesM(service).stream().mapToDouble(Double::doubleValue).sum();
    }

    private static double distanceM(SampleNetwork.StationRow a, SampleNetwork.StationRow b) {
        double lat1 = Math.toRadians(a.lat());
        double lon1 = Math.toRadians(a.lon());
        double lat2 = Math.toRadians(b.lat());
        double lon2 = Math.toRadians(b.lon());
        double sinLat = Math.sin((lat2 - lat1) / 2);
        double sinLon = Math.sin((lon2 - lon1) / 2);
        double h = sinLat * sinLat + Math.cos(lat1) * Math.cos(lat2) * sinLon * sinLon;
        return 2 * EARTH_RADIUS_M * Math.asin(Math.sqrt(h));
    }

    /** Distribute totalSec proportionally to distance, using largest remainders for an exact sum. */
    private static List<Integer> allocate(int totalSec, List<Double> distances) {
        if (distances.isEmpty()) return List.of();
        double sum = distances.stream().mapToDouble(Double::doubleValue).sum();
        if (sum <= 0) return distances.stream().map(d -> Math.max(MIN_HOP_SEC, totalSec / distances.size())).toList();

        var exact = new double[distances.size()];
        var result = new int[distances.size()];
        int assigned = 0;
        for (int i = 0; i < distances.size(); i++) {
            exact[i] = totalSec * distances.get(i) / sum;
            result[i] = (int) Math.floor(exact[i]);
            assigned += result[i];
        }
        int remaining = totalSec - assigned;
        var byRemainder = new ArrayList<Integer>();
        for (int i = 0; i < distances.size(); i++) byRemainder.add(i);
        byRemainder.sort(Comparator.comparingDouble((Integer i) -> exact[i] - result[i]).reversed());
        for (int k = 0; k < remaining && k < byRemainder.size(); k++) result[byRemainder.get(k)]++;
        for (int i = 0; i < result.length; i++) result[i] = Math.max(MIN_HOP_SEC, result[i]);

        var out = new ArrayList<Integer>(result.length);
        for (int sec : result) out.add(sec);
        return out;
    }
}
