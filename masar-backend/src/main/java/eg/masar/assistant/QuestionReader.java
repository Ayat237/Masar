package eg.masar.assistant;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Finds stations, lines and trips in a question with fixed rules, so trips never need Gemini. */
final class QuestionReader {

    /** @param placeId set when the name belongs to a landmark; stationId is then the station to use for it */
    record Name(String stationId, String placeId, boolean closed, String en, String ar) {}

    record Trip(String originId, String destinationId, String placeId) {}

    /** @param placeId set when the destination is a landmark */
    record Destination(String stationId, String placeId) {}

    /** A trip to something that is not one of our names. {@code originId} is null when the start is missing too. */
    record OpenTrip(String originId) {}

    /**
     * @param missingOriginTo destination of a trip question that does not say where it starts
     * @param openTrip        a trip question whose destination has to be found in another way
     * @param near            station the places must be close to
     * @param direct          station the places must be reachable from without changing lines
     * @param stationIds      every station named, in order
     */
    record Reading(Trip trip, Destination missingOriginTo, OpenTrip openTrip, String near, String direct,
                   Set<String> lineIds, Set<String> stationIds) {}

    private enum Cue { NONE, FROM, TO, NEAR }

    private record Mention(Name name, int start, int end, Cue cue, boolean calledStation) {}

    private record Match(Name name, int length, boolean toPrefix) {}

    private static final Set<String> SKIPPED = Set.of("the", "el", "al");
    private static final Set<String> STATION_WORDS = Set.of("station", "stations", "metro", "stop", "محطه", "محطات", "مترو");
    private static final Set<String> FROM = Set.of("from", "من");
    private static final Set<String> TO = Set.of("to", "towards", "الي", "ل", "لحد", "لغايه", "حتي", "ناحيه");
    private static final Set<String> NEAR = Set.of("near", "nearby", "around", "beside", "close", "next", "at",
            "قريب", "قريبه", "القريب", "القريبه", "قريبين", "قرب", "بقرب", "بالقرب", "جنب", "جمب", "بجوار", "حوالين", "حول", "عند");
    private static final Set<String> TRAVEL = Set.of("go", "get", "reach", "travel", "take", "route", "trip", "way", "ride", "come",
            "اروح", "نروح", "تروح", "يروح", "هروح", "بروح", "رايح", "رايحه", "اوصل", "نوصل", "اصل", "الوصول", "اذهب", "الذهاب",
            "اسافر", "طريق", "الطريق", "اجي", "اركب");
    private static final Pattern HOW_TO_GET_THERE = Pattern.compile(
            "\\b(how (do|can|to|should|could|would) .*\\b(get|go|reach|travel|come)|(route|way) to|(want|need) to go|take me)\\b"
                    + "|(^| )(اروح|نروح|رايح|رايحه|اوصل|نوصل|اصل|الوصول|اذهب|الذهاب|الطريق) ");
    /** Stricter: "عايز أروح مكان فيه ورد" describes a place, but "أروح المتحف إزاي" asks for the way. */
    private static final Pattern ASKS_THE_WAY = Pattern.compile(
            "\\bhow (do|can|to|should|could|would|i) .*\\b(get|go|reach|travel|come)\\b|\\b(route|way|directions) to\\b|\\btake me to\\b");
    private static final Set<String> HOW = Set.of("ازاي", "ازي", "كيف");
    /** Words around a name in answers such as "I'm at Maadi station" or "أنا في المعادي دلوقتي". */
    private static final Set<String> HERE = Set.of("i", "m", "im", "am", "in", "at", "from", "near", "by", "close", "next", "to", "my",
            "location", "is", "now", "here", "currently", "start", "starting",
            "انا", "في", "من", "عند", "جنب", "جمب", "قريب", "قريبه", "قرب", "دلوقتي", "حاليا", "موجود", "موجوده", "هنا", "مكاني", "ساكن", "ساكنه");
    /** Arabic words that can follow a landmark without being part of a longer name. */
    private static final Set<String> NOT_IN_A_NAME = Set.of("اللي", "الذي", "التي", "الان", "اليوم", "النهارده", "الخط", "الساعه");
    private static final Set<String> OTHER_WHEN_BEFORE = Set.of("grand", "new", "great", "big");
    private static final Pattern DIRECT = Pattern.compile(
            "without (a |any )?(chang|transfer|switch)|\\bno (change|transfer)|\\bdirect(ly)?\\b"
                    + "|(من غير|بدون) (ما |ان )?(ا|ن)?(تغيير|غير|بدل|تبديل)|مباشر");
    private static final Map<String, Pattern> LINES = Map.of(
            "L1", line("1|one", "first", "1|اول|واحد"),
            "L2", line("2|two", "second", "2|تاني|ثاني|اتنين"),
            "L3", line("3|three", "third", "3|تالت|ثالث|تلاته"),
            "MRE", Pattern.compile("monorail|مونوريل"));

