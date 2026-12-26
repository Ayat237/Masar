import type { FareTable, LineDetail, LineRef, Station } from '../shared/api/schemas'

/**
 * SAMPLE DATA for design and testing. Names, order and coordinates are approximate
 * and have not been checked against official sources. Do not import into Neo4j.
 */
type Row = [en: string, ar: string, lat: number, lon: number]

const L1: Row[] = [
  ['Helwan', 'حلوان', 29.849, 31.3342],
  ['Ain Helwan', 'عين حلوان', 29.8626, 31.3249],
  ['Helwan University', 'جامعة حلوان', 29.8694, 31.32],
  ['Wadi Hof', 'وادي حوف', 29.8791, 31.3136],
  ['Hadayek Helwan', 'حدائق حلوان', 29.8971, 31.3039],
  ['El Maasara', 'المعصرة', 29.9061, 31.2995],
  ['Tora El Asmant', 'طرة الأسمنت', 29.926, 31.2876],
  ['Kozzika', 'كوتسيكا', 29.9363, 31.2818],
  ['Tora El Balad', 'طرة البلد', 29.9468, 31.273],
  ['Sakanat El Maadi', 'ثكنات المعادي', 29.953, 31.263],
  ['Maadi', 'المعادي', 29.9603, 31.2577],
  ['Hadayek El Maadi', 'حدائق المعادي', 29.9701, 31.2506],
  ['Dar El Salam', 'دار السلام', 29.9821, 31.2422],
  ['El Zahraa', 'الزهراء', 29.9955, 31.2312],
  ['Mar Girgis', 'مار جرجس', 30.0061, 31.2296],
  ['El Malek El Saleh', 'الملك الصالح', 30.0177, 31.2311],
  ['Al Sayeda Zeinab', 'السيدة زينب', 30.0293, 31.2354],
  ['Saad Zaghloul', 'سعد زغلول', 30.037, 31.2383],
  ['Sadat', 'السادات', 30.0444, 31.2356],
  ['Nasser', 'جمال عبد الناصر', 30.0535, 31.2387],
  ['Orabi', 'أحمد عرابي', 30.0575, 31.2425],
  ['Al Shohadaa', 'الشهداء', 30.061, 31.246],
  ['Ghamra', 'غمرة', 30.069, 31.2646],
  ['El Demerdash', 'الدمرداش', 30.0773, 31.2778],
  ['Manshiet El Sadr', 'منشية الصدر', 30.082, 31.2875],
  ['Kobri El Qobba', 'كوبري القبة', 30.0872, 31.2941],
  ['Hammamat El Qobba', 'حمامات القبة', 30.0912, 31.2989],
  ['Saray El Qobba', 'سراي القبة', 30.0979, 31.3046],
  ['Hadayeq El Zaitoun', 'حدائق الزيتون', 30.1059, 31.3105],
  ['Helmeyet El Zaitoun', 'حلمية الزيتون', 30.1133, 31.314],
  ['El Matareyya', 'المطرية', 30.1213, 31.3137],
  ['Ain Shams', 'عين شمس', 30.1311, 31.3191],
  ['Ezbet El Nakhl', 'عزبة النخل', 30.1393, 31.3244],
  ['El Marg', 'المرج', 30.1521, 31.3357],
  ['New El Marg', 'المرج الجديدة', 30.1636, 31.3383],
]
const L2: Row[] = [
  ['Shubra El Kheima', 'شبرا الخيمة', 30.1224, 31.2446],
  ['Kolleyyet El Zeraa', 'كلية الزراعة', 30.1137, 31.2487],
  ['Mezallat', 'المظلات', 30.1042, 31.2456],
  ['Khalafawy', 'الخلفاوي', 30.0979, 31.2454],
  ['St. Teresa', 'سانت تريزا', 30.088, 31.2455],
  ['Rod El Farag', 'روض الفرج', 30.0806, 31.2454],
  ['Masarra', 'مسرة', 30.0709, 31.2451],
  ['Al Shohadaa', 'الشهداء', 30.061, 31.246],
  ['Attaba', 'العتبة', 30.0524, 31.2468],
  ['Mohamed Naguib', 'محمد نجيب', 30.0453, 31.2442],
  ['Sadat', 'السادات', 30.0444, 31.2356],
  ['Opera', 'الأوبرا', 30.0419, 31.225],
  ['Dokki', 'الدقي', 30.0384, 31.2122],
  ['El Bohoth', 'البحوث', 30.0358, 31.2002],
  ['Cairo University', 'جامعة القاهرة', 30.026, 31.2011],
  ['Faisal', 'فيصل', 30.0174, 31.2039],
  ['Giza', 'الجيزة', 30.0107, 31.2071],
  ['Omm El Masryeen', 'أم المصريين', 30.0057, 31.2081],
  ['Sakiat Mekky', 'ساقية مكي', 29.9955, 31.2087],
  ['El Mounib', 'المنيب', 29.9814, 31.2123],
]
const L3_TRUNK: Row[] = [
  ['Adly Mansour', 'عدلي منصور', 30.1465, 31.4214],
  ['El Haykestep', 'الهايكستب', 30.1439, 31.4047],
  ['Omar Ibn El Khattab', 'عمر بن الخطاب', 30.1404, 31.3943],
  ['Qubaa', 'قباء', 30.1348, 31.3837],
  ['Hisham Barakat', 'هشام بركات', 30.1309, 31.3729],
  ['El Nozha', 'النزهة', 30.128, 31.3601],
  ['Nadi El Shams', 'نادي الشمس', 30.1255, 31.3489],
  ['Alf Maskan', 'ألف مسكن', 30.119, 31.3402],
  ['Heliopolis', 'هليوبوليس', 30.1083, 31.3382],
  ['Haroun', 'هارون', 30.1014, 31.333],
  ['Al Ahram', 'الأهرام', 30.0917, 31.3263],
  ['Koleyet El Banat', 'كلية البنات', 30.0838, 31.329],
  ['Cairo Stadium', 'إستاد القاهرة', 30.0729, 31.317],
  ['Fair Zone', 'أرض المعارض', 30.0733, 31.301],
  ['Abbassia', 'العباسية', 30.072, 31.2834],
  ['Abdou Pasha', 'عبده باشا', 30.0648, 31.2747],
  ['El Geish', 'الجيش', 30.0618, 31.2669],
  ['Bab El Shaaria', 'باب الشعرية', 30.054, 31.2558],
  ['Attaba', 'العتبة', 30.0524, 31.2468],
  ['Nasser', 'جمال عبد الناصر', 30.0535, 31.2387],
  ['Maspero', 'ماسبيرو', 30.0557, 31.2321],
  ['Safaa Hegazy', 'صفاء حجازي', 30.0622, 31.2232],
  ['Kit Kat', 'الكيت كات', 30.0666, 31.213],
]
const L3_NORTH: Row[] = [
  ['Sudan', 'السودان', 30.07, 31.2047],
  ['Imbaba', 'إمبابة', 30.0758, 31.2075],
  ['El Bohy', 'البوهي', 30.0821, 31.2105],
  ['El Qawmia', 'القومية العربية', 30.0932, 31.209],
  ['Ring Road', 'الطريق الدائري', 30.0964, 31.1997],
  ['Rod El Farag Corridor', 'محور روض الفرج', 30.1019, 31.1843],
]
const L3_SOUTH: Row[] = [
  ['Tawfikia', 'التوفيقية', 30.0653, 31.2025],
  ['Wadi El Nil', 'وادي النيل', 30.0584, 31.2011],
  ['Gamaet El Dowal', 'جامعة الدول العربية', 30.0508, 31.1997],
  ['Bulaq El Dakrour', 'بولاق الدكرور', 30.0362, 31.1796],
  ['Cairo University', 'جامعة القاهرة', 30.026, 31.2011],
]
/** East Nile Monorail, 22 stations in order (Cairo Stadium - Justice City). Coordinates: OpenStreetMap. */
const MONORAIL: Row[] = [
  ['Cairo Stadium', 'إستاد القاهرة', 30.0729, 31.317],
  // Same Arabic name as Line 3's Hisham Barakat ~10 km away; qualify it so search is unambiguous.
  ['Hesham Barakat', 'هشام بركات (المونوريل)', 30.0635, 31.3218],
  ['Al Azhar University', 'جامعة الازهر', 30.0538, 31.3248],
  ['7th District', 'الحي السابع', 30.0438, 31.3309],
  ['Marshal Ahmed Ismail', 'المشير احمد اسماعيل', 30.0455, 31.3464],
  ['Jehan Sadat', 'جيهان السادات', 30.0392, 31.3555],
  ['Marshal Tantawi', 'المشير طنطاوي', 30.0192, 31.3833],
  ['One Ninety', 'وان نانتي', 30.0163, 31.4090],
  ['Air Force Hospital', 'المستشفي الجوي', 30.0163, 31.4339],
  ['El-Nargus', 'النرجس', 30.0255, 31.4599],
  ['Investors', 'المستثمرين', 30.0254, 31.4907],
  ['Al-Lotus', 'اللوتس', 30.0133, 31.5196],
  ['Golden Square', 'جولدن سكوير', 30.0270, 31.5330],
  ['Biet El-Watan', 'بيت وطن', 30.0269, 31.5606],
  ['Al-Fattah al-Aleem Mosque', 'مسجد الفتاح العليم', 30.0247, 31.5988],
  ['R1', 'حي R1', 30.0170, 31.6310],
  ['R2', 'حي R2', 30.0183, 31.6634],
  ['Central Business District', 'منطقة الأعمال المركزية', 30.0173, 31.6892],
  ['Arts & Culture City', 'مدينة الفنون والثقافة', 30.0081, 31.7256],
  ['Government District', 'الحي الحكومي', 30.0080, 31.7448],
  ['Misr Mosque', 'مسجد مصر', 30.0070, 31.7575],
  ['Justice City', 'مدينة العدالة', 30.0060, 31.7701],
]

