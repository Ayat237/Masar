package eg.masar.admin.dto;

public record AdminOverviewDto(
        long users,
        long admins,
        long stations,
        long lines,
        long searches,
        long routes,
        long anonymousSessions
) {}
