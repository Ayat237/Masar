package eg.masar.admin;

import eg.masar.admin.dto.AdminOverviewDto;
import eg.masar.admin.dto.AdminUserDto;
import eg.masar.admin.dto.InterchangeDto;
import eg.masar.admin.dto.LandmarkDto;
import eg.masar.admin.dto.PeakHourDto;
import eg.masar.admin.dto.TopStationDto;
import eg.masar.admin.dto.TopTripDto;
import eg.masar.admin.dto.UserStationUsageDto;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminController {

    private final AdminAnalyticsService analytics;
    private final AdminUserService users;

    @GetMapping("/analytics/overview")
    public AdminOverviewDto overview() {
        return analytics.overview();
    }

    @GetMapping("/analytics/stations")
    public List<TopStationDto> topStations(@RequestParam(defaultValue = "10") int limit) {
        return analytics.topStations(Math.min(Math.max(limit, 1), 50));
    }

    @GetMapping("/analytics/trips")
    public List<TopTripDto> topTrips(@RequestParam(defaultValue = "10") int limit) {
        return analytics.topTrips(Math.min(Math.max(limit, 1), 50));
    }

    @GetMapping("/analytics/peak-hours")
    public List<PeakHourDto> peakHours() {
        return analytics.peakHours();
    }

    @GetMapping("/analytics/interchanges")
    public List<InterchangeDto> busiestInterchanges(@RequestParam(defaultValue = "10") int limit) {
        return analytics.busiestInterchanges(Math.min(Math.max(limit, 1), 50));
    }

    @GetMapping("/analytics/landmarks")
    public List<LandmarkDto> landmarks(@RequestParam(defaultValue = "30") int limit) {
        return analytics.landmarks(Math.min(Math.max(limit, 1), 200));
    }

    @GetMapping("/users")
    public List<AdminUserDto> listUsers(@RequestParam(defaultValue = "100") int limit) {
        return users.list(Math.min(Math.max(limit, 1), 500));
    }

    @GetMapping("/users/{userId}")
    public AdminUserDto getUser(@PathVariable String userId) {
        return users.findById(userId);
    }

    @GetMapping("/users/{userId}/stations")
    public List<UserStationUsageDto> userStations(
            @PathVariable String userId,
            @RequestParam(defaultValue = "10") int limit) {
        return users.topStationsForUser(userId, Math.min(Math.max(limit, 1), 50));
    }
}
