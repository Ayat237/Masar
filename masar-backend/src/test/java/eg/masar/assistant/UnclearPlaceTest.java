package eg.masar.assistant;

import eg.masar.assistant.dto.PlaceDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class UnclearPlaceTest {

    private static final PlaceDto COPTIC = place("COPTIC_MUSEUM", "Coptic Museum", "المتحف القبطي");
    private static final PlaceDto ISLAMIC = place("ISLAMIC_ART_MUSEUM", "Museum of Islamic Art", "متحف الفن الإسلامي");
    private static final List<PlaceDto> MUSEUMS = List.of(COPTIC, ISLAMIC,
            place("EGYPTIAN_MUSEUM", "Egyptian Museum", "المتحف المصري"),
            place("MODERN_EGYPTIAN_ART_MUSEUM", "Museum of Modern Egyptian Art", "متحف الفن المصري الحديث"),
            place("UMM_KULTHUM_MUSEUM", "Umm Kulthum Museum", "متحف أم كلثوم"),
            place("MANIAL_PALACE", "Manial Palace and Museum", "قصر الأمير محمد علي بالمنيل"));

    private static PlaceDto place(String id, String en, String ar) {
        return new PlaceDto(id, en, ar, null, null, null, 0, List.of());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "اي اقرب محطة للمتحف|museum",
            "إيه أقرب محطة للمُتحف؟|museum",
            "ازاي اروح المتحف من المعادي|museum",
            "المتحف|museum",
            "المتحف في انهي محطة؟|museum",
            "المتحف قريب من محطة إيه؟|museum",
            "أنا في المتحف، ازاي اروح المعادي؟|museum",
            "فين الجامع؟|mosque",
            "عايز اروح المسجد|mosque",
            "أقرب محطة للكنيسة|church",
            "ازاي اوصل للقصر من السادات|palace",
            "أروح الحديقة إزاي؟|garden",
            "What is the nearest station to the museum?|museum",
            "How can I get to the museum from Maadi?|museum",
            "how to go to museum|museum",
            "Which line is the museum on?|museum",
            "Where the mosque is|mosque",
            "I'm at the church, how do I get to Sadat?|church",
            "How do I get to the palace without changing lines?|palace"})
    void seesThatThePlaceHasNoName(String question, String kind) {
        assertEquals(kind, UnclearPlace.find(question).kind());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "اقرب محطة للمتحف المصري", "المتحف المصري الكبير", "ازاي اروح المتحف الاسلامي", "الجامع الأزهر فين؟", "الكنيسة المعلقة",
            "المتحف اللي فيه المومياوات", "المتحف القريب من السادات", "عايز اروح متحف", "إيه المتاحف القريبة من السادات؟",
            "محطة الجامعة الأمريكية", "ازاي اروح جامعة القاهرة", "قصر عابدين", "ازاي اروح الأقصر",
            "How do I get to the Egyptian Museum?", "the Museum of Islamic Art", "the museum with the mummies", "the museum near Sadat",
            "the museum in Tahrir", "the museum which has mummies", "Which museums are near Line 2?", "a museum near Sadat",
            "nearest station to a museum", "the museums on Line 2", "How do I get to Fattah El Aleem Mosque?", "How do I get from Sadat to Maadi?", "؟؟؟"})
    void leavesOtherQuestionsAlone(String question) {
        assertNull(UnclearPlace.find(question));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "اي اقرب محطة للمتحف|اي اقرب محطة للمتحف القبطي|اي اقرب محطة لمتحف الفن الإسلامي",
            "ازاي اروح المتحف من المعادي؟|ازاي اروح المتحف القبطي من المعادي؟|ازاي اروح متحف الفن الإسلامي من المعادي؟",
            "المتحف|المتحف القبطي|متحف الفن الإسلامي",
            "How do I get to the museum from Maadi?|How do I get to the Coptic Museum from Maadi?|How do I get to the Museum of Islamic Art from Maadi?"})
    void putsTheNameInTheQuestion(String question, String coptic, String islamic) {
        assertEquals(coptic, UnclearPlace.find(question).with(COPTIC));
        assertEquals(islamic, UnclearPlace.find(question).with(ISLAMIC));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "القبطي|COPTIC_MUSEUM", "أقصد المتحف القبطي|COPTIC_MUSEUM", "the Coptic one|COPTIC_MUSEUM",
            "المصري|EGYPTIAN_MUSEUM", "Egyptian museum please|EGYPTIAN_MUSEUM", "المتحف الاسلامى|ISLAMIC_ART_MUSEUM",
            "Islamic|ISLAMIC_ART_MUSEUM", "أم كلثوم|UMM_KULTHUM_MUSEUM", "المنيل|MANIAL_PALACE", "modern art|MODERN_EGYPTIAN_ART_MUSEUM"})
    void understandsShortAnswers(String answer, String id) {
        assertEquals(id, UnclearPlace.choose(answer, MUSEUMS).id());
    }

    /** The buttons on the website send these texts. */
    @Test
    void understandsEveryFullName() {
        for (var museum : MUSEUMS) {
            assertEquals(museum, UnclearPlace.choose(museum.nameEn(), MUSEUMS));
            assertEquals(museum, UnclearPlace.choose(museum.nameAr(), MUSEUMS));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"the museum", "المتحف المصري الكبير", "متحف الفن", "How do I get to the Coptic Museum from Maadi?", "What is near Sadat?", "؟"})
    void otherTextIsNotAChoice(String text) {
        assertNull(UnclearPlace.choose(text, MUSEUMS));
    }
}
