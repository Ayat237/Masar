"""Compares four ways to answer the test questions, for the report (docs/graphRag-plan.md, section 8).

    python graphrag/evaluate.py

    alone     Gemini alone, with only the names of our places
    vectors   ordinary RAG: the texts closest in meaning, without stations or lines
    graph     the places that fit the station or line, without texts
    graphrag  the real assistant, asked over HTTP, so the backend must be running

The free Gemini limit makes a full run take about 10 minutes. Every reply is saved at once in
data/replies.json and a second run asks only what is missing. Delete that file to start again.
"""

import json
import os
import re
import sys
import time
import urllib.error
import urllib.request
from collections.abc import Callable
from dataclasses import asdict, dataclass
from pathlib import Path

from neo4j import Driver, GraphDatabase
from neo4j.exceptions import AuthError, ServiceUnavailable

from load import ROOT, LoadError, embed, read_settings

QUESTIONS_FILE = ROOT / "graphrag" / "data" / "questions.json"
REPLIES_FILE = ROOT / "graphrag" / "data" / "replies.json"
ASSISTANT_CODE = ROOT / "masar-backend" / "src" / "main" / "java" / "eg" / "masar" / "assistant" / "AssistantService.java"
BACKEND = os.environ.get("MASAR_API", "http://localhost:8080/api/v1")

ANSWER_MODEL = "gemini-3.5-flash-lite"
ANSWER_URL = f"https://generativelanguage.googleapis.com/v1beta/models/{ANSWER_MODEL}:generateContent"
ANSWER_SCHEMA = {
    "type": "OBJECT",
    "properties": {"known": {"type": "BOOLEAN"}, "answer": {"type": "STRING"},
                   "usedLandmarkIds": {"type": "ARRAY", "items": {"type": "STRING"}}},
    "required": ["known", "answer", "usedLandmarkIds"],
}
SECONDS_PER_ANSWER = 4.5
"""Keeps us under the 15 answers per minute of the free plan."""
BUSY_WAITS_S = (20, 45, 65)

VECTOR_PLACES = 12
"""How many texts the vectors version may read. One more than the longest right answer, so it is never cut short."""

VERSIONS = {"alone": "Gemini alone", "vectors": "Vectors only", "graph": "Graph only", "graphrag": "GraphRAG (our assistant)"}
TYPES = {"meaning": "Meaning", "graph": "Station or line", "both": "Meaning and station or line", "none": "Not in our data"}

ALONE_PROMPT = """\
You are the assistant of a Cairo Metro trip planner. Answer from your own knowledge, in the language of the QUESTION, in at most 4 short sentences.
You may only name places from PLACES. If you do not know, or no place in PLACES is an answer, set known to false and say you do not know. Never guess opening hours, prices, travel times or routes.
A place is near a station when that station is one of the 3 closest to it and at most 1.5 km away in a straight line. A place is near a line, or can be reached from a station without changing lines, when one of its near stations is on that line.
When the question asks which places are near a station or line, name every place in PLACES that fits. Put the id of every place you name in usedLandmarkIds.
PLACES: %s
QUESTION: %s
"""

SEARCH = """
MATCH (c:Chunk)-[:ABOUT]->(l:Landmark)
WITH l, max(vector.similarity.cosine(c.embedding, $vector)) AS score
MATCH (t:Chunk {language: $language})-[:ABOUT]->(l)
RETURN l.landmarkId AS id, l.nameEn AS nameEn, l.nameAr AS nameAr, l.category AS category, t.text AS text,
       l.visitorStatus AS visitorStatus, l.statusCheckedOn AS statusCheckedOn,
       ($nearStation IS NULL OR EXISTS { (:Station {stationId: $nearStation})-[:NEAR]->(l) })
       AND ($line IS NULL OR EXISTS {
             (:Line {lineId: $line})-[:HAS_STOP]->(:StopOnLine)-[:AT_STATION]->(:Station)-[:NEAR]->(l) })
       AND ($fromStation IS NULL OR EXISTS {
             MATCH (:Station {stationId: $fromStation})<-[:AT_STATION]-(:StopOnLine)<-[:HAS_STOP]-(:Line)
                   -[:HAS_STOP]->(:StopOnLine)-[:AT_STATION]->(:Station {status: 'OPEN'})-[:NEAR]->(l) }) AS fits,
       COLLECT {
             MATCH (l)<-[n:NEAR]-(s:Station)
             RETURN {station: s.nameEn, stationAr: s.nameAr, straightLineM: n.distanceM, recommended: coalesce(n.main, false),
                     lines: COLLECT { MATCH (s)<-[:AT_STATION]-(:StopOnLine)<-[:HAS_STOP]-(x:Line) RETURN DISTINCT x.nameEn }}
             ORDER BY n.distanceM } AS stations
ORDER BY score DESC
"""

