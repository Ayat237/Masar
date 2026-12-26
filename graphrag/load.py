"""Loads the landmarks in data/places.json into Neo4j for the GraphRAG assistant.

places.json is the master copy, so run this again after changing it:
    python graphrag/load.py
Unchanged texts are not sent to Gemini again. Stations, lines and users are never changed.
"""

import hashlib
import json
import os
import sys
import time
import urllib.error
import urllib.request
from dataclasses import asdict, dataclass
from pathlib import Path

from neo4j import Driver, GraphDatabase, ManagedTransaction
from neo4j.exceptions import AuthError, ServiceUnavailable

ROOT = Path(__file__).resolve().parent.parent
PLACES_FILE = ROOT / "graphrag" / "data" / "places.json"

MODEL = "gemini-embedding-2"
DIMENSIONS = 768
EMBED_URL = f"https://generativelanguage.googleapis.com/v1beta/models/{MODEL}:batchEmbedContents"
RETRY_WAITS_S = (5, 15, 45)

NEAR_LIMIT_M = 1500
NEAR_STATIONS = 3


class LoadError(Exception):
    """A problem the person running the loader can fix. Its message is shown without a traceback."""


@dataclass(frozen=True)
class Source:
    title: str
    url: str


@dataclass(frozen=True)
class Place:
    id: str
    name_en: str
    name_ar: str
    category: str
    lat: float
    lon: float
    text_en: str
    text_ar: str
    main_station: str
    sources: tuple[Source, ...]
    visitor_status: str | None
    status_checked_on: str | None


@dataclass(frozen=True)
class Chunk:
    id: str
    place_id: str
    language: str
    text: str
    passage: str
    """What Gemini reads: the name and the text, in the format its documentation gives for passages."""

    @property
    def text_hash(self) -> str:
        return hashlib.sha256(f"{MODEL}|{DIMENSIONS}|{self.passage}".encode()).hexdigest()


@dataclass(frozen=True)
class Settings:
    gemini_key: str
    neo4j_uri: str
    neo4j_user: str
    neo4j_password: str


def read_env_file(path: Path) -> dict[str, str]:
    if not path.exists():
        return {}
    pairs = (line.split("=", 1) for line in path.read_text(encoding="utf-8-sig").splitlines()
             if "=" in line and not line.lstrip().startswith("#"))
    return {name.strip(): value.strip().strip("\"'") for name, value in pairs}


def read_settings() -> Settings:
    env = read_env_file(ROOT / ".env") | read_env_file(ROOT / "masar-backend" / ".env") | dict(os.environ)
    return Settings(
        gemini_key=env.get("GEMINI_API", ""),
        neo4j_uri=env.get("NEO4J_URI", "bolt://localhost:7687"),
        neo4j_user=env.get("NEO4J_USER", "neo4j"),
        neo4j_password=env.get("NEO4J_PASSWORD", "masar-dev-password"),
    )


def parse_place(raw: dict) -> Place:
    try:
        place = Place(
            id=raw["id"], name_en=raw["nameEn"], name_ar=raw["nameAr"], category=raw["category"],
            lat=float(raw["lat"]), lon=float(raw["lon"]), text_en=raw["textEn"], text_ar=raw["textAr"],
            main_station=raw["mainStation"],
            sources=tuple(Source(source["title"], source["url"]) for source in raw["sources"]),
            visitor_status=raw.get("visitorStatus"), status_checked_on=raw.get("statusCheckedOn"),
        )
    except KeyError as err:
        raise LoadError(f"places.json: {raw.get('id', 'a place without an id')} has no {err}") from err
    if not (29 < place.lat < 31 and 30 < place.lon < 33):
        raise LoadError(f"places.json: {place.id} is not in the Cairo area. Are lat and lon swapped?")
    if place.visitor_status not in (None, "CLOSED"):
        raise LoadError(f"places.json: {place.id} has visitorStatus {place.visitor_status!r}. Use CLOSED or leave it out.")
    if place.visitor_status and not place.status_checked_on:
        raise LoadError(f"places.json: {place.id} is closed but has no statusCheckedOn date.")
    return place


def read_places(path: Path) -> tuple[list[Place], bool]:
    """Returns the places and whether the file is marked as sample data."""
    data = json.loads(path.read_text(encoding="utf-8"))
    places = [parse_place(raw) for raw in data["places"]]
    if not places:
        raise LoadError("places.json has no places.")
    if len({place.id for place in places}) != len(places):
        raise LoadError("places.json uses the same id twice.")
    return places, bool(data.get("sample", False))


