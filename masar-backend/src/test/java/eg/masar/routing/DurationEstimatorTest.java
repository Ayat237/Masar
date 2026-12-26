package eg.masar.routing;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class DurationEstimatorTest {

    @Test
    void addsRideWaitAndInterchangeWalk() {
        // 2 ride hops of 120s, one transfer walk of 180s; board L1 (240s headway) then L2 (165s).
        var estimate = DurationEstimator.compute(
                List.of(120, 120, 180, 110),
                List.of(240, 165));
        assertEquals(120 + 120 + 180 + 110 + 120 + 83, estimate.durationSec());
        assertEquals("ESTIMATED", estimate.estimateType());
    }

    @Test
    void returnsTopologyOnlyWhenAnyTimingIsMissing() {
        assertEquals("TOPOLOGY_ONLY", DurationEstimator.compute(Arrays.asList(120, null), List.of(240)).estimateType());
        assertNull(DurationEstimator.compute(Arrays.asList(120, null), List.of(240)).durationSec());
        assertNull(DurationEstimator.compute(List.of(120), Arrays.asList(240, null)).durationSec());
        assertNull(DurationEstimator.compute(List.of(), List.of(240)).durationSec());
    }
}
