package eg.masar.assistant.dto;

import java.util.List;

/** {@code station} is the one to use. The distance is a straight line, not a walk. */
public record PlaceDto(
        String id,
        String nameEn,
        String nameAr,
        String visitorStatus,
        String statusCheckedOn,
        PlaceStation station,
        int straightLineM,
        List<Source> sources
) {
    public record PlaceStation(String id, String nameEn, String nameAr) {}

    public record Source(String title, String url) {}
}