def chunks_of(place: Place) -> list[Chunk]:
    return [
        Chunk(f"{place.id}_{language.upper()}", place.id, language, text, f"title: {name} | text: {text}")
        for language, name, text in (("en", place.name_en, place.text_en), ("ar", place.name_ar, place.text_ar))
    ]


def embed(passages: list[str], key: str) -> list[list[float]]:
    """One request with one entry per text: several texts in one entry would give a single mixed vector."""
    if not key:
        raise LoadError("GEMINI_API is missing. Add it to the .env file in the project folder.")
    body = {"requests": [{"model": f"models/{MODEL}", "content": {"parts": [{"text": passage}]},
                          "outputDimensionality": DIMENSIONS} for passage in passages]}
    request = urllib.request.Request(EMBED_URL, data=json.dumps(body).encode(),
                                     headers={"x-goog-api-key": key, "Content-Type": "application/json"})
    for wait in (*RETRY_WAITS_S, None):
        try:
            with urllib.request.urlopen(request, timeout=60) as response:
                vectors = [item["values"] for item in json.load(response)["embeddings"]]
            break
        except urllib.error.HTTPError as err:
            if err.code not in (429, 503) or wait is None:
                raise LoadError(f"Gemini answered {err.code}: {err.read().decode(errors='replace')[:300]}") from err
            print(f"Gemini is busy ({err.code}). Trying again in {wait} seconds.")
            time.sleep(wait)
        except urllib.error.URLError as err:
            raise LoadError(f"Could not reach Gemini: {err.reason}") from err
    if len(vectors) != len(passages) or any(len(vector) != DIMENSIONS for vector in vectors):
        raise LoadError("Gemini returned an unexpected number of vectors or dimensions. Nothing was saved.")
    return vectors


SCHEMA = (
    "CREATE CONSTRAINT landmark_id IF NOT EXISTS FOR (p:Landmark) REQUIRE p.landmarkId IS UNIQUE",
    "CREATE CONSTRAINT chunk_id IF NOT EXISTS FOR (c:Chunk) REQUIRE c.chunkId IS UNIQUE",
    "CREATE CONSTRAINT document_url IF NOT EXISTS FOR (d:Document) REQUIRE d.url IS UNIQUE",
    f"""CREATE VECTOR INDEX chunk_embedding IF NOT EXISTS FOR (c:Chunk) ON (c.embedding)
    OPTIONS {{ indexConfig: {{ `vector.dimensions`: {DIMENSIONS}, `vector.similarity_function`: 'cosine' }} }}""",
    "CALL db.awaitIndexes(60)",
)

REMOVE_OLD = (
    "MATCH (c:Chunk) WHERE NOT c.chunkId IN $chunkIds DETACH DELETE c",
    "MATCH (l:Landmark) WHERE NOT l.landmarkId IN $placeIds DETACH DELETE l",
    """UNWIND $places AS p
    MATCH (:Landmark {landmarkId: p.id})-[link:SOURCED_FROM]->(d:Document)
    WHERE NOT d.url IN [source IN p.sources | source.url]
    DELETE link""",
    "MATCH (d:Document) WHERE NOT (d)--() DELETE d",
)

SAVE_PLACES = """
UNWIND $places AS p
MERGE (l:Landmark {landmarkId: p.id})
SET l.nameEn = p.name_en, l.nameAr = p.name_ar, l.category = p.category,
    l.location = point({latitude: p.lat, longitude: p.lon}),
    l.visitorStatus = p.visitor_status, l.statusCheckedOn = p.status_checked_on, l.sample = $sample
WITH l, p UNWIND p.sources AS source
MERGE (d:Document {url: source.url}) SET d.title = source.title
MERGE (l)-[:SOURCED_FROM]->(d)
"""

SAVE_CHUNKS = """
UNWIND $chunks AS row
MATCH (l:Landmark {landmarkId: row.placeId})
MERGE (c:Chunk {chunkId: row.id})
SET c.language = row.language, c.text = row.text, c.textHash = row.textHash
MERGE (c)-[:ABOUT]->(l)
WITH c, row
CALL db.create.setNodeVectorProperty(c, 'embedding', row.embedding)
"""

FIND_NEAR = """
UNWIND $places AS p
MATCH (l:Landmark {landmarkId: p.id}), (s:Station)
WITH p, s, point.distance(s.location, l.location) AS metres ORDER BY metres
WITH p, collect({station: s.stationId, metres: metres, main: s.stationId = p.main_station}) AS stations
UNWIND range(0, size(stations) - 1) AS i
WITH p, i, stations[i] AS near
WHERE near.main OR (i < $nearStations AND near.metres <= $nearLimit)
RETURN p.id AS place, near.station AS station, toInteger(round(near.metres)) AS metres, near.main AS main
"""

