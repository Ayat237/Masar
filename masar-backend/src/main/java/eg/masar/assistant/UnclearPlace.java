package eg.masar.assistant;

import eg.masar.assistant.dto.PlaceDto;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * "The museum" in a question that does not say which museum, so the assistant can ask instead of guessing.
 *
 * @param kind   what it is, in the words of the landmark categories
 * @param before the question up to the word
 * @param prefix Arabic letter joined to the word, such as "ل" in "للمتحف", or empty; null in English
 * @param after  the question after the word
 */
record UnclearPlace(String kind, String before, String prefix, String after) {

    private static final Map<String, String> KINDS = Map.ofEntries(
            Map.entry("museum", "museum"), Map.entry("متحف", "museum"),
            Map.entry("mosque", "mosque"), Map.entry("جامع", "mosque"), Map.entry("مسجد", "mosque"),
            Map.entry("church", "church"), Map.entry("كنيسه", "church"),
            Map.entry("palace", "palace"), Map.entry("قصر", "palace"),
            Map.entry("garden", "garden"), Map.entry("حديقه", "garden"), Map.entry("جنينه", "garden"));
    /** How "the" is written with each joined letter. */
    private static final Map<String, String> ARABIC_THE = Map.of("ال", "", "لل", "ل", "لال", "ل", "بال", "ب", "وال", "و");
    /** "a museum" asks for ideas, but "the museum" and "to museum" mean one place. */
    private static final Set<String> BEFORE_ENGLISH = Set.of("the", "to", "from", "at", "near");

    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{M}\\p{N}\\u0640]+");
    /** Only these may follow. Anything else describes the place: "المتحف القبطي", "the museum with the mummies". */
    private static final Pattern NOT_DESCRIBED = Pattern.compile(
            "((is|on|in|at|near|close|to|علي|في|عند|جنب|جمب|قريب|قريبه|من|محطه|خط) )*"
                    + "(((which|what) (metro )?(station|stop|line)|انهي|انهو|اني|انه|اي|ايه) .*)?"
                    + "|(from|by|using|please|now|today|tomorrow|if|without|station|metro|stop|thanks"
                    + "|من|ازاي|ازي|كيف|فين|منين|اين|اقرب|اروح|اروحله|اروحلها|اوصله|اوصلها|اوصلله|اوصل|دلوقتي|الان|اليوم|النهارده|بكره"
                    + "|لو|بدون|بسرعه|مترو|المترو|بالمترو|شكرا) .*");
    /** Words around a name in answers such as "I mean the Coptic one" or "أقصد القبطي". */
    private static final Set<String> FILLER = Set.of("the", "i", "mean", "meant", "one", "it", "is", "s", "to", "of", "and", "please", "want",
            "اقصد", "قصدي", "انا", "هو", "هي", "يعني", "عايز", "عايزه", "بتاع", "بتاعه");

    /** Null when the question has no such word, or says which place it means. */
    static UnclearPlace find(String question) {
        var word = WORD.matcher(question);
        var previous = "";
        while (word.find()) {
            var text = QuestionReader.normalise(word.group());
            var prefix = arabicPrefix(text);
            var english = KINDS.containsKey(text) && BEFORE_ENGLISH.contains(previous);
            if ((english || prefix != null) && saysNoMore(question.substring(word.end()))) {
                return new UnclearPlace(kind(text), question.substring(0, word.start()), prefix, question.substring(word.end()));
            }
            previous = text;
        }
        return null;
    }

    /** The question again, now with the name of the place. */
    String with(PlaceDto place) {
        if (prefix == null) return before + place.nameEn() + after;
        var name = place.nameAr();
        return before + (prefix.equals("ل") && name.startsWith("ال") ? "ل" + name.substring(1) : prefix + name) + after;
    }

    /** The place an answer such as "Coptic Museum" or "القبطي" means, or null when it fits none or more than one. */
    static PlaceDto choose(String answer, List<PlaceDto> places) {
        var said = nameWords(answer);
        if (said.isEmpty()) return null;
        var exact = only(places, said, Set::equals);
        return exact != null ? exact : only(places, said, (name, words) -> words.stream().allMatch(w -> name.contains(w) || name.contains("ب" + w)));
    }

    private static PlaceDto only(List<PlaceDto> places, Set<String> said, BiPredicate<Set<String>, Set<String>> fits) {
        var found = places.stream().filter(p -> Stream.of(p.nameEn(), p.nameAr()).anyMatch(n -> fits.test(nameWords(n), said))).toList();
        return found.size() == 1 ? found.getFirst() : null;
    }

    private static Set<String> nameWords(String text) {
        return Stream.of(QuestionReader.normalise(text).split(" "))
                .filter(w -> !w.isEmpty() && !FILLER.contains(w) && kind(w) == null).collect(Collectors.toCollection(HashSet::new));
    }

    /** Null when the word is not a kind of place with "ال". */
    private static String arabicPrefix(String word) {
        return ARABIC_THE.entrySet().stream()
                .filter(e -> word.startsWith(e.getKey()) && KINDS.containsKey(word.substring(e.getKey().length())))
                .map(Map.Entry::getValue).findFirst().orElse(null);
    }

    private static String kind(String word) {
        if (KINDS.containsKey(word)) return KINDS.get(word);
        return ARABIC_THE.keySet().stream().filter(word::startsWith).map(the -> KINDS.get(word.substring(the.length())))
                .filter(Objects::nonNull).findFirst().orElse(null);
    }

    private static boolean saysNoMore(String rest) {
        var next = rest.stripLeading();
        return next.isEmpty() || !Character.isLetterOrDigit(next.codePointAt(0))
                || NOT_DESCRIBED.matcher(QuestionReader.normalise(next) + " ").matches();
    }
}
