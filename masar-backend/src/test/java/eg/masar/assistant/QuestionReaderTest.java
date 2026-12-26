package eg.masar.assistant;

import eg.masar.assistant.QuestionReader.Name;
import eg.masar.assistant.QuestionReader.Reading;
import eg.masar.assistant.QuestionReader.Trip;
import eg.masar.seed.SampleNetwork;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class QuestionReaderTest {

    private static final List<Name> NAMES = Stream.concat(
            SampleNetwork.LINES.stream().flatMap(l -> l.services().stream()).flatMap(List::stream).distinct()
                    .map(s -> new Name(SampleNetwork.stationId(s.en()), null, false, s.en(), s.ar())),
            Stream.of(
                    new Name("SADAT", "EGYPTIAN_MUSEUM", false, "Egyptian Museum", "المتحف المصري"),
                    new Name("OPERA", "CAIRO_OPERA_HOUSE", false, "Cairo Opera House", "دار الأوبرا المصرية"),
                    new Name("SAAD_ZAGHLOUL", "BEIT_EL_UMMA", false, "Beit El-Umma", "بيت الأمة"),
                    new Name("DOKKI", "ORMAN_GARDEN", true, "Orman Garden", "حديقة الأورمان"))).toList();

    private static Reading read(String question) {
        return QuestionReader.read(question, NAMES);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "How do I get from Sadat to Abbassia?|SADAT|ABBASSIA",
            "How do I get to Abbassia from Sadat station?|SADAT|ABBASSIA",
            "sadat to abbasia|SADAT|ABBASSIA",
            "Ataba to El-Marg please|ATTABA|EL_MARG",
            "the route between Maadi and Dokki|MAADI|DOKKI",
            "Can I go from Maadi to Sadat without changing?|MAADI|SADAT",
            "from Helwan University to Helwan|HELWAN_UNIVERSITY|HELWAN",
            "كيف أصل من السادات إلى العباسية؟|SADAT|ABBASSIA",
            "أروح المعادي إزاي من العتبة؟|ATTABA|MAADI",
            "من المعادى للعتبه|MAADI|ATTABA",
            "عايز أروح من محطة رمسيس لحد حلوان|AL_SHOHADAA|HELWAN",
            "من مار جرجس لـ المعادي|MAR_GIRGIS|MAADI",
            "الطريق بين الدقي والسادات|DOKKI|SADAT"})
    void findsTrips(String question, String from, String to) {
        assertEquals(new Trip(from, to, null), read(question).trip());
    }

    @Test
    void aLandmarkCanBeTheDestination() {
        assertEquals(new Trip("MAADI", "SADAT", "EGYPTIAN_MUSEUM"), read("How do I get to the Egyptian Museum from Maadi?").trip());
        assertEquals(new Trip("MAADI", "SADAT", "EGYPTIAN_MUSEUM"), read("أروح المتحف المصري إزاي من المعادي؟").trip());
    }

    @Test
    void aClosedLandmarkIsAnsweredInWordsInstead() {
        assertNull(read("How do I get from Maadi to Orman Garden?").trip());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "How do I get to Abbassia?|ABBASSIA", "I want to go to Maadi|MAADI", "عايز أروح المعادي|MAADI", "إزاي أوصل للعباسية؟|ABBASSIA",
            "How can I reach Dokki station?|DOKKI", "ازاي اروح محطة المعادي|MAADI"})
    void asksWhereTheTripStarts(String question, String to) {
        assertEquals(to, read(question).missingOriginTo());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Which places are listed near Sadat metro station?|SADAT",
            "What can I see close to Mar Girgis?|MAR_GIRGIS",
            "What is next to the Egyptian Museum?|SADAT",
            "إيه الأماكن اللي قريبة من محطة مترو مار جرجس؟|MAR_GIRGIS",
            "لو نزلت محطة باب الشعرية، إيه المعالم القريبة مني؟|BAB_EL_SHAARIA",
            "ايه اللي جنب العتبة|ATTABA"})
    void findsTheStationToSearchNear(String question, String station) {
        var reading = read(question);
        assertEquals(station, reading.near());
        assertNull(reading.trip());
        assertNull(reading.missingOriginTo());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Which old churches can I reach from Maadi without changing lines?",
            "museums with no changes from maadi",
            "إيه المتاحف اللي أقدر أوصلها من المعادي من غير ما أغير؟",
            "كنايس أروحها من المعادي بدون تغيير الخط"})
    void findsTheStationToReachDirectlyFrom(String question) {
        var reading = read(question);
        assertEquals("MAADI", reading.direct());
        assertNull(reading.trip());
        assertNull(reading.near());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Museums on Line 2|L2", "places near the third line|L3", "line one landmarks|L1",
            "إيه كل المعالم اللي ليها محطة قريبة على الخط التالت للمترو؟|L3", "الخط ٢|L2", "محطات الخط الأول|L1", "the monorail|MRE"})
    void findsLines(String question, String line) {
        assertEquals(Set.of(line), read(question).lineIds());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Where can I watch a ballet or a live classical music performance on Gezira Island?",
            "Tell me about the Cairo Opera House",
            "عايز أزور بيت الزعيم سعد زغلول وأشوف حاجاته الشخصية، أروح فين؟",
            "Where is a garden in Giza?",
            "How many lines are there?",
            "؟؟؟"})
    void addsNoConditionWhenNoneWasAskedFor(String question) {
        var reading = read(question);
        assertNull(reading.trip());
        assertNull(reading.missingOriginTo());
        assertNull(reading.near());
        assertNull(reading.direct());
        assertEquals(Set.of(), reading.lineIds());
    }

    @Test
    void everyStationIsFoundByItsOwnName() {
        for (var name : NAMES.stream().filter(n -> n.placeId() == null).toList()) {
            assertEquals(Set.of(name.stationId()), read("Which lines stop at " + name.en() + "?").stationIds());
            assertEquals(Set.of(name.stationId()), read("ما الخطوط التي تمر بمحطة " + name.ar() + "؟").stationIds());
        }
    }
}