REMOVE_OLD_NEAR = """
MATCH (s:Station)-[n:NEAR]->(l:Landmark)
WHERE NOT any(row IN $rows WHERE row.place = l.landmarkId AND row.station = s.stationId)
DELETE n
"""

SAVE_NEAR = """
UNWIND $rows AS row
MATCH (s:Station {stationId: row.station}), (l:Landmark {landmarkId: row.place})
MERGE (s)-[n:NEAR]->(l)
SET n.distanceM = row.metres, n.main = CASE WHEN row.main THEN true END
"""

COUNTS = """
RETURN COUNT { (:Landmark) } AS places, COUNT { (c:Chunk) WHERE c.embedding IS NOT NULL } AS texts,
       COUNT { (:Document) } AS sources, COUNT { (:Station)-[:NEAR]->(:Landmark) } AS near
"""


def check_stations(driver: Driver, places: list[Place]) -> None:
    known = {record["id"] for record in driver.execute_query("MATCH (s:Station) RETURN s.stationId AS id").records}
    if not known:
        raise LoadError("Neo4j has no stations yet. Start the backend once, then run this again.")
    for place in places:
        if place.main_station not in known:
            raise LoadError(f"places.json: {place.id} uses station {place.main_station}, which is not in Neo4j.")


def saved_hashes(driver: Driver) -> dict[str, str]:
    records = driver.execute_query("""
        MATCH (c:Chunk)-[:ABOUT]->(:Landmark) WHERE c.embedding IS NOT NULL
        RETURN c.chunkId AS id, c.textHash AS hash""").records
    return {record["id"]: record["hash"] for record in records}


def save(tx: ManagedTransaction, places: list[Place], sample: bool, chunk_ids: list[str], new_chunks: list[dict]) -> None:
    rows = [asdict(place) for place in places]
    for query in REMOVE_OLD:
        tx.run(query, chunkIds=chunk_ids, placeIds=[place.id for place in places], places=rows).consume()
    tx.run(SAVE_PLACES, places=rows, sample=sample).consume()
    tx.run(SAVE_CHUNKS, chunks=new_chunks).consume()
    near = tx.run(FIND_NEAR, places=rows, nearStations=NEAR_STATIONS, nearLimit=NEAR_LIMIT_M).data()
    tx.run(REMOVE_OLD_NEAR, rows=near).consume()
    tx.run(SAVE_NEAR, rows=near).consume()


def load(path: Path, settings: Settings) -> None:
    places, sample = read_places(path)
    chunks = [chunk for place in places for chunk in chunks_of(place)]
    # On an empty database Neo4j warns about every label that does not exist yet, so its notices are off.
    with GraphDatabase.driver(settings.neo4j_uri, auth=(settings.neo4j_user, settings.neo4j_password),
                              notifications_min_severity="OFF") as driver:
        driver.verify_connectivity()
        check_stations(driver, places)
        saved = saved_hashes(driver)
        changed = [chunk for chunk in chunks if saved.get(chunk.id) != chunk.text_hash]
        print(f"{len(changed)} of {len(chunks)} texts are new or changed.")
        vectors = embed([chunk.passage for chunk in changed], settings.gemini_key) if changed else []
        new_chunks = [{"id": chunk.id, "placeId": chunk.place_id, "language": chunk.language, "text": chunk.text,
                       "textHash": chunk.text_hash, "embedding": vector}
                      for chunk, vector in zip(changed, vectors, strict=True)]
        for statement in SCHEMA:
            driver.execute_query(statement)
        with driver.session() as session:
            session.execute_write(save, places, sample, [chunk.id for chunk in chunks], new_chunks)
        counts = driver.execute_query(COUNTS).records[0]
    if (counts["places"], counts["texts"]) != (len(places), len(chunks)):
        raise LoadError(f"Expected {len(places)} places and {len(chunks)} texts, but Neo4j has {counts.data()}.")
    print(f"Neo4j now has {counts['places']} places, {counts['texts']} texts with vectors, "
          f"{counts['sources']} source pages and {counts['near']} links to nearby stations.")


def main() -> None:
    path = Path(sys.argv[1]) if len(sys.argv) > 1 else PLACES_FILE
    settings = read_settings()
    try:
        load(path, settings)
    except LoadError as err:
        sys.exit(f"Stopped: {err}")
    except AuthError:
        sys.exit("Stopped: Neo4j refused the password. Set NEO4J_PASSWORD in masar-backend/.env.")
    except ServiceUnavailable:
        sys.exit(f"Stopped: no Neo4j at {settings.neo4j_uri}. Start the database in Neo4j Desktop first.")


if __name__ == "__main__":
    main()
