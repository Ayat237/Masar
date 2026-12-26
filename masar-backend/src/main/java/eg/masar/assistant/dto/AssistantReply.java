package eg.masar.assistant.dto;

import eg.masar.routing.dto.RoutePlanResponse;
import eg.masar.station.dto.StationDto;

import java.util.List;

/**
 * @param text     written by Gemini, so the page must show it as plain text; null when Gemini wrote nothing
 * @param stations stations named in the question
 */
public record AssistantReply(
        Kind kind,
        String text,
        RoutePlanResponse route,
        List<PlaceDto> places,
        List<StationDto> stations
) {
    public enum Kind {
        /** A trip between two stations, from the route planner. */
        ROUTE,
        /** A trip question without a start. {@code stations} has the destination, {@code places} its landmark if there is one. */
        ASK_ORIGIN,
        /** The question says only "the museum". {@code places} has the ones it can mean. */
        ASK_WHICH,
        ANSWER,
        /** Places were found, but Gemini could not write an answer. */
        PLACES,
        UNKNOWN
    }
}