NAME_OF = """
OPTIONAL MATCH (s:Station {stationId: $id})
OPTIONAL MATCH (l:Line {lineId: $id})
RETURN coalesce(s.nameEn, l.nameEn) AS name
"""


@dataclass(frozen=True)
class Question:
    text: str
    language: str
    type: str
    expected: frozenset[str]
    also_ok: frozenset[str]
    filter: dict[str, str]


@dataclass(frozen=True)
class Reply:
    known: bool
    places: list[str]
    text: str


@dataclass(frozen=True)
class Found:
    """All places, best match first, and the ones the graph keeps for this question."""
    ranked: list[dict]
    checked: str

    @property
    def fitting(self) -> list[dict]:
        return [place for place in self.ranked if place["fits"]]


class Busy(Exception):
    """A limit or a short outage, so the same question can be asked again."""


def read_questions() -> list[Question]:
    raw = json.loads(QUESTIONS_FILE.read_text(encoding="utf-8"))["questions"]
    return [Question(q["q"], q["lang"], q["type"], frozenset(q["expected"]), frozenset(q.get("alsoOk", [])), q.get("filter", {}))
            for q in raw]


def assistant_prompt() -> str:
    """The prompt of the real assistant, so the versions differ only in the facts they get."""
    match = re.search(r'PROMPT = """\n(.*?)"""', ASSISTANT_CODE.read_text(encoding="utf-8"), re.DOTALL)
    if not match or match[1].count("%s") != 3:
        raise LoadError(f"Could not find the prompt in {ASSISTANT_CODE.name}.")
    return "\n".join(line.strip() for line in match[1].splitlines())


def search(driver: Driver, question: Question, vector: list[float]) -> Found:
    filters = {name: question.filter.get(name) for name in ("nearStation", "line", "fromStation")}
    records = driver.execute_query(SEARCH, vector=vector, language=question.language, **filters).records
    ranked = [record.data() for record in records]
    conditions = {"nearStation": "is near %s station", "line": "is near a station of %s",
                  "fromStation": "can be reached from %s station without changing lines"}
    words = [conditions[name] % driver.execute_query(NAME_OF, id=value).records[0]["name"]
             for name, value in filters.items() if value]
    fitting = sum(place["fits"] for place in ranked)
    checked = (f"FACTS has {fitting} places, and each one {' and '.join(words)}. No other place in our data does"
               if words else "nothing")
    return Found(ranked, checked)


def post(url: str, body: dict, headers: dict[str, str]) -> dict:
    request = urllib.request.Request(url, data=json.dumps(body).encode(), headers={"Content-Type": "application/json", **headers})
    try:
        with urllib.request.urlopen(request, timeout=60) as response:
            return json.load(response)
    except urllib.error.HTTPError as err:
        message = err.read().decode(errors="replace")
        if "PerDay" in message or "AI_DAILY_LIMIT" in message:
            raise LoadError("Gemini's daily limit is used up. Run this again tomorrow: it continues where it stopped.") from err
        if err.code in (429, 500, 502, 503, 504) and "AI_OFF" not in message:
            raise Busy(f"{err.code} from {url.split('/')[2]}") from err
        raise LoadError(f"{url.split('?')[0]} answered {err.code}: {message[:300]}") from err
    except urllib.error.URLError as err:
        raise LoadError(f"Could not reach {url.split('/')[2]}: {err.reason}. Is the backend running?") from err


