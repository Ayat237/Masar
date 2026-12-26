package eg.masar.seed;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LineTimingTest {

    @Test
    void l1AndL2MatchTheirEndToEndBenchmarks() {
        assertEquals(79 * 60, LineTiming.hopTravelTimesSec("L1", SampleNetwork.L1).stream().mapToInt(Integer::intValue).sum());
        assertEquals(38 * 60, LineTiming.hopTravelTimesSec("L2", SampleNetwork.L2).stream().mapToInt(Integer::intValue).sum());
    }

    @Test
    void baseSpeedIsAbout31KmPerHour() {
        assertEquals(31.0, 3.6 / LineTiming.BASE_SEC_PER_METRE, 0.5);
    }

    @Test
    void uncalibratedLinesGetDistanceProportionalTimes() {
        var times = LineTiming.hopTravelTimesSec("MRE", SampleNetwork.MONORAIL);
        var distances = LineTiming.hopDistanceIntsM(SampleNetwork.MONORAIL);
        assertEquals(distances.size(), times.size());
        assertTrue(times.stream().allMatch(t -> t >= 30));

        int longest = distances.indexOf(distances.stream().mapToInt(Integer::intValue).max().orElseThrow());
        int shortest = distances.indexOf(distances.stream().mapToInt(Integer::intValue).min().orElseThrow());
        assertTrue(times.get(longest) > times.get(shortest));
    }

    @Test
    void headwaysAndTransferWalkMatchTheBenchmarks() {
        assertEquals(240, LineTiming.headwaySec("L1"));
        assertEquals(165, LineTiming.headwaySec("L2"));
        assertEquals(360, LineTiming.headwaySec("L3"));
        assertEquals(240, LineTiming.headwaySec("MRE"));
        assertEquals(180, LineTiming.TRANSFER_WALK_SEC);
    }

    @Test
    void monorailHas22StationsAndTwoTimedServices() {
        assertEquals(22, SampleNetwork.MONORAIL.size());
        var mre = SampleNetwork.LINES.stream().filter(l -> l.lineId().equals("MRE")).findFirst().orElseThrow();
        assertEquals(2, mre.services().size());
        assertEquals(14, mre.services().get(0).size());
        assertEquals(22, mre.services().get(1).size());
        for (var service : mre.services()) {
            var times = LineTiming.hopTravelTimesSec("MRE", service);
            assertEquals(service.size() - 1, times.size());
            assertTrue(times.stream().allMatch(t -> t >= 30));
        }
    }

    @Test
    void l3BranchesAreTimed() {
        var l3 = SampleNetwork.LINES.stream().filter(l -> l.lineId().equals("L3")).findFirst().orElseThrow();
        for (var service : l3.services()) {
            var times = LineTiming.hopTravelTimesSec("L3", service);
            assertEquals(service.size() - 1, times.size());
            assertTrue(times.stream().allMatch(t -> t >= 30));
        }
    }
}
