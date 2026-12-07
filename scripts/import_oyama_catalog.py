"""Build the offline supplement from a pinned Oyama Journal archive and PW API snapshot.

The PsychonautWiki snapshot is the response from querying substances with their
canonical name, article URL, and roas { name duration { ... } }. No personal
journal data, dosing ranges, compiled site code, or article prose are imported.
"""

import argparse
import collections
import json
import re
import unicodedata
import zipfile
from pathlib import Path
from urllib.parse import quote, unquote, urlsplit


REPO = Path(__file__).resolve().parents[1]
ASSETS = REPO / "app/src/main/assets/substances"
ROUTES = {
    "oral", "sublingual", "buccal", "insufflated", "rectal", "transdermal",
    "subcutaneous", "intramuscular", "intravenous", "smoked", "inhaled",
}
UNITS = {"s": "seconds", "min": "minutes", "h": "hours", "d": "days"}
PHASES = ("onset", "comeup", "peak", "offset", "afterglow", "total")
WIKI_HOSTS = {"psychonautwiki.org", "en.psychonautwiki.org", "m.psychonautwiki.org"}
CATEGORIES = {
    "Psychedelic": "psychedelic", "Depressant": "depressant", "Opioid": "opioid",
    "Stimulant": "stimulant", "Antidepressant": "antidepressant",
    "Antipsychotic": "antipsychotic", "Cannabinoid": "cannabinoid",
    "Nootropic": "nootropic", "Empathogen": "entactogen", "Dissociative": "dissociative",
    "Deliriant": "deliriant",
}
TARGET_ACTIONS = {
    "antagonist", "agonist", "inhibitor", "partial agonist", "inverse agonist",
    "blocker", "positive modulator", "activator", "modulator", "ligand",
}


