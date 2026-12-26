package eg.masar.seed;

import java.util.List;

/**
 * Mirrors frontend/src/mocks/network.ts. Names, order and coordinates are
 * UNVERIFIED sample data; every seeded node is tagged with DataSource SAMPLE.
 */
public final class SampleNetwork {

    public record StationRow(String en, String ar, double lat, double lon) {}

    public record LineSeed(
            String lineId, String nameEn, String nameAr, String badge,
            String color, String mode, String status,
            String fareMode, List<List<StationRow>> services) {}

    public record FareBandSeed(int maxStations, int priceEgp) {}

    public record FareTableSeed(String mode, String effectiveFrom, String version, List<FareBandSeed> bands) {}

    private SampleNetwork() {}

    public static String stationId(String en) {
        return en.toUpperCase().replaceAll("[^A-Z0-9]+", "_").replaceAll("^_|_$", "");
    }

    public static String stopOnLineId(String lineId, String en) {
        return lineId + "_" + stationId(en);
    }

    public static final List<StationRow> L1 = List.of(
            new StationRow("Helwan", "حلوان", 29.849, 31.3342),
            new StationRow("Ain Helwan", "عين حلوان", 29.8626, 31.3249),
            new StationRow("Helwan University", "جامعة حلوان", 29.8694, 31.32),
            new StationRow("Wadi Hof", "وادي حوف", 29.8791, 31.3136),
            new StationRow("Hadayek Helwan", "حدائق حلوان", 29.8971, 31.3039),
            new StationRow("El Maasara", "المعصرة", 29.9061, 31.2995),
            new StationRow("Tora El Asmant", "طرة الأسمنت", 29.926, 31.2876),
            new StationRow("Kozzika", "كوتسيكا", 29.9363, 31.2818),
            new StationRow("Tora El Balad", "طرة البلد", 29.9468, 31.273),
            new StationRow("Sakanat El Maadi", "ثكنات المعادي", 29.953, 31.263),
            new StationRow("Maadi", "المعادي", 29.9603, 31.2577),
            new StationRow("Hadayek El Maadi", "حدائق المعادي", 29.9701, 31.2506),
            new StationRow("Dar El Salam", "دار السلام", 29.9821, 31.2422),
            new StationRow("El Zahraa", "الزهراء", 29.9955, 31.2312),
            new StationRow("Mar Girgis", "مار جرجس", 30.0061, 31.2296),
            new StationRow("El Malek El Saleh", "الملك الصالح", 30.0177, 31.2311),
            new StationRow("Al Sayeda Zeinab", "السيدة زينب", 30.0293, 31.2354),
            new StationRow("Saad Zaghloul", "سعد زغلول", 30.037, 31.2383),
            new StationRow("Sadat", "السادات", 30.0444, 31.2356),
            new StationRow("Nasser", "جمال عبد الناصر", 30.0535, 31.2387),
            new StationRow("Orabi", "أحمد عرابي", 30.0575, 31.2425),
            new StationRow("Al Shohadaa", "الشهداء", 30.061, 31.246),
            new StationRow("Ghamra", "غمرة", 30.069, 31.2646),
            new StationRow("El Demerdash", "الدمرداش", 30.0773, 31.2778),
            new StationRow("Manshiet El Sadr", "منشية الصدر", 30.082, 31.2875),
            new StationRow("Kobri El Qobba", "كوبري القبة", 30.0872, 31.2941),
            new StationRow("Hammamat El Qobba", "حمامات القبة", 30.0912, 31.2989),
            new StationRow("Saray El Qobba", "سراي القبة", 30.0979, 31.3046),
            new StationRow("Hadayeq El Zaitoun", "حدائق الزيتون", 30.1059, 31.3105),
            new StationRow("Helmeyet El Zaitoun", "حلمية الزيتون", 30.1133, 31.314),
            new StationRow("El Matareyya", "المطرية", 30.1213, 31.3137),
            new StationRow("Ain Shams", "عين شمس", 30.1311, 31.3191),
            new StationRow("Ezbet El Nakhl", "عزبة النخل", 30.1393, 31.3244),
            new StationRow("El Marg", "المرج", 30.1521, 31.3357),
            new StationRow("New El Marg", "المرج الجديدة", 30.1636, 31.3383)
    );

