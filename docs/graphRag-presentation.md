# Masar: GraphRAG for the Presentation

Everything we did for GraphRAG, in simple words. Each slide has the text to show and one thing to say.

**The whole idea in one sentence:** the graph finds the right places, the vectors understand the question, and the AI only writes the answer.

| Part | Where |
|---|---|
| Slides | Slides 1 to 13 |
| What to show live | Live demo |
| Questions the professor may ask | Questions and answers |
| Full list of our work | Everything we did |

---

## Slide 1: The problem

- Visitors ask questions in their own words: *"Which mosques can I reach from Helwan without changing lines?"*
- A normal search needs exact names.
- An AI chatbot alone can invent metro lines and stations.

**Say:** We wanted a chatbot that understands normal questions but only answers from our own database.

## Slide 2: Three words to know

| Word | Simple meaning |
|---|---|
| **RAG** | First find the facts, then let the AI write the answer from them |
| **Vector** | A list of numbers that holds the meaning of a text. Similar meanings get similar numbers, even in two languages |
| **GraphRAG** | RAG that also uses the connections in a graph, not only texts |

**Say:** Normal RAG searches texts. GraphRAG also follows connections, such as station to line to place.

## Slide 3: Why we need both

| | Vectors | Graph |
|---|---|---|
| Understands "a view over the city" | Yes | No |
| Knows which places are near Line 2 | No | Yes |
| Knows where you can go without changing lines | No | Yes |

**Say:** Each one covers what the other cannot do.

## Slide 4: Our data

- **25 famous places** in Cairo: museums, mosques, churches, palaces, gardens and more
- **50 short texts**, one in English and one in Arabic for each place
- **100 source pages**, so every answer can show where it comes from
- All of it is connected to our **96 stations** and **5 lines**

**Say:** This is sample data for now. The full list is in `landmarks.md`.

## Slide 5: How it looks in Neo4j

```text
(Line)──HAS_STOP──>(StopOnLine)──AT_STATION──>(Station)
                                                  │
                                                 NEAR
                                                  v
(Chunk: text + vector)──ABOUT──>(Landmark)──SOURCED_FROM──>(Document: link)
```

- **`NEAR`** joins the metro to the places. It links each place to its closest stations.
- **`ABOUT`** joins the text and its vector to the place.
- The vectors are inside Neo4j, so we need **no second database**.

**Say:** This is the most important slide for a database course. The metro network and the AI knowledge are one graph.

## Slide 6: How a question is answered

*"Which mosques can I reach from Helwan without changing lines?"*

| Step | Who | What happens |
|---|---|---|
| 1 | Our rules | Find the station (Helwan) and the condition (no change) |
| 2 | Graph | Keeps the 17 of 25 places that fit. Al-Azhar Mosque is out, because it is on Line 3 |
| 3 | Vectors | Sort those places by meaning, so mosques come first |
| 4 | Graph | Adds the stations, lines and sources |
| 5 | Gemini | Writes the answer: Ibn Tulun, Sayyida Zainab and Amr ibn al-As |

**Say:** The graph filters first and the vectors sort second. The other way round, we could lose a right place too early.

## Slide 7: The main query

A shorter version of our real query:

```cypher
// 1. The graph keeps places on the same line as Helwan
MATCH (:Station {stationId: 'HELWAN'})<-[:AT_STATION]-(:StopOnLine)<-[:HAS_STOP]-(:Line)
      -[:HAS_STOP]->(:StopOnLine)-[:AT_STATION]->(:Station)-[:NEAR]->(place:Landmark)
// 2. The vectors sort them by meaning
MATCH (text:Chunk)-[:ABOUT]->(place)
RETURN place.nameEn AS place,
       max(vector.similarity.cosine(text.embedding, $question)) AS score
ORDER BY score DESC LIMIT 5
```

**Say:** Graph search and vector search happen in one Cypher query.

## Slide 8: What the AI may do

| Gemini may | Gemini may not |
|---|---|
| Turn texts and questions into vectors | Write database queries |
| Write the answer from our facts | Make a route or a price: these come from our planner |
| Say "I do not know" | Use facts that are not in our database |