/** Biet El-Watan is the late-night terminus; the full corridor runs to Justice City. */
const MONORAIL_SERVICES: Row[][] = [MONORAIL.slice(0, 14), MONORAIL]

const line = (id: string, nameEn: string, nameAr: string, badge: string, color: string, mode: LineRef['mode'], status: LineRef['status'] = 'OPEN'): LineRef =>
  ({ id, nameEn, nameAr, badge, color, mode, status })

const SOURCE: { ref: LineRef; services: Row[][] }[] = [
  { ref: line('L1', 'Metro Line 1', 'الخط الأول', '1', '#0072BC', 'METRO'), services: [L1] },
  { ref: line('L2', 'Metro Line 2', 'الخط الثاني', '2', '#D9272E', 'METRO'), services: [L2] },
  {
    ref: line('L3', 'Metro Line 3', 'الخط الثالث', '3', '#00863D', 'METRO'),
    services: [
      [...L3_TRUNK, ...L3_NORTH],
      [...L3_TRUNK, ...L3_SOUTH],
    ],
  },
  { ref: line('MRE', 'East Nile Monorail', 'مونوريل شرق النيل', 'M', '#7A3E9D', 'MONORAIL'), services: MONORAIL_SERVICES },
  { ref: line('MRW', 'West Nile Monorail', 'مونوريل غرب النيل', 'W', '#8A8F98', 'MONORAIL', 'PLANNED'), services: [] },
]

