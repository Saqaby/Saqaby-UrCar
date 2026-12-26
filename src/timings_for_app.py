"""android/app/src/main/assets/timings.json and ayahs.bin, for «ختمة على قدر الطريق» (run by .github/workflows/timings.yml):

- how long each surah is in the very files the khatma plays (khatma.json's reciters with all 114), read from the files'
  own headers by ffprobe: a few KB of each, nothing kept;
- where each ayah ends, from mp3quran.net's own API (/api/v3/ayat_timing) for the recitations it has timed. A surah's
  timing is taken only when it has every ayah, in order, and its last ayah ends where OUR file ends (within 3 s), so a
  timing of another recording is never used. Nothing is guessed: a surah without that has zeros in ayahs.bin.

timings.json: {"dur": {id: [114 lengths in tenths of a second, 0: not known]}, "ayahs": [ids in ayahs.bin's order]}
ayahs.bin: for each of those ids 6236 big-endian uint16, each ayah's length in hundredths of a second.
"""
import json, struct, subprocess, sys, time, urllib.request
from concurrent.futures import ThreadPoolExecutor

A = "android/app/src/main/assets/"
UA = "UrCar-build"
def get(url):
    for t in range(4):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": UA}), timeout=60) as r: return json.load(r)
        except Exception as e:
            if t == 3: print("GET", url, e); return None
            time.sleep(3 * (t + 1))
def length(url):
    for t in range(3):
        p = subprocess.run(["ffprobe", "-v", "error", "-user_agent", UA, "-show_entries", "format=duration", "-of", "csv=p=0", url], capture_output=True, text=True, timeout=120)
        try: return float(p.stdout.strip())
        except ValueError: time.sleep(2 * (t + 1))
    return 0

k = json.load(open(A + "khatma.json", encoding="utf-8"))
rs = [r for r in k["reciters"] if "surahs" not in r]
count = [s["ayahs"] for s in k["surahs"]]
reads = get("https://www.mp3quran.net/api/v3/ayat_timing/reads") or []
print("timed recitations:", len(reads))
for r in reads: print("  ", r.get("id"), r.get("name"), "|", r.get("rewaya"), "|", r.get("folder_url"), r.get("soar_count"))

jobs = [(r["id"], s, r["server"] + "%03d.mp3" % s) for r in rs for s in range(1, 115)]
with ThreadPoolExecutor(8) as ex: got = list(ex.map(lambda j: length(j[2]), jobs))
dur = {r["id"]: [0] * 114 for r in rs}
for (i, s, _), d in zip(jobs, got): dur[i][s - 1] = round(d * 10)
for i, d in dur.items(): print(i, "missing", d.count(0), "hours %.1f" % (sum(d) / 36000), "baqarah %.1f min" % (d[1] / 600))

import re
norm = lambda s: re.sub("[ً-ْـ]", "", s).replace("أ", "ا").replace("إ", "ا").replace("آ", "ا").replace("ة", "ه").replace("ى", "ي").replace(" ", "")
ids, blob = [], b""
for r in rs:
    best = None
    for x in reads:
        a, b = norm(x.get("name", "")), norm(r["name"])
        if not (a and (a in b or b in a)) or "حفص" not in x.get("rewaya", "حفص"): continue
        with ThreadPoolExecutor(6) as ex: t = list(ex.map(lambda s: get("https://www.mp3quran.net/api/v3/ayat_timing?surah=%d&read=%s" % (s, x["id"])), range(1, 115)))
        ok, out, off = 0, [], []
        for s in range(114):
            l = sorted((v for v in (t[s] or []) if isinstance(v, dict) and int(v.get("ayah", 0)) >= 1), key=lambda v: int(v["ayah"]))
            ends = [float(v["end_time"]) / 1000 for v in l]
            good = [int(v["ayah"]) for v in l] == list(range(1, count[s] + 1)) and all(q > p for p, q in zip([0] + ends, ends)) and dur[r["id"]][s] > 0
            if good: off.append(round(ends[-1] - dur[r["id"]][s] / 10, 1))
            good = good and abs(ends[-1] - dur[r["id"]][s] / 10) <= 3
            cs = [round(e * 100) for e in ends]
            d = [q - p for p, q in zip([0] + cs, cs)]
            if good and max(d) < 65536: ok += 1; out += d
            else: out += [0] * count[s]
        print(r["id"], "read", x["id"], "surahs that fit:", ok, "| end minus file, sample:", off[:12])
        if best is None or ok > best[0]: best = (ok, out)
    if best and best[0] >= 60: ids.append(r["id"]); blob += struct.pack(">6236H", *best[1])
assert len(blob) == len(ids) * 12472
known = sum(1 for d in dur.values() for v in d if v)
assert known > .9 * len(jobs), known
json.dump({"note": "made by src/timings_for_app.py", "dur": dur, "ayahs": ids}, open(A + "timings.json", "w"), separators=(",", ":"))
open(A + "ayahs.bin", "wb").write(blob)
print("lengths known", known, "of", len(jobs), "| ayahs timed for", ids)
