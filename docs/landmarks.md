# Masar: Landmarks

The chatbot knows these 25 places. The station is the one it should recommend.

This is **sample data**. The master copy is `graphrag/data/places.json`, which also has the texts, positions and sources. After changing it, run `graphrag/load.py` and update this table.

| # | Type | Landmark | Arabic name | Station | Arabic station | Line |
|---|---|---|---|---|---|---|
| 1 | Museum | Beit El-Umma | بيت الأمة | Saad Zaghloul | سعد زغلول | 1 |
| 2 | Museum | Coptic Museum | المتحف القبطي | Mar Girgis | مار جرجس | 1 |
| 3 | Museum | Egyptian Museum | المتحف المصري | Sadat | السادات | 1, 2 |
| 4 | Museum | Museum of Islamic Art | متحف الفن الإسلامي | Mohamed Naguib | محمد نجيب | 2 |
| 5 | Museum | Museum of Modern Egyptian Art | متحف الفن المصري الحديث | Opera | الأوبرا | 2 |
| 6 | Museum | Umm Kulthum Museum | متحف أم كلثوم | El Malek El Saleh | الملك الصالح | 1 |
| 7 | Mosque | Al-Azhar Mosque | الجامع الأزهر | Bab El Shaaria | باب الشعرية | 3 |
| 8 | Mosque | Amr ibn al-As Mosque | جامع عمرو بن العاص | Mar Girgis | مار جرجس | 1 |
| 9 | Mosque | Mosque of Ibn Tulun | مسجد أحمد بن طولون | Al Sayeda Zeinab | السيدة زينب | 1 |
| 10 | Mosque | Sayyida Zainab Mosque | مسجد السيدة زينب | Al Sayeda Zeinab | السيدة زينب | 1 |
| 11 | Church | Hanging Church | الكنيسة المعلقة | Mar Girgis | مار جرجس | 1 |
| 12 | Church | Saint Mark's Coptic Orthodox Cathedral | كاتدرائية القديس مرقس القبطية الأرثوذكسية | El Demerdash | الدمرداش | 1 |
| 13 | Synagogue | Ben Ezra Synagogue | معبد بن عزرا | Mar Girgis | مار جرجس | 1 |
| 14 | Palace | Abdeen Palace | قصر عابدين | Mohamed Naguib | محمد نجيب | 2 |
| 15 | Palace | Baron Empain Palace | قصر البارون إمبان | Koleyet El Banat | كلية البنات | 3 |
| 16 | Palace | Manial Palace and Museum | قصر الأمير محمد علي بالمنيل | Al Sayeda Zeinab | السيدة زينب | 1 |
| 17 | Garden | Japanese Garden, Helwan | الحديقة اليابانية بحلوان | Helwan | حلوان | 1 |
| 18 | Garden | Orman Garden (**closed**) | حديقة الأورمان | Dokki | الدقي | 2 |
| 19 | Market | Khan el-Khalili | خان الخليلي | Bab El Shaaria | باب الشعرية | 3 |
| 20 | Culture | Cairo Opera House | دار الأوبرا المصرية | Opera | الأوبرا | 2 |
| 21 | Landmark | Cairo Tower | برج القاهرة | Opera | الأوبرا | 2 |
| 22 | Square | Tahrir Square | ميدان التحرير | Sadat | السادات | 1, 2 |
| 23 | Sport | Cairo International Stadium | ستاد القاهرة الدولي | Cairo Stadium | إستاد القاهرة | 3, East monorail |
| 24 | Transport | Ramses Railway Station | محطة مصر (رمسيس) | Al Shohadaa | الشهداء | 1, 2 |
| 25 | University | Cairo University | جامعة القاهرة | Cairo University | جامعة القاهرة | 2, 3 |

Orman Garden was closed when we checked on 26 December 2026.

## Questions to try

| Ask | Right answer |
|---|---|
| Which places are near Sadat station? | Egyptian Museum, Tahrir Square, Cairo Tower, Cairo Opera House, Museum of Modern Egyptian Art, Abdeen Palace and Beit El-Umma |
| Which palaces can I reach from Shubra El Kheima without changing lines? | Abdeen Palace only |
| إيه الجوامع القريبة من الخط التالت؟ | الجامع الأزهر |
| How do I get to the Egyptian Museum from Maadi? | A route card to Sadat: 8 stops, 10 EGP |
| Where can I see roses and cactus plants? | Orman Garden, with a warning that it is closed |
| اي اقرب محطة للمتحف؟ | It asks which place you mean and shows 7 buttons. المتحف القبطي gives مار جرجس |
| When does the Egyptian Museum close? | "I do not know", because opening hours are not in our data |

Known mistake: "Where can I visit the pyramids?" should give "I do not know", but the chatbot names Cairo Tower, because you can see them from there.