**Say:** If Gemini is busy, the page still shows the places we found. Trips between two stations do not need Gemini at all.

## Slide 9: Trips and location

- *"From Sadat to Abbassia"* gives a **route card** with stops, changes and ticket price.
- *"ازاي اروح المتحف الاسلامي؟"* works too, although the real name is متحف الفن الإسلامي.
- If the start is missing, the chatbot **asks where you are**. You can press **Use my location** or write a station.
- *"اي اقرب محطة للمتحف؟"* could mean 7 places, so the chatbot **asks which one** and shows buttons.
- Your exact position is not saved and not sent to Google.

**Say:** The vectors help here as well: they suggest which place an informal name means.

## Slide 10: Problems we found and fixed

| Problem | What we did |
|---|---|
| Gemini said "I do not know" although the graph had found the right place | We now tell it what the graph already checked |
| It left a place out of a long list | We now tell it how many places there are |
| "المتحف المصري الكبير" (Giza) gave a route to the old museum in Tahrir | Longer names are now treated as another place |
| "The museum" without a name: Gemini picked two museums, or said "I do not know" | The chatbot now asks which one, with a fixed rule and without Gemini |
| A garden *next to* the zoo was given as the answer for "lions and giraffes" | The prompt now says that next to the answer is not the answer |
| A place can be the best match but closed | We store "closed" with a date, and the chatbot warns about it |

**Say:** We found these by testing with real questions, not by reading the code.

## Slide 11: Our test

We asked **4 versions** the same **36 questions**, half in Arabic:

| Version | What it uses |
|---|---|
| Gemini alone | Only what the AI already knows, and the names of our places |
| Vectors only | Normal RAG: the closest texts |
| Graph only | Stations, lines and places, without texts |
| **GraphRAG** | Everything together: our chatbot |

**Say:** We wanted numbers to show that the graph really helps, not only that the chatbot works.

## Slide 12: The results

| Right answers | Gemini alone | Vectors only | Graph only | **GraphRAG** |
|---|---|---|---|---|
| Questions about meaning | 14 of 14 | 14 of 14 | 0 of 14 | **14 of 14** |
| Questions about a station or line | 0 of 6 | 0 of 6 | 4 of 6 | **6 of 6** |
| Questions that need both | 5 of 12 | 5 of 12 | 10 of 12 | **10 of 12** |
| Not in our data | 4 of 4 | 4 of 4 | 4 of 4 | **3 of 4** |
| **All 36** | **23 (64%)** | **23 (64%)** | **18 (50%)** | **33 (92%)** |

**Chart idea:** four bars with 23, 23, 18 and 33.

**Say:** Gemini alone put the Baron Empain Palace on Line 2, but it is near Line 3. That is why we do not trust the AI for metro facts.

## Slide 13: Limits and next steps

**Limits**

- Our data is small: 25 places, and they are famous, so Gemini already knows them.
- For questions that need both, "graph only" did as well as GraphRAG. Names such as "Al-Azhar Mosque" already say what the place is.
- The texts and test questions were made with AI tools. We improved the chatbot with the first 24 questions. On the 12 new ones it got 10.
- Gemini can still pick a place that only comes close. Asked where to visit the pyramids, it named Cairo Tower, because its text says you can see them from there.
- Answers can change a little: GraphRAG got 33 the first time, then 35, 35 and 34 in later runs. The other versions were asked only once.

**Next steps**

- Add less famous places
- Test with questions from real people
- Read and check every text

**Say:** Telling the limits ourselves makes the results easier to trust.

---

## Live demo

**Before you start:** open Neo4j Desktop, the backend and the website. Check the internet, because Gemini needs it. Take screenshots the day before, in case something fails.

| # | Ask the chatbot | What to point at |
|---|---|---|
| 1 | Where can I see the whole city from above? | It finds Cairo Tower without its name: **vectors** |
| 2 | Which places are near Line 2? | A complete list of 11 places: **graph** |
| 3 | Which mosques can I reach from Helwan without changing lines? | Both together: **GraphRAG** |
| 4 | ازاي اروح المتحف الاسلامي؟ | It asks where you are. Press the location button or write "كلية البنات" |
| 5 | When does the Egyptian Museum close? | "I do not know": opening hours are not in our data, so it does not guess |

