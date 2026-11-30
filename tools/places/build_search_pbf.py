#!/usr/bin/env python3
"""
Offline αναζήτηση για μια χώρα (ή μόνο ταχυδρομικοί κώδικες), από φιλτραρισμένο .osm.pbf του Geofabrik.

    python build_search_pbf.py in.pbf out.tsv [--bbox S,W,N,E] [--only-postcodes]

Γραμμές (tab), με έτοιμο «κανονικοποιημένο» κλειδί για γρήγορη αναζήτηση στο κινητό
(πεζά, χωρίς τόνους/διαλυτικά, ς→σ, ß→ss — ίδιο με το PlaceParsers.normalize της εφαρμογής):
    P  όνομα  κλειδί  lat  lon  είδος          (πόλη, χωριό, συνοικία…)
    S  όνομα  κλειδί  lat  lon  περιοχή        (δρόμος, μία φορά ανά ~3 km)
    Z  ΤΚ     ΤΚ      lat  lon  περιοχή        (ταχυδρομικός κώδικας: μέσος όρος των διευθύνσεων)
Με --only-postcodes γράφει μόνο «ΤΚ \t lat \t lon \t περιοχή» (για το gr-postcodes.tsv της εφαρμογής).
"""
import math, sys, unicodedata
from collections import Counter, defaultdict
import osmium

PLACE_KINDS = {"city", "town", "village", "hamlet", "suburb", "neighbourhood", "quarter", "locality", "isolated_dwelling", "island"}
HW = set("motorway trunk primary secondary tertiary unclassified residential living_street pedestrian service track road "
         "motorway_link trunk_link primary_link secondary_link tertiary_link".split())


def norm(s):
    d = unicodedata.normalize("NFD", s.lower())
    return "".join(ch for ch in d if unicodedata.category(ch) != "Mn").replace("ς", "σ").replace("ß", "ss").strip()


def clean(s, n=80):
    return " ".join(s.replace("\t", " ").split())[:n]


class H(osmium.SimpleHandler):
    def __init__(self, bbox, only_pc):
        super().__init__()
        self.bbox = bbox
        self.only_pc = only_pc
        self.places = []
        self.streets = {}
        self.pc = defaultdict(lambda: [0.0, 0.0, 0, Counter()])

    def inside(self, lat, lon):
        if not self.bbox:
            return True
        s, w, n, e = self.bbox
        return s <= lat <= n and w <= lon <= e

    def add_pc(self, t, lat, lon):
        code = t.get("addr:postcode")
        if not code:
            return
        code = "".join(code.split())[:10]
        if not code or not any(ch.isdigit() for ch in code):
            return
        g = self.pc[code]
        g[0] += lat
        g[1] += lon
        g[2] += 1
        city = t.get("addr:city") or t.get("addr:place") or ""
        if city:
            g[3][clean(city, 40)] += 1

    def node(self, n):
        if not n.location.valid():
            return
        lat, lon = n.location.lat, n.location.lon
        if not self.inside(lat, lon):
            return
        t = n.tags
        self.add_pc(t, lat, lon)
        if not self.only_pc and t.get("place") in PLACE_KINDS and "name" in t:
            self.places.append((clean(t["name"]), lat, lon, t["place"]))

    def way(self, w):
        t = w.tags
        pc = "addr:postcode" in t
        st = (not self.only_pc) and t.get("highway") in HW and "name" in t
        if not (pc or st):
            return
        locs = [nd.location for nd in w.nodes if nd.location.valid()]
        if not locs:
            return
        mid = locs[len(locs) // 2]
        lat, lon = mid.lat, mid.lon
        if not self.inside(lat, lon):
            return
        if pc:
            self.add_pc(t, lat, lon)
        if st:
            name = clean(t["name"])
            key = (norm(name), int(lat / 0.03), int(lon / 0.03))  # ~3 km
            if key not in self.streets:
                self.streets[key] = (name, lat, lon)


def main():
    args = sys.argv[1:]
    only_pc = "--only-postcodes" in args
    bbox = None
    if "--bbox" in args:
        bbox = [float(x) for x in args[args.index("--bbox") + 1].split(",")]
    src, out = [a for a in args if not a.startswith("--") and "," not in a][:2]
    h = H(bbox, only_pc)
    h.apply_file(src, locations=True, idx="flex_mem")

    # Η πιο κοντινή πόλη/χωριό/συνοικία, για το «πού είναι» κάθε δρόμου/ΤΚ.
    grid = defaultdict(list)
    for p in h.places:
        grid[(int(p[1] * 10), int(p[2] * 10))].append(p)
    rank = {"suburb": 0, "neighbourhood": 0, "quarter": 0, "village": 1, "town": 1, "city": 2, "hamlet": 3}

    def area_of(lat, lon):
        best, bd = None, 1e9
        gx, gy = int(lat * 10), int(lon * 10)
        c = math.cos(math.radians(lat))
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                for a in grid.get((gx + dx, gy + dy), []):
                    d = (a[1] - lat) ** 2 + ((a[2] - lon) * c) ** 2
                    d *= 1 + 0.15 * rank.get(a[3], 3)
                    if d < bd:
                        best, bd = a, d
        return best[0] if best else ""

    n_p = n_s = n_z = 0
    with open(out, "w", encoding="utf-8") as f:
        for code, (la, lo, k, cities) in sorted(h.pc.items()):
            if k < 2 and not only_pc:
                continue
            lat, lon = la / k, lo / k
            area = cities.most_common(1)[0][0] if cities else area_of(lat, lon)
            if only_pc:
                f.write(f"{code}\t{lat:.5f}\t{lon:.5f}\t{area}\n")
            else:
                f.write(f"Z\t{code}\t{norm(code)}\t{lat:.5f}\t{lon:.5f}\t{area}\n")
            n_z += 1
        if not only_pc:
            for name, lat, lon, kind in h.places:
                f.write(f"P\t{name}\t{norm(name)}\t{lat:.5f}\t{lon:.5f}\t{kind}\n")
                n_p += 1
            for name, lat, lon in h.streets.values():
                f.write(f"S\t{name}\t{norm(name)}\t{lat:.5f}\t{lon:.5f}\t{area_of(lat, lon)}\n")
                n_s += 1
    print(f"{out}: {n_p} μέρη, {n_s} δρόμοι, {n_z} ΤΚ")


if __name__ == "__main__":
    main()