    public static final List<StationRow> L2 = List.of(
            new StationRow("Shubra El Kheima", "شبرا الخيمة", 30.1224, 31.2446),
            new StationRow("Kolleyyet El Zeraa", "كلية الزراعة", 30.1137, 31.2487),
            new StationRow("Mezallat", "المظلات", 30.1042, 31.2456),
            new StationRow("Khalafawy", "الخلفاوي", 30.0979, 31.2454),
            new StationRow("St. Teresa", "سانت تريزا", 30.088, 31.2455),
            new StationRow("Rod El Farag", "روض الفرج", 30.0806, 31.2454),
            new StationRow("Masarra", "مسرة", 30.0709, 31.2451),
            new StationRow("Al Shohadaa", "الشهداء", 30.061, 31.246),
            new StationRow("Attaba", "العتبة", 30.0524, 31.2468),
            new StationRow("Mohamed Naguib", "محمد نجيب", 30.0453, 31.2442),
            new StationRow("Sadat", "السادات", 30.0444, 31.2356),
            new StationRow("Opera", "الأوبرا", 30.0419, 31.225),
            new StationRow("Dokki", "الدقي", 30.0384, 31.2122),
            new StationRow("El Bohoth", "البحوث", 30.0358, 31.2002),
            new StationRow("Cairo University", "جامعة القاهرة", 30.026, 31.2011),
            new StationRow("Faisal", "فيصل", 30.0174, 31.2039),
            new StationRow("Giza", "الجيزة", 30.0107, 31.2071),
            new StationRow("Omm El Masryeen", "أم المصريين", 30.0057, 31.2081),
            new StationRow("Sakiat Mekky", "ساقية مكي", 29.9955, 31.2087),
            new StationRow("El Mounib", "المنيب", 29.9814, 31.2123)
    );

    public static final List<StationRow> L3_TRUNK = List.of(
            new StationRow("Adly Mansour", "عدلي منصور", 30.1465, 31.4214),
            new StationRow("El Haykestep", "الهايكستب", 30.1439, 31.4047),
            new StationRow("Omar Ibn El Khattab", "عمر بن الخطاب", 30.1404, 31.3943),
            new StationRow("Qubaa", "قباء", 30.1348, 31.3837),
            new StationRow("Hisham Barakat", "هشام بركات", 30.1309, 31.3729),
            new StationRow("El Nozha", "النزهة", 30.128, 31.3601),
            new StationRow("Nadi El Shams", "نادي الشمس", 30.1255, 31.3489),
            new StationRow("Alf Maskan", "ألف مسكن", 30.119, 31.3402),
            new StationRow("Heliopolis", "هليوبوليس", 30.1083, 31.3382),
            new StationRow("Haroun", "هارون", 30.1014, 31.333),
            new StationRow("Al Ahram", "الأهرام", 30.0917, 31.3263),
            new StationRow("Koleyet El Banat", "كلية البنات", 30.0838, 31.329),
            new StationRow("Cairo Stadium", "إستاد القاهرة", 30.0729, 31.317),
            new StationRow("Fair Zone", "أرض المعارض", 30.0733, 31.301),
            new StationRow("Abbassia", "العباسية", 30.072, 31.2834),
            new StationRow("Abdou Pasha", "عبده باشا", 30.0648, 31.2747),
            new StationRow("El Geish", "الجيش", 30.0618, 31.2669),
            new StationRow("Bab El Shaaria", "باب الشعرية", 30.054, 31.2558),
            new StationRow("Attaba", "العتبة", 30.0524, 31.2468),
            new StationRow("Nasser", "جمال عبد الناصر", 30.0535, 31.2387),
            new StationRow("Maspero", "ماسبيرو", 30.0557, 31.2321),
            new StationRow("Safaa Hegazy", "صفاء حجازي", 30.0622, 31.2232),
            new StationRow("Kit Kat", "الكيت كات", 30.0666, 31.213)
    );

    public static final List<StationRow> L3_NORTH = List.of(
            new StationRow("Sudan", "السودان", 30.07, 31.2047),
            new StationRow("Imbaba", "إمبابة", 30.0758, 31.2075),
            new StationRow("El Bohy", "البوهي", 30.0821, 31.2105),
            new StationRow("El Qawmia", "القومية العربية", 30.0932, 31.209),
            new StationRow("Ring Road", "الطريق الدائري", 30.0964, 31.1997),
            new StationRow("Rod El Farag Corridor", "محور روض الفرج", 30.1019, 31.1843)
    );

    public static final List<StationRow> L3_SOUTH = List.of(
            new StationRow("Tawfikia", "التوفيقية", 30.0653, 31.2025),
            new StationRow("Wadi El Nil", "وادي النيل", 30.0584, 31.2011),
            new StationRow("Gamaet El Dowal", "جامعة الدول العربية", 30.0508, 31.1997),
            new StationRow("Bulaq El Dakrour", "بولاق الدكرور", 30.0362, 31.1796),
            new StationRow("Cairo University", "جامعة القاهرة", 30.026, 31.2011)
    );