Ask at most 10 questions per minute. **Do not ask about visiting the pyramids:** the chatbot answers Cairo Tower, because you can see them from there.

**Show the graph in Neo4j Browser.** This draws one place with its lines, stations, texts and sources:

```cypher
MATCH a = (:Line)-[:HAS_STOP]->()-[:AT_STATION]->(:Station)-[:NEAR]->(place:Landmark {landmarkId: 'HANGING_CHURCH'})
MATCH b = (:Chunk)-[:ABOUT]->(place)-[:SOURCED_FROM]->(:Document)
RETURN a, b
```

This lists every place near Line 2, the same places as in question 2:

```cypher
MATCH (:Line {lineId: 'L2'})-[:HAS_STOP]->()-[:AT_STATION]->(:Station)-[:NEAR]->(place:Landmark)
RETURN DISTINCT place.nameEn AS place ORDER BY place
```

## Questions and answers

**Why Neo4j and not a normal SQL database?**
A metro is made of connections. In Neo4j, "places I can reach without changing" is one path. In SQL it needs many joins.

**Why no separate vector database?**
Neo4j stores the vectors too. One database is simpler, and one query can use the graph and the vectors together.

**Why not only ask Gemini?**
It got 0 of 6 questions about stations and lines, and it put a palace on the wrong line. It also cannot show our sources.

**Could you just give Gemini all 25 places?**
Maybe, with so little data. We did not test that. With thousands of places it would be slow and expensive, so searching first is the better design.

**What does "near" mean?**
The 3 closest stations, at most 1.5 km away in a straight line, and always the station we recommend. It is not the walking distance.

**How do you stop wrong answers?**
Gemini gets only our facts, may say "I do not know", and never makes routes or prices. The page also shows the sources. It is not perfect: see the limits on slide 13.

**Do you use the vector index?**
We created one in Neo4j. With only 50 texts we compare all of them directly, which is exact and fast. The index is for when the data grows.

**Is it safe?**
Gemini never writes a query, and the place search can only read. Questions go to Google, so visitors should not write personal information in them.

**How is this different from the two papers?**

| Paper | Main idea | We |
|---|---|---|
| *Graph Retrieval-Augmented Generation: A Survey* (Peng and others, 2024) | GraphRAG has three stages: build the graph, search it, write the answer | Follow the same three stages: slides 4 and 5, slides 6 and 7, slide 8 |
| *From Local to Global* (Edge and others, Microsoft, 2024) | An AI reads many texts, builds the graph and summarises groups, for big questions about all the texts | Already have a graph, the metro network, so the AI does not build it. Our questions are about exact places and stations |

---

## Everything we did

**Data**

- Collected 25 places with names, positions, sources and the station to use
- Wrote 50 short texts in English and Arabic
- Checked doubtful facts, and marked Orman Garden as closed
- Listed all the places in `landmarks.md`

**Database**

- Added three new types to the graph: `Landmark`, `Chunk` (text and vector) and `Document` (source)
- Added three new links: `NEAR`, `ABOUT` and `SOURCED_FROM`
- Created a vector index
- Wrote `load.py`, which loads everything and makes the vectors. Running it again sends only changed texts to Gemini

**Search and AI (Java backend)**

- Rules that find stations, lines and trips in Arabic and English, also with small spelling mistakes in English
- One query that joins the graph and the vectors
- The connection to Gemini, with new tries when it is busy
- A limit of 10 questions per minute and 100 per day for each visitor
- Trips to places with informal names, and trips that start from your location
- A question back when "the museum", "the mosque", "the church", "the palace" or "the garden" can mean more than one place

**Website**

- Chatbot page in Arabic and English, for computers and phones
- Place cards, sources, route cards and a warning for closed places
- "Use my location" button, and buttons to choose which place you mean

**Testing**

- 36 test questions with right answers
- `evaluate.py`, which compares the four versions
- Automatic tests for the backend and the website

**Tools:** Neo4j, Java with Spring Boot, React, Python and Google Gemini (`gemini-embedding-2` for vectors, `gemini-3.5-flash-lite` for answers).
