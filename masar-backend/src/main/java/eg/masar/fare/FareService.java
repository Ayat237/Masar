package eg.masar.fare;

import eg.masar.fare.domain.FareBand;
import eg.masar.fare.dto.FareBandDto;
import eg.masar.fare.dto.FareTableDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FareService {

    private final FareRepository fareRepository;

    public List<FareTableDto> listAll() {
        return fareRepository.findAll().stream()
                .sorted(Comparator.comparing(ft -> ft.getMode() == null ? "" : ft.getMode()))
                .map(ft -> new FareTableDto(
                        ft.getMode(),
                        ft.getCurrency(),
                        ft.getEffectiveFrom() == null ? null : ft.getEffectiveFrom().toString(),
                        ft.getVersion(),
                        ft.getBands().stream()
                                .sorted(Comparator.comparingInt(FareBand::getMaxStations))
                                .map(b -> new FareBandDto(b.getMaxStations(), b.getPriceEgp()))
                                .toList()))
                .toList();
    }
}
