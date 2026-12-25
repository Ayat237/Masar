package eg.masar.line.dto;

import eg.masar.line.domain.Line;

public record LineRefDto(
        String id,
        String nameEn,
        String nameAr,
        String badge,
        String color,
        String mode,
        String status
) {
    public static LineRefDto from(Line line) {
        return new LineRefDto(
                line.getLineId(),
                line.getNameEn(),
                line.getNameAr(),
                line.getBadge(),
                line.getColor(),
                line.getMode(),
                line.getStatus()
        );
    }
}