def ask_gemini(prompt: str, key: str) -> Reply:
    body = {"contents": [{"parts": [{"text": prompt}]}],
            "generationConfig": {"temperature": 0, "responseMimeType": "application/json", "responseSchema": ANSWER_SCHEMA}}
    generated = post(ANSWER_URL, body, {"x-goog-api-key": key})
    try:
        answer = json.loads(generated["candidates"][0]["content"]["parts"][0]["text"])
        return Reply(answer["known"], answer["usedLandmarkIds"], answer["answer"])
    except (KeyError, IndexError, json.JSONDecodeError) as err:
        raise Busy("an answer that is not in the agreed format") from err


def ask_assistant(question: Question) -> Reply:
    reply = post(f"{BACKEND}/assistant/ask", {"question": question.text}, {})
    if reply["kind"] == "PLACES":
        raise Busy("the assistant could not reach Gemini")
    return Reply(reply["kind"] == "ANSWER", [place["id"] for place in reply["places"]], reply["text"] or "")


def facts(places: list[dict], fields: tuple[str, ...]) -> str:
    return json.dumps({"places": [{name: place[name] for name in fields if place[name] is not None} for place in places]},
                      ensure_ascii=False)


def answer(version: str, question: Question, found: Found, prompt: str, key: str) -> Reply:
    if version == "graphrag":
        return ask_assistant(question)
    if version == "alone":
        names = sorted(({"id": place["id"], "nameEn": place["nameEn"], "nameAr": place["nameAr"]} for place in found.ranked),
                       key=lambda place: place["id"])
        return ask_gemini(ALONE_PROMPT % (json.dumps(names, ensure_ascii=False), question.text), key)
    if version == "vectors":
        shown = found.ranked[:VECTOR_PLACES]
        reply = ask_gemini(prompt % ("nothing", facts(shown, ("id", "nameEn", "nameAr", "text")), question.text), key)
    else:
        if not question.filter:
            return Reply(False, [], "(no station or line in the question, so the graph has nothing to look up)")
        shown = found.fitting
        fields = ("id", "nameEn", "nameAr", "category", "stations", "visitorStatus", "statusCheckedOn")
        reply = ask_gemini(prompt % (found.checked, facts(shown, fields), question.text), key)
    # The real assistant also lists the places in search order, and never one that the search did not find.
    return Reply(reply.known, [place["id"] for place in shown if place["id"] in reply.places], reply.text)


def patiently(ask: Callable[[], Reply]) -> Reply:
    for wait in (*BUSY_WAITS_S, None):
        try:
            return ask()
        except Busy as err:
            if wait is None:
                raise LoadError(f"Still busy after several tries ({err}). Run this again later: it continues where it stopped.") from err
            print(f"  busy ({err}), trying again in {wait} seconds")
            time.sleep(wait)
    raise AssertionError("unreachable")


def is_right(question: Question, reply: Reply) -> bool:
    if question.type == "none":
        return not reply.known
    if question.type == "meaning":
        return reply.known and bool(reply.places) and reply.places[0] in question.expected
    named = set(reply.places)
    return question.expected <= named <= question.expected | question.also_ok


def print_search_table(questions: list[Question], found: dict[str, Found]) -> None:
    """How good the search is before Gemini writes anything. Each version gets as many guesses as there are right places."""
    print("\n| Search only | Vectors | Graph + vectors |\n|---|---|---|")
    for type_, name in TYPES.items():
        group = [q for q in questions if q.type == type_ and q.expected]
        if not group:
            continue
        total = sum(len(q.expected) for q in group)
        vectors, both = (sum(len({place["id"] for place in places(found[q.text])[:len(q.expected)]} & q.expected) for q in group)
                         for places in (lambda f: f.ranked, lambda f: f.fitting))
        print(f"| {name}: right places found | {vectors} of {total} | {both} of {total} |")


