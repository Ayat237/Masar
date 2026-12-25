# Masar: Graph Plan

**Source:** `Cairo_Transit_Navigator_Requirements_Simplified (1).pdf` (Draft v3, 19 Dec 2026)
**Related:** `graphRag-plan.md` covers the assistant: data, queries, prompt and build steps. `frontend-plan.md` covers the screens.

## 1. Short answers

| Question | Answer |
|---|---|
| Why a graph? | Metro lines, transfers and trips are connections, and a graph stores and searches connections directly |
| Which vector database? | **None separately. We use Neo4j's built-in vector index** |
| Graph only, or graph + vectors? | Both, in one Neo4j database. The graph handles exact facts and routes; vectors handle questions in everyday words |
| Do vectors help with routing? | No. Routes, prices and analytics use only the graph |
| Do we need vectors for the main website? | No. Only the assistant uses them |

## 2. How the graph is useful

| Feature | What the graph does |
|---|---|
| Route planning | Follows `NEXT` (ride) and `TRANSFER_TO` (change) from one station to another |
| Fewest transfers | Counts the `TRANSFER_TO` steps in a path |
| Interchanges | Finds stations with stops on more than one line |
| Station closure | Skips one station and searches again to see which trips break or get longer |
| Important stations | Centrality shows which stations hold the network together |
| Usage analytics | Links searches to stations, trips and routes |
| Assistant answers | Starts from one fact and collects its connected facts |

In a relational database, a route of unknown length needs recursive joins. In Neo4j it is one path pattern. That is the main argument for this project.

## 3. Graph model

```text
TRANSPORT (from the PDF)
(:Line)-[:HAS_STOP]->(:StopOnLine)-[:AT_STATION]->(:Station)-[:NEAR]->(:Landmark)
(:StopOnLine)-[:NEXT]->(:StopOnLine)            ride
(:StopOnLine)-[:TRANSFER_TO]->(:StopOnLine)     change line
(:Line)-[:USES_FARE]->(:FareTable)-[:HAS_BAND]->(:FareBand)

USAGE (from the PDF)
(:User|:AnonymousSession)-[:SEARCHED]->(:TripSearch)-[:FROM|TO]->(:Station)
(:TripSearch)-[:RESULTED_IN]->(:Route)

KNOWLEDGE (new, for the assistant)
(:Chunk {text, language, embedding})-[:ABOUT]->(:Landmark)
(:Landmark)-[:SOURCED_FROM]->(:Document {title, url})
```

`ABOUT` and `NEAR` join the two worlds: they lead from a piece of text to its landmark, the stations nearby and everything connected to them. The assistant may read TRANSPORT and KNOWLEDGE, never USAGE.

### Settle before loading data

1. **One `StopOnLine` per station per line**, not one per direction. Otherwise every station looks like an interchange.
2. **Branches.** Line 3 splits at Kit Kat, so a single `sequence` number is not enough. Let `NEXT` define the order, and store a branch name.
3. **Missing travel times.** Dijkstra needs a number on every link. If any are missing, use fewest stops and tell the user.
4. **Fewest stops** must count only `NEXT`. The PDF's sample query also counts transfers and does not skip closed stations.

## 4. Vector database decision

A vector (embedding) is a list of numbers representing the meaning of a text. Similar meanings get similar numbers, so "museum near downtown" can match a passage that uses different words, or another language.

| Option | For | Against | Decision |
|---|---|---|---|
| **Neo4j vector index** | One database; search and graph expansion in one query; nothing to sync | Fewer tuning options than specialised products | **Use this** |
| Separate vector DB (Qdrant, Chroma, Pinecone, Milvus) | Built for very large collections | Second service; IDs must stay in sync; two queries per question | Not needed for our size |
| PostgreSQL + pgvector | Familiar SQL | Adds the relational database the project avoids | No |
| Graph only, no vectors | Simplest; exact | Misses differently worded questions and long text | Baseline for comparison |

We expect hundreds or a few thousand passages, which is small for a vector index. Reconsider only if tests show search quality or speed is a real problem.

### Which search for which question

| Question | Method |
|---|---|
| "Sadat to Abbassia" | Graph path |
| "Sadaat" or "السادات" (a name, possibly misspelled) | Full-text index on station names |
| "Nearest station to me" | Point index |
| "How much for 12 stations?" | Fare bands in the graph |
| "Somewhere historic I can reach by metro" | Vector search, then graph expansion |

**Do not embed station names to look them up.** Full-text search is more exact for names and uses no Gemini quota.

## 5. GraphRAG with Gemini

This now has its own document: **`graphRag-plan.md`**. It replaces the earlier prototype plan that was here.