export const idOf = (en: string) => en.toUpperCase().replace(/[^A-Z0-9]+/g, '_')

export const stations = new Map<string, Station>()
for (const { ref, services } of SOURCE)
  for (const [en, ar, lat, lon] of services.flat()) {
    const id = idOf(en)
    const s = stations.get(id) ?? { id, nameEn: en, nameAr: ar, lat, lon, status: 'OPEN' as const, lines: [] }
    if (!s.lines.some((l) => l.id === ref.id)) s.lines.push(ref)
    stations.set(id, s)
  }

export const lines: LineDetail[] = SOURCE.map(({ ref, services }) => ({
  ...ref,
  services: services.map((rows) => rows.map(([en]) => stations.get(idOf(en))!)),
}))

/** Prices from the requirements PDF, page 17. */
export const fares: FareTable[] = [
  {
    mode: 'METRO',
    effectiveFrom: '2026-03-27',
    bands: [
      { maxStations: 9, priceEgp: 10 },
      { maxStations: 16, priceEgp: 12 },
      { maxStations: 23, priceEgp: 15 },
      { maxStations: 39, priceEgp: 20 },
    ],
  },
  {
    mode: 'MONORAIL',
    effectiveFrom: '2026-05-01',
    bands: [
      { maxStations: 5, priceEgp: 20 },
      { maxStations: 10, priceEgp: 40 },
      { maxStations: 15, priceEgp: 55 },
      { maxStations: 22, priceEgp: 80 },
    ],
  },
]
