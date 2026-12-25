package eg.masar.line;

import eg.masar.line.dto.LineDetailDto;
import eg.masar.line.dto.LineRefDto;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/lines")
@RequiredArgsConstructor
public class LineController {

    private final LineService lineService;

    @GetMapping
    public List<LineRefDto> list() {
        return lineService.listAll();
    }

    @GetMapping("/{lineId}")
    public LineDetailDto getById(@PathVariable String lineId) {
        return lineService.getById(lineId);
    }
}
