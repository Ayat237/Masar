package eg.masar.assistant.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param goingTo         optional: where the visitor wanted to go when the last reply was ASK_ORIGIN
 * @param unclearQuestion optional: the last question when its reply was ASK_WHICH
 */
public record AskRequest(@NotBlank @Size(max = 300) String question, @Valid GoingTo goingTo, @Size(max = 300) String unclearQuestion) {

    /** @param placeId optional: the landmark at that station */
    public record GoingTo(@NotBlank String stationId, String placeId) {}
}
