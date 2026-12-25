package eg.masar.fare;

import eg.masar.fare.dto.FareTableDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/fares")
@RequiredArgsConstructor
public class FareController {

    private final FareService fareService;

    @GetMapping
    public List<FareTableDto> list() {
        return fareService.listAll();
    }
}