    /** What people call two of the biggest stations. */
    private static final List<Name> NICKNAMES = List.of(
            new Name("AL_SHOHADAA", null, false, "Ramses", "رمسيس"),
            new Name("SADAT", null, false, "Tahrir", "التحرير"));

    private QuestionReader() {}

    static Reading read(String question, Collection<Name> names) {
        var text = normalise(question);
        var words = words(text);
        var mentions = mentions(words, Stream.concat(names.stream(), NICKNAMES.stream()).toList());
        var spaced = " " + text + " ";

        var lineIds = LINES.entrySet().stream().filter(e -> e.getValue().matcher(spaced).find())
                .map(Map.Entry::getKey).sorted().collect(Collectors.toCollection(LinkedHashSet::new));
        var stationIds = mentions.stream().filter(m -> m.name().placeId() == null).map(m -> m.name().stationId())
                .collect(Collectors.toCollection(LinkedHashSet::new));

        var trip = trip(words, mentions);
        if (trip != null) return new Reading(trip, null, null, null, null, lineIds, stationIds);

        var direct = DIRECT.matcher(text).find()
                ? mentions.stream().filter(m -> m.cue() != Cue.NEAR).findFirst().orElse(null) : null;
        var openTrip = direct == null && lineIds.isEmpty() ? openTrip(words, mentions, text) : null;
        var near = openTrip != null ? null : mentions.stream()
                .filter(m -> m != direct && (m.cue() == Cue.NEAR || m.cue() == Cue.NONE && m.calledStation()))
                .findFirst().orElse(null);
        var goal = direct == null && near == null && HOW_TO_GET_THERE.matcher(spaced).find() ? onlyGoal(mentions) : null;
        return new Reading(null, goal, openTrip,
                near == null ? null : near.name().stationId(), direct == null ? null : direct.name().stationId(),
                lineIds, stationIds);
    }

    /** The station in an answer to "where are you?", or null when the text is anything else, such as a new question. */
    static String readLocation(String text, Collection<Name> names) {
        var words = words(normalise(text));
        var mentions = mentions(words, Stream.concat(names.stream(), NICKNAMES.stream()).toList());
        if (mentions.size() != 1 || mentions.getFirst().cue() == Cue.TO) return null;
        var here = mentions.getFirst();
        for (int i = 0; i < words.size(); i++) {
            var inName = i >= here.start() && i < here.end();
            if (!inName && !HERE.contains(words.get(i)) && !STATION_WORDS.contains(words.get(i))) return null;
        }
        return here.name().stationId();
    }

    /** A closed place is left out: it is answered in words, so the visitor learns that before travelling. */
    private static Destination onlyGoal(List<Mention> mentions) {
        if (mentions.stream().map(m -> m.name().stationId()).distinct().count() != 1) return null;
        return mentions.stream().filter(m -> m.cue() == Cue.TO).findFirst().filter(m -> !m.name().closed())
                .map(m -> new Destination(m.name().stationId(), m.name().placeId())).orElse(null);
    }