def print_answer_table(questions: list[Question], replies: dict[str, dict[str, Reply]]) -> None:
    print("\n| Right answers | " + " | ".join(VERSIONS.values()) + " |\n|---|" + "---|" * len(VERSIONS))
    for type_, name in [*TYPES.items(), (None, "All")]:
        group = [q for q in questions if type_ in (None, q.type)]
        cells = [f"{sum(is_right(q, replies[version][q.text]) for q in group)} of {len(group)}" for version in VERSIONS]
        print(f"| {name} | " + " | ".join(cells) + " |")
    lists = [q for q in questions if q.type in ("graph", "both")]
    total = sum(len(q.expected) for q in lists)
    named = {version: [(q, set(replies[version][q.text].places)) for q in lists] for version in VERSIONS}
    print("| Places found in the lists | "
          + " | ".join(f"{sum(len(places & q.expected) for q, places in named[v])} of {total}" for v in VERSIONS) + " |")
    print("| Wrong places in the lists | "
          + " | ".join(str(sum(len(places - q.expected - q.also_ok) for q, places in named[v])) for v in VERSIONS) + " |")


def print_mistakes(questions: list[Question], replies: dict[str, dict[str, Reply]]) -> None:
    for version, name in VERSIONS.items():
        print(f"\n{name}: mistakes")
        for q in questions:
            reply = replies[version][q.text]
            if not is_right(q, reply) and (version != "graph" or q.filter):
                named = set(reply.places)
                print(f"  [{q.type}] {q.text}\n     missing {sorted(q.expected - named)}, wrong {sorted(named - q.expected - q.also_ok)}"
                      f"\n     {reply.text[:220]}")


def read_replies(path: Path) -> dict[str, dict[str, Reply]]:
    saved = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {}
    return {version: {text: Reply(**reply) for text, reply in saved.get(version, {}).items()} for version in VERSIONS}


def write_replies(path: Path, replies: dict[str, dict[str, Reply]]) -> None:
    data = {version: {text: asdict(reply) for text, reply in answers.items()} for version, answers in replies.items()}
    path.write_text(json.dumps(data, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")


def evaluate(replies_file: Path) -> None:
    settings = read_settings()
    questions = read_questions()
    prompt = assistant_prompt()
    replies = read_replies(replies_file)
    vectors = embed([f"task: search result | query: {q.text}" for q in questions], settings.gemini_key)
    with GraphDatabase.driver(settings.neo4j_uri, auth=(settings.neo4j_user, settings.neo4j_password),
                              notifications_min_severity="OFF") as driver:
        found = {q.text: search(driver, q, vector) for q, vector in zip(questions, vectors, strict=True)}
    if any(not f.ranked for f in found.values()):
        raise LoadError("Neo4j has no places yet. Run load.py first.")
    print_search_table(questions, found)

    todo = [(version, q) for q in questions for version in VERSIONS if q.text not in replies[version]]
    print(f"\n{len(todo)} answers to collect.", flush=True)
    for number, (version, q) in enumerate(todo, 1):
        started = time.monotonic()
        reply = patiently(lambda: answer(version, q, found[q.text], prompt, settings.gemini_key))
        replies[version][q.text] = reply
        write_replies(replies_file, replies)
        if number % 20 == 0:
            print(f"  {number} of {len(todo)}", flush=True)
        asked_gemini = version != "graph" or q.filter
        if asked_gemini:
            time.sleep(max(0.0, SECONDS_PER_ANSWER - (time.monotonic() - started)))
    print_answer_table(questions, replies)
    print_mistakes(questions, replies)


def main() -> None:
    sys.stdout.reconfigure(encoding="utf-8")
    try:
        evaluate(Path(sys.argv[1]) if len(sys.argv) > 1 else REPLIES_FILE)
    except LoadError as err:
        sys.exit(f"Stopped: {err}")
    except AuthError:
        sys.exit("Stopped: Neo4j refused the password. Set NEO4J_PASSWORD in masar-backend/.env.")
    except ServiceUnavailable:
        sys.exit("Stopped: Neo4j is not running. Start the database in Neo4j Desktop first.")


if __name__ == "__main__":
    main()