    /** East Nile Monorail, 22 stations in order (Cairo Stadium - Justice City). Coordinates: OpenStreetMap. */
    public static final List<StationRow> MONORAIL = List.of(
            new StationRow("Cairo Stadium", "إستاد القاهرة", 30.0729, 31.317),
            // Same Arabic name as Line 3's Hisham Barakat ~10 km away; qualify it so questions resolve unambiguously.
            new StationRow("Hesham Barakat", "هشام بركات (المونوريل)", 30.0635, 31.3218),
            new StationRow("Al Azhar University", "جامعة الازهر", 30.0538, 31.3248),
            new StationRow("7th District", "الحي السابع", 30.0438, 31.3309),
            new StationRow("Marshal Ahmed Ismail", "المشير احمد اسماعيل", 30.0455, 31.3464),
            new StationRow("Jehan Sadat", "جيهان السادات", 30.0392, 31.3555),
            new StationRow("Marshal Tantawi", "المشير طنطاوي", 30.0192, 31.3833),
            new StationRow("One Ninety", "وان نانتي", 30.0163, 31.4090),
            new StationRow("Air Force Hospital", "المستشفي الجوي", 30.0163, 31.4339),
            new StationRow("El-Nargus", "النرجس", 30.0255, 31.4599),
            new StationRow("Investors", "المستثمرين", 30.0254, 31.4907),
            new StationRow("Al-Lotus", "اللوتس", 30.0133, 31.5196),
            new StationRow("Golden Square", "جولدن سكوير", 30.0270, 31.5330),
            new StationRow("Biet El-Watan", "بيت وطن", 30.0269, 31.5606),
            new StationRow("Al-Fattah al-Aleem Mosque", "مسجد الفتاح العليم", 30.0247, 31.5988),
            new StationRow("R1", "حي R1", 30.0170, 31.6310),
            new StationRow("R2", "حي R2", 30.0183, 31.6634),
            new StationRow("Central Business District", "منطقة الأعمال المركزية", 30.0173, 31.6892),
            new StationRow("Arts & Culture City", "مدينة الفنون والثقافة", 30.0081, 31.7256),
            new StationRow("Government District", "الحي الحكومي", 30.0080, 31.7448),
            new StationRow("Misr Mosque", "مسجد مصر", 30.0070, 31.7575),
            new StationRow("Justice City", "مدينة العدالة", 30.0060, 31.7701)
    );

    /** Biet El-Watan is the late-night terminus (until 11:00 PM); full corridor runs until 8:15 PM. */
    public static final List<List<StationRow>> MONORAIL_SERVICES = List.of(
            MONORAIL.subList(0, 14),
            MONORAIL
    );

    private static List<StationRow> concat(List<StationRow> a, List<StationRow> b) {
        var out = new java.util.ArrayList<StationRow>(a.size() + b.size());
        out.addAll(a);
        out.addAll(b);
        return List.copyOf(out);
    }

    public static final List<LineSeed> LINES = List.of(
            new LineSeed("L1", "Metro Line 1", "الخط الأول", "1", "#0072BC",
                    "METRO", "OPEN", "METRO", List.of(L1)),
            new LineSeed("L2", "Metro Line 2", "الخط الثاني", "2", "#D9272E",
                    "METRO", "OPEN", "METRO", List.of(L2)),
            new LineSeed("L3", "Metro Line 3", "الخط الثالث", "3", "#00863D",
                    "METRO", "OPEN", "METRO",
                    List.of(concat(L3_TRUNK, L3_NORTH), concat(L3_TRUNK, L3_SOUTH))),
            new LineSeed("MRE", "East Nile Monorail", "مونوريل شرق النيل", "M", "#7A3E9D",
                    "MONORAIL", "OPEN", "MONORAIL", MONORAIL_SERVICES),
            new LineSeed("MRW", "West Nile Monorail", "مونوريل غرب النيل", "W", "#8A8F98",
                    "MONORAIL", "PLANNED", "MONORAIL", List.of())
    );

    public static final List<FareTableSeed> FARE_TABLES = List.of(
            new FareTableSeed("METRO", "2026-03-27", "metro-2026-03-27", List.of(
                    new FareBandSeed(9, 10),
                    new FareBandSeed(16, 12),
                    new FareBandSeed(23, 15),
                    new FareBandSeed(39, 20)
            )),
            new FareTableSeed("MONORAIL", "2026-05-01", "monorail-2026-05-01", List.of(
                    new FareBandSeed(5, 20),
                    new FareBandSeed(10, 40),
                    new FareBandSeed(15, 55),
                    new FareBandSeed(22, 80)
            ))
    );
}