def read(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


def identity(text):
    return " ".join(unicodedata.normalize("NFC", text).casefold().split())


def article_key(url, hosts, path_prefix):
    parts = urlsplit(url)
    if parts.scheme == "https" and parts.hostname in hosts and parts.path.startswith(path_prefix):
        return identity(unquote(parts.path[len(path_prefix):]).replace("_", " "))
    return ""


def source_links(record):
    return [link["url"] for link in record.get("helpfulLinks", []) if link.get("url")]


def identity_source(record, wiki_record):
    qid = record.get("wikidata", "")
    if re.fullmatch(r"Q[1-9]\d*", qid):
        return f"https://www.wikidata.org/wiki/{qid}"
    if wiki_record:
        return wiki_record["url"]
    name = identity(record["name"])
    for url in source_links(record):
        if article_key(url, WIKI_HOSTS | {"en.wikipedia.org"}, "/wiki/") == name:
            return url
        parts = urlsplit(url)
        if parts.scheme == "https" and parts.hostname == "pubchem.ncbi.nlm.nih.gov":
            if re.fullmatch(r"/compound/[1-9]\d*", parts.path):
                return url
    return None


def numeric_range(minimum, maximum, units):
    if units not in UNITS.values() or not isinstance(minimum, (int, float)):
        return None
    maximum = minimum if maximum is None else maximum
    if not isinstance(maximum, (int, float)) or not 0 <= minimum <= maximum <= 10000:
        return None
    return {"min": minimum, "max": maximum, "units": units}


def formatted_range(value):
    if not isinstance(value, str):
        return None
    match = re.fullmatch(r"\s*(\d+(?:\.\d+)?)(?:\s*[-–]\s*(\d+(?:\.\d+)?))?\s*(s|min|h|d)\s*", value)
    if not match:
        return None
    minimum, maximum, unit = match.groups()
    return numeric_range(float(minimum), float(maximum) if maximum else None, UNITS[unit])


def can_draw(duration):
    total = duration.get("total", {})
    return total.get("max", 0) > 0 or all(
        key in duration and duration[key]["max"] > 0 for key in ("onset", "comeup", "peak", "offset")
    )


def valid_cas(text):
    if not isinstance(text, str) or not re.fullmatch(r"\d{2,7}-\d{2}-\d", text):
        return False
    digits = text.replace("-", "")
    return sum(i * int(n) for i, n in enumerate(reversed(digits[:-1]), 1)) % 10 == int(digits[-1])


def articles_from(record, key):
    item = record.get(key) or {}
    url = item.get("url") or ""
    if (item.get("source") == "Wikipedia" and article_key(url, {"en.wikipedia.org"}, "/wiki/")) or (
        item.get("source") == "PsychonautWiki" and article_key(url, WIKI_HOSTS, "/wiki/")
    ):
        return item, url
    return {}, None


def half_life_label(value):
    if not isinstance(value, str):
        return None
    text = re.sub(r"\bseconds?\b", "s", value.lower())
    text = re.sub(r"\bmin(?:ute)?s?\b", "min", text)
    text = re.sub(r"\b(?:hours?|hrs?)\b", "h", text)
    text = re.sub(r"\bdays?\b", "d", text).replace(" to ", "–")
    parsed = formatted_range(text)
    if not parsed or parsed["min"] <= 0:
        return None
    token = next(k for k, v in UNITS.items() if v == parsed["units"])
    low, high = parsed["min"], parsed["max"]
    return f"{low:g}–{high:g} {token}" if low != high else f"{low:g} {token}"


def reference_groups(index_item, record):
    result = []

    def add(title, url, facts=None):
        result.append({"label": title, "url": url, "facts": facts or {}})

    cid = index_item.get("cid")
    formula = record.get("formula")
    if isinstance(cid, int) and cid > 0 and isinstance(formula, str) and re.fullmatch(r"[A-Z][A-Za-z0-9+\-·.()]{0,95}", formula):
        chemistry = {"formula": formula}
        mass = record.get("molarMass")
        if isinstance(mass, (int, float)) and 0 < mass < 100000:
            chemistry["molar_mass"] = f"{mass:g} g/mol"
        if valid_cas(record.get("cas")):
            chemistry["cas"] = record["cas"]
        add("pubchem", f"https://pubchem.ncbi.nlm.nih.gov/compound/{cid}", chemistry)

    pharmacology, article = articles_from(record, "pharmacology")
    if article:
        facts = {}
        kind = pharmacology.get("kind")
        if isinstance(kind, str) and 0 < len(kind) <= 140:
            facts["class"] = kind.replace(";", " ·")
        for row in pharmacology.get("body", []):
            if row.get("what") == "halfLife" and (label := half_life_label(row.get("says"))):
                facts["half_life"] = label
            if row.get("what") == "brokenDown":
                enzymes = re.findall(r"\bCYP\d[A-Z]\d*\b", row.get("says", ""), flags=re.I)
                if enzymes:
                    facts["enzymes"] = " · ".join(dict.fromkeys(x.upper() for x in enzymes))
        if "half_life" not in facts:
            for row in record.get("durationRows", []):
                source = row.get("source") or {}
                if row.get("roa") == "General" and source.get("name") == "Wikipedia infobox":
                    source_key = article_key(source.get("url", ""), {"en.wikipedia.org"}, "/wiki/")
                    article_key_value = article_key(article, {"en.wikipedia.org"}, "/wiki/")
                    if source_key and source_key == article_key_value and (label := half_life_label(row.get("halfLife"))):
                        facts["half_life"] = label
                        break
        add("pharmacology", article, facts)

    guide = (record.get("pharmacology") or {}).get("guide")
    if isinstance(guide, int) and guide > 0:
        targets = {}
        for row in record["pharmacology"].get("acts", []):
            action = row["how"]
            if action not in TARGET_ACTIONS:
                continue
            names = [name for name in row.get("on", []) if isinstance(name, str) and 0 < len(name) <= 100]
            if names:
                targets[action.replace(" ", "_")] = " · ".join(dict.fromkeys(names))
        if targets:
            add("targets", f"https://www.guidetopharmacology.org/GRAC/LigandDisplayForward?ligandId={guide}", targets)

    uses, use_url = articles_from(record, "uses")
    if use_url:
        facts = {}
        for name in ("brands", "routes"):
            value = uses.get(name)
            if isinstance(value, str) and 0 < len(value) <= 115 and not re.search(r"\d+\s*(?:mg|mcg|µg|ml)\b", value, re.I):
                facts[name] = value.replace(";", " ·")
        add("uses", use_url, facts)
    _, side_effect_url = articles_from(record, "sideEffects")
    if side_effect_url:
        add("side_effects", side_effect_url)
    return result


def timings(record, wiki_record):
    candidates = {}
    if wiki_record:
        for route in wiki_record.get("roas") or []:
            name = route["name"].lower()
            duration = route.get("duration") or {}
            ranges = {
                phase: parsed for phase in PHASES if (value := duration.get(phase)) and
                (parsed := numeric_range(value.get("min"), value.get("max"), value.get("units")))
            }
            if name in ROUTES and can_draw(ranges):
                candidates[name] = {"name": name, "duration": ranges, "durationSource": wiki_record["url"]}

    if record.get("durationSources") == "FreeODwiki":
        source = next((url for url in source_links(record) if urlsplit(url).hostname == "freeodwiki.org"
                       and url.startswith("https://")), None)
        if source:
            for row in record.get("durationRows", []):
                name = row["roa"].lower()
                ranges = {
                    phase: parsed for phase in PHASES
                    if (parsed := formatted_range(row.get("afterEffects" if phase == "afterglow" else phase)))
                }
                if name in ROUTES and name not in candidates and not row.get("source") and can_draw(ranges):
                    candidates[name] = {"name": name, "duration": ranges, "durationSource": source}
    return list(candidates.values())


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("oyama_archive", type=Path)
    cli.add_argument("psychonautwiki_json", type=Path)
    cli.add_argument("--revision", required=True)
    args = cli.parse_args()
    if not re.fullmatch(r"[0-9a-f]{40}", args.revision):
        cli.error("--revision must be the full Oyama commit hash")

    current = {entry["name"]: entry for path in (ASSETS / "root").glob("*.json")
               if not path.name.startswith("_") and (entry := read(path))}
    current_by_name = {identity(name): name for name in current}
    alias_counts = collections.Counter(identity(alias) for record in current.values()
                                        for alias in record.get("commonNames", []) if alias)
    known_ids = {record["url"].rsplit("/", 1)[-1] for record in current.values()
                 if record["url"].startswith("https://www.wikidata.org/wiki/")}
    known_ids.update(entry["source"].rsplit("/", 1)[-1]
                     for entry in read(ASSETS / "wikidata_identities.json").values())

    wiki_rows = read(args.psychonautwiki_json)
    if isinstance(wiki_rows, dict):
        wiki_rows = wiki_rows["data"]["substances"]
    wiki_by_name = {identity(d["name"]): d for d in wiki_rows
                    if article_key(d.get("url", ""), WIKI_HOSTS, "/wiki/")}
    wiki_by_article = {article_key(d["url"], WIKI_HOSTS, "/wiki/"): d for d in wiki_by_name.values()}
    stats = collections.Counter()
    entries = {}
    supplements = {}
    with zipfile.ZipFile(args.oyama_archive) as archive:
        root = archive.namelist()[0].split("/", 1)[0]
        if root.rsplit("-", 1)[-1] != args.revision:
            cli.error("the archive must correspond to --revision")
        base = f"{root}/public/data"
        index = json.loads(archive.read(f"{base}/index.json"))
        for row in index:
            stats["upstream"] += 1
            if row.get("learn"):
                continue
            slug = row["id"]
            detail = json.loads(archive.read(f"{base}/substances/{slug}.json"))
            name = detail["name"]
            name_key = identity(name)
            existing_name = current_by_name.get(name_key)
            wiki_record = wiki_by_name.get(name_key)
            if wiki_record is None:
                wiki_record = next((wiki_by_article[k] for link in source_links(detail)
                                    if (k := article_key(link, WIKI_HOSTS, "/wiki/")) in wiki_by_article), None)
            timing_rows = timings(detail, wiki_record)
            oyama_url = f"https://odyama.top/s/{quote(slug, safe='')}"

            if existing_name:
                # Never add a generic curve over an existing curve or formulation-specific profile.
                covered = {r["name"].lower() for r in current[existing_name].get("roas", [])
                           if r.get("duration") or r.get("kinetics")}
                new_routes = [r for r in timing_rows if r["name"] not in covered]
                supplements[existing_name] = {
                    "name": existing_name, "roas": new_routes, "supplementalCatalogUrl": oyama_url,
                    "references": reference_groups(row, detail),
                }
                stats["additional route curves"] += len(new_routes)
                stats["already present"] += 1
                continue
            if name_key in alias_counts or detail.get("wikidata") in known_ids:
                stats["potential duplicates skipped"] += 1
                continue
            source = identity_source(detail, wiki_record)
            if not source:
                stats["insufficient source for identity"] += 1
                continue
            aliases = detail.get("aliases") or []
            if isinstance(aliases, str):
                aliases = aliases.split(", ")
            entries[name] = {
                "name": name,
                "url": source,
                "supplementalCatalogUrl": oyama_url,
                "commonNames": list(dict.fromkeys(a.strip() for a in aliases
                                                  if a.strip() and identity(a) != name_key)),
                "categories": [CATEGORIES.get(detail.get("category"), "tentative")],
                "isApproved": False,
                "localizedNames": {lang: detail[key] for lang, key in (("zh_cn", "zhHans"), ("zh_tw", "zh"))
                                   if isinstance(detail.get(key), str) and detail[key].strip()},
                "roas": timing_rows,
                "references": reference_groups(row, detail),
            }
            stats["new identities"] += 1
            stats["new identity curves"] += len(timing_rows)
            stats["new identities with curves"] += bool(timing_rows)
    result = {
        "revision": args.revision,
        "source": f"https://github.com/SmirnovaOyama/journal-mahiro-uk/tree/{args.revision}/public/data",
        "entries": entries,
        "supplements": supplements,
    }
    (ASSETS / "oyama_catalog.json").write_text(
        json.dumps(result, ensure_ascii=False, sort_keys=True, separators=(",", ":")) + "\n",
        encoding="utf-8",
    )
    print(dict(stats))


if __name__ == "__main__":
    main()