    private static OpenTrip openTrip(List<String> words, List<Mention> mentions, String text) {
        var asksTheWay = ASKS_THE_WAY.matcher(text).find()
                || words.stream().anyMatch(HOW::contains) && words.stream().anyMatch(TRAVEL::contains);
        if (mentions.isEmpty()) return asksTheWay ? new OpenTrip(null) : null;
        if (mentions.size() > 1) return null;
        var only = mentions.getFirst();
        int next = only.end();
        while (next < words.size() && STATION_WORDS.contains(words.get(next))) next++;
        var goesOn = next < words.size() && (TO.contains(words.get(next)) || isArabic(words.get(next))
                && words.get(next).length() > 3 && words.get(next).startsWith("ل"));
        var leaves = switch (only.cue()) {
            case FROM -> goesOn || asksTheWay || words.stream().anyMatch(TO::contains);
            case NONE -> goesOn;
            // "I'm near Maadi, how do I get to ...", but not "how do I get to a museum near Maadi".
            case NEAR -> asksTheWay && words.subList(0, only.start()).stream().noneMatch(w -> TRAVEL.contains(w) || HOW.contains(w));
            case TO -> false;
        };
        return leaves ? new OpenTrip(only.name().stationId()) : null;
    }

    static boolean isArabic(String text) {
        return text.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.ARABIC);
    }

    private static Trip trip(List<String> words, List<Mention> mentions) {
        // "I'm at Maadi, how do I get to Sadat?" starts at Maadi.
        var startsNear = mentions.size() == 2 && mentions.getFirst().cue() == Cue.NEAR && mentions.getLast().cue() == Cue.TO;
        var ends = mentions.stream().filter(m -> startsNear || m.cue() != Cue.NEAR).toList();
        if (ends.size() < 2) return null;
        var from = ends.stream().filter(m -> m.cue() == Cue.FROM).findFirst().orElse(null);
        var to = ends.stream().filter(m -> m.cue() == Cue.TO).findFirst().orElse(null);
        if (from == null && to == null) {
            var between = ends.getFirst().start() > 0 && Set.of("between", "بين").contains(words.get(ends.getFirst().start() - 1));
            if (!between) return null;
            from = ends.getFirst();
            to = ends.get(1);
        } else if (to == null) {
            if (words.stream().noneMatch(TRAVEL::contains)) return null;
            var origin = from;
            to = ends.stream().filter(m -> m != origin).findFirst().orElseThrow();
        } else if (from == null) {
            var destination = to;
            from = ends.stream().filter(m -> m != destination).findFirst().orElseThrow();
        }
        // A closed place is answered in words, so the visitor learns that before travelling.
        if (from.name().closed() || to.name().closed()) return null;
        var sameStation = from.name().stationId().equals(to.name().stationId());
        if (sameStation && (from.name().placeId() != null || to.name().placeId() != null)) return null;
        return new Trip(from.name().stationId(), to.name().stationId(), to.name().placeId());
    }

    private static List<Mention> mentions(List<String> words, List<Name> names) {
        var found = new ArrayList<Mention>();
        for (int i = 0; i < words.size(); ) {
            var match = longest(words, i, names, false);
            if (match == null) match = longest(words, i, names, true);
            if (match == null) {
                i++;
                continue;
            }
            if (isAnotherPlace(words, i, i + match.length(), match.name(), names)) {
                i += match.length() + 1;
                continue;
            }
            found.add(mention(words, i, match));
            i += match.length();
        }
        return found;
    }

    /** "المتحف المصري الكبير" and "Grand Egyptian Museum" are not the Egyptian Museum. */
    private static boolean isAnotherPlace(List<String> words, int start, int end, Name name, List<Name> names) {
        if (name.placeId() == null) return false;
        if (start > 0 && OTHER_WHEN_BEFORE.contains(words.get(start - 1))) return true;
        if (end >= words.size() || !isArabic(words.get(end - 1))) return false;
        var next = words.get(end);
        return next.startsWith("ال") && next.length() > 3
                && Stream.of(NOT_IN_A_NAME, TO, NEAR, TRAVEL).noneMatch(set -> set.contains(next))
                && longest(words, end, names, false) == null;
    }

    private static Match longest(List<String> words, int start, List<Name> names, boolean allowTypo) {
        Match best = null;
        for (var name : names) {
            for (var text : List.of(name.en(), name.ar())) {
                var parts = words(normalise(text));
                if (parts.isEmpty() || start + parts.size() > words.size() || best != null && parts.size() <= best.length()) continue;
                var first = words.get(start);
                var toPrefix = arabicForms("ل", parts.getFirst()).contains(first);
                var starts = toPrefix || sameWord(first, parts.getFirst(), allowTypo)
                        || arabicForms("ب", parts.getFirst()).contains(first) || arabicForms("و", parts.getFirst()).contains(first);
                var rest = true;
                for (int k = 1; k < parts.size() && rest; k++) rest = sameWord(words.get(start + k), parts.get(k), allowTypo);
                if (starts && rest) best = new Match(name, parts.size(), toPrefix);
            }
        }
        return best;
    }

    private static Mention mention(List<String> words, int start, Match match) {
        int end = start + match.length();
        var calledStation = end < words.size() && STATION_WORDS.contains(words.get(end));
        int i = start - 1;
        while (i >= 0 && STATION_WORDS.contains(words.get(i))) {
            calledStation = true;
            i--;
        }
        var cue = Cue.NONE;
        if (match.toPrefix()) cue = Cue.TO;
        else if (i >= 0) {
            var word = words.get(i);
            // "close to X" and "قريبة من X" mean near, not to or from.
            var nearBefore = i > 0 && NEAR.contains(words.get(i - 1));
            if (NEAR.contains(word) || nearBefore && (FROM.contains(word) || TO.contains(word))) cue = Cue.NEAR;
            else if (FROM.contains(word)) cue = Cue.FROM;
            else if (TO.contains(word) || TRAVEL.contains(word)) cue = Cue.TO;
        }
        return new Mention(match.name(), start, end, cue, calledStation);
    }

    /** "ل" joined to a word that starts with "ال" becomes "لل": المعادي, للمعادي. */
    private static Set<String> arabicForms(String prefix, String word) {
        if (!isArabic(word)) return Set.of();
        return prefix.equals("ل") && word.startsWith("ال") ? Set.of("ل" + word.substring(1), prefix + word) : Set.of(prefix + word);
    }

    private static boolean sameWord(String a, String b, boolean allowTypo) {
        if (a.equals(b)) return true;
        return allowTypo && a.length() >= 5 && b.length() >= 5 && !isArabic(a) && !isArabic(b) && oneTypoApart(a, b);
    }

    /** True when one added, missing or different letter separates the words. */
    private static boolean oneTypoApart(String a, String b) {
        if (Math.abs(a.length() - b.length()) > 1) return false;
        int i = 0;
        while (i < Math.min(a.length(), b.length()) && a.charAt(i) == b.charAt(i)) i++;
        return a.substring(Math.min(a.length(), i + 1)).equals(b.substring(Math.min(b.length(), i + 1)))
                || a.substring(i).equals(b.substring(Math.min(b.length(), i + 1)))
                || a.substring(Math.min(a.length(), i + 1)).equals(b.substring(i));
    }

    /** One spelling for the common ways of writing the same Arabic word, and Western digits. */
    static String normalise(String text) {
        var plain = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase()
                .replaceAll("[\\u064B-\\u0652\\u0670\\u0640]", "")
                .replaceAll("[أإآٱ]", "ا").replace('ى', 'ي').replace('ة', 'ه').replace('ؤ', 'و').replace('ئ', 'ي');
        var digits = new StringBuilder();
        plain.chars().forEach(c -> digits.append(Character.isDigit(c) ? Character.forDigit(Character.digit(c, 10), 10) : (char) c));
        return digits.toString().replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }

    private static List<String> words(String normalised) {
        return Stream.of(normalised.split(" ")).filter(w -> !w.isEmpty() && !SKIPPED.contains(w)).toList();
    }

    private static Pattern line(String number, String ordinal, String arabic) {
        return Pattern.compile("\\blines? (" + number + ")\\b|\\b" + ordinal + " line\\b|خط (ال)?(" + arabic + ")(?!\\p{L})");
    }
}
