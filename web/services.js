/*
 * Moto Nav web: οι online υπηρεσίες (όλες δέχονται κλήσεις από browser).
 * BRouter (διαδρομές), TomTom (κίνηση, με δικό σου κλειδί), Photon (αναζήτηση), Overpass (βενζινάδικα, μέρη),
 * Open-Meteo (καιρός), ElevenLabs (φωνές, με δικό σου κλειδί).
 */
(function (root) {
  "use strict";
  const { parseBRouter, parseTomTom, pickTwisty, Geo } = root.MotoNav;
  const BROUTER = "https://brouter.de/brouter";
  const PHOTON = "https://photon.komoot.io";
  const OVERPASS = ["https://overpass-api.de/api/interpreter", "https://overpass.kumi.systems/api/interpreter"];

  const lonlats = (wps) => wps.map((p) => `${p.lon.toFixed(6)},${p.lat.toFixed(6)}`).join("|");
  const nogoParam = (list) => list && list.length ? "&nogos=" + list.map((n) => `${n.lon.toFixed(6)},${n.lat.toFixed(6)},${n.r}`).join("|") : "";

  function explain(t) {
    if (/not mapped|operation killed|no route|target island|position not mapped/i.test(t)) return "Δεν βρέθηκε δρόμος ως εκεί (σημείο μακριά από δρόμο ή σε νησί).";
    if (/profile/i.test(t)) return "Πρόβλημα με το προφίλ διαδρομής. Ξαναδοκίμασε.";
    if (/busy|too many|503|limit/i.test(t)) return "Ο server διαδρομών είναι απασχολημένος. Ξαναδοκίμασε σε λίγο.";
    return "Δεν βγήκε διαδρομή: " + String(t).slice(0, 120);
  }

  async function brouter(wps, profile, params, alt, nogos) {
    const extra = Object.entries(params || {}).map(([k, v]) => `&profile:${k}=${v}`).join("");
    const url = `${BROUTER}?lonlats=${lonlats(wps)}&profile=${encodeURIComponent(profile)}&alternativeidx=${alt || 0}&format=geojson&timode=2${extra}${nogoParam(nogos)}`;
    let res;
    try { res = await fetch(url); } catch (e) { throw new Error("Χωρίς σύνδεση: οι διαδρομές στη web έκδοση θέλουν internet."); }
    const text = await res.text();
    if (!res.ok || text.trim()[0] !== "{") throw new Error(explain(text));
    return parseBRouter(JSON.parse(text));
  }

  // Το δικό μας προφίλ (moto-dirt.brf) ανεβαίνει μία φορά στο BRouter και παίρνει προσωρινό όνομα.
  let customId = null;
  async function customProfile(force) {
    if (customId && !force) return customId;
    const text = await (await fetch("moto-dirt.brf")).text();
    const res = await fetch(`${BROUTER}/profile`, { method: "POST", body: text });
    const j = await res.json();
    if (!j.profileid) throw new Error("Το προφίλ δεν ανέβηκε: " + (j.error || "άγνωστο λάθος"));
    customId = j.profileid;
    return customId;
  }
  async function withCustom(wps, params, alt, nogos) {
    let id = await customProfile(false);
    try { return await brouter(wps, id, params, alt, nogos); }
    catch (e) {
      if (!/προφίλ/.test(e.message)) throw e;
      id = await customProfile(true);
      return brouter(wps, id, params, alt, nogos);
    }
  }

  /**
   * Διαδρομή όπως στην Android: Γρήγορη (car-fast), Στροφές (4 εναλλακτικές, η πιο στριφτή ως 1,6× χρόνο),
   * Χώμα (moto-dirt), Κίνηση (TomTom). Με αποφυγές πλοίων/κύριων/στενών/χώματος → το δικό μας προφίλ σε «δρόμο».
   */
  async function route(wps, o) {
    const nogos = o.nogos || [];
    const common = {};
    if (o.avToll) common.avoid_toll = 1;
    const av = {};
    if (o.avFerry) av.avoid_ferries = 1;
    if (o.avMain) av.avoid_main = 1;
    if (o.avNarrow) av.avoid_narrow = 1;
    if (o.avUnpaved) av.avoid_unpaved = 1;
    const anyAv = Object.keys(av).length > 0;
    if (o.type === "traffic") return (await tomtom(wps, o))[0];
    if (o.type === "dirt") {
      const p = Object.assign({}, common, av);
      delete p.avoid_unpaved;
      return withCustom(wps, p, 0, nogos);
    }
    const road = (params, alt) => anyAv
      ? withCustom(wps, Object.assign({ use_offroad: 0, dirt_preference: 0 }, params, av), alt, nogos)
      : brouter(wps, "car-fast", params, alt, nogos);
    if (o.type === "twisty") {
      const p = Object.assign({ vmax: o.moreCurves ? 60 : 80, avoid_motorways: 1, consider_town: 1 }, common);
      const tries = await Promise.allSettled((o.quick ? [0] : [0, 1, 2, 3]).map((a) => road(p, a)));
      const ok = tries.filter((t) => t.status === "fulfilled").map((t) => t.value);
      if (!ok.length) throw tries[0].reason;
      const pick = pickTwisty(ok, o.moreCurves ? 2.2 : 1.6);
      pick.others = ok.filter((r) => r !== pick);
      return pick;
    }
    const p = Object.assign({ vmax: 110 }, common);
    if (o.avMoto) p.avoid_motorways = 1;
    let r;
    try { r = await road(p, 0); }
    catch (e) {
      if (anyAv || /Χωρίς σύνδεση|Δεν βρέθηκε/.test(e.message)) throw e;
      r = await brouter(wps, "car-vario", p, 0, nogos);
    }
    // Σημείο πάνω σε χωματόδρομο: η «Γρήγορη» σταματάει στην άσφαλτο. Ξανά με χώμα επιτρεπτό (μόνο όπου χρειάζεται).
    if (gap(r, wps) > 60) {
      try {
        const r2 = await withCustom(wps, Object.assign({ use_offroad: 1, dirt_preference: 0 }, p, av), 0, nogos);
        if (gap(r2, wps) < gap(r, wps)) r = r2;
      } catch (e) { /* κρατάμε την πρώτη */ }
    }
    return r;
  }
  /** Πόσο μακριά από την αρχή/το τέλος που ζήτησες έμεινε η διαδρομή (m). */
  function gap(r, wps) {
    const G = root.MotoNav.Geo, p = r.points;
    return Math.max(G.distance(p[0], wps[0]), G.distance(p[p.length - 1], wps[wps.length - 1]));
  }

  /**
   * Ονόματα δρόμων (μόνο BRouter) και φανάρια/ΣΤΟΠ στις στροφές, σε μία ερώτηση στο OpenStreetMap ανά 40 στροφές.
   * Ίδιοι κανόνες με την Android: όνομα = ο δρόμος που περνάει ≤ 18 m από δύο σημεία μετά τη στροφή·
   * φανάρι/ΣΤΟΠ μόνο πάνω στη δική μας γραμμή, 45 m πριν ως 8 m μετά τη στροφή (όχι στον κάθετο δρόμο).
   */
  const osmCache = new Map();
  async function osmInfo(route) {
    const N = root.MotoNav, G = N.Geo;
    const names = route.source !== "tomtom";
    const key = (m) => { const p = N.pointAt(route, m.at); return `${p.lat.toFixed(4)},${p.lon.toFixed(4)},${m.turn}`; };
    const skipName = ["ARRIVE", "ROUNDABOUT", "ROUNDABOUT_LEFT"];
    const ms = route.maneuvers.filter((m) => (names && !skipName.includes(m.turn) && !m.street) || N.CONTROL_TURNS.includes(m.turn)).slice(0, 160);
    const miss = [];
    for (const m of ms) {
      const k = osmCache.get(key(m));
      if (!k) { miss.push(m); continue; }
      if (!m.street && k.street) m.street = k.street;
      if (!m.control) m.control = k.control;
    }
    const start = { at: 0, turn: "STRAIGHT" };
    const wantStart = names && !route.startStreet && route.length > 60;
    const dist = (p, line) => { let b = Infinity; for (let i = 0; i < line.length - 1; i++) b = Math.min(b, G.project(p, line[i], line[i + 1])[1]); return b; };
    for (let c = 0; c < Math.max(1, Math.ceil(miss.length / 40)); c++) {
      const chunk = miss.slice(c * 40, c * 40 + 40);
      const probes = chunk.filter((m) => names && !skipName.includes(m.turn) && !m.street)
        .map((m) => ({ m, a: N.pointAt(route, m.at + 25), b: N.pointAt(route, m.at + 55) }));
      if (c === 0 && wantStart) probes.push({ m: start, a: N.pointAt(route, 20), b: N.pointAt(route, 50) });
      const lights = chunk.filter((m) => N.CONTROL_TURNS.includes(m.turn));
      if (!probes.length && !lights.length) continue;
      let q = "[out:json][timeout:25];(";
      probes.forEach((p) => { q += `way(around:18,${p.a.lat.toFixed(6)},${p.a.lon.toFixed(6)})[highway][name];`; });
      lights.forEach((m) => { const p = N.pointAt(route, m.at - 15); q += `node(around:45,${p.lat.toFixed(6)},${p.lon.toFixed(6)})[highway~"^(traffic_signals|stop)$"];`; });
      q += ");out tags geom;";
      const els = await overpass(q);
      const ways = els.filter((e) => e.geometry && e.tags && e.tags.name).map((e) => ({ name: e.tags["name:el"] || e.tags.name, line: e.geometry.map((g) => ({ lat: g.lat, lon: g.lon })) }));
      const nodes = els.filter((e) => e.type === "node" && e.tags && /^(traffic_signals|stop)$/.test(e.tags.highway))
        .map((e) => ({ p: { lat: e.lat, lon: e.lon }, c: e.tags.highway === "traffic_signals" ? "SIGNALS" : "STOP" }));
      probes.forEach((p) => {
        let best = null, bd = 18;
        ways.forEach((w) => { const d = Math.max(dist(p.a, w.line), dist(p.b, w.line)); if (d < bd) { bd = d; best = w.name; } });
        if (best) p.m.street = best;
      });
      lights.forEach((m) => {
        const from = Math.max(0, m.at - 45), to = Math.min(route.length, m.at + 8);
        const line = []; for (let a = from; a <= to; a += 5) line.push(N.pointAt(route, a));
        const on = nodes.filter((n) => dist(n.p, line) <= 9);
        m.control = on.some((n) => n.c === "SIGNALS") ? "SIGNALS" : on.some((n) => n.c === "STOP") ? "STOP" : null;
      });
      chunk.forEach((m) => osmCache.set(key(m), { street: m.street || null, control: m.control || null }));
    }
    if (start.street) route.startStreet = start.street;
  }

  /** Εναλλακτικές (BRouter alternativeidx 1..3), μόνο λογικές: ως 1,3× χρόνο (ή +2′) και 1,5× μήκος. */
  async function alternatives(wps, o, main) {
    if (o.type === "traffic") {
      const all = await tomtom(wps, Object.assign({}, o, { alternatives: 2 }));
      return all.slice(1);
    }
    const profile = o.type === "dirt" ? await customProfile(false) : "car-fast";
    const p = o.type === "twisty" ? { vmax: 80, avoid_motorways: 1 } : Object.assign({ vmax: 110 }, o.avMoto ? { avoid_motorways: 1 } : {});
    if (o.avToll) p.avoid_toll = 1;
    const tries = await Promise.allSettled([1, 2, 3].map((a) => brouter(wps, profile, p, a, o.nogos)));
    return tries.filter((t) => t.status === "fulfilled").map((t) => t.value)
      .filter((r) => r.duration <= Math.max(main.duration * 1.3, main.duration + 120) && r.length <= main.length * 1.5)
      .filter((r) => Math.abs(r.length - main.length) > 50 || Math.abs(r.duration - main.duration) > 20);
  }

  async function tomtom(wps, o) {
    if (!o.ttKey) throw new Error("Για «Κίνηση» βάλε δωρεάν κλειδί TomTom: Ρυθμίσεις → Κλειδιά.");
    const pts = wps.map((p) => `${p.lat.toFixed(6)},${p.lon.toFixed(6)}`).join(":");
    let url = `https://api.tomtom.com/routing/1/calculateRoute/${pts}/json?key=${encodeURIComponent(o.ttKey)}` +
      "&traffic=true&routeType=fastest&travelMode=motorcycle&instructionsType=coded&language=el-GR&computeTravelTimeFor=all";
    if (o.alternatives) url += `&maxAlternatives=${o.alternatives}`;
    if (o.avToll) url += "&avoid=tollRoads";
    if (o.avMoto) url += "&avoid=motorways";
    if (o.avFerry) url += "&avoid=ferries";
    if (o.avUnpaved) url += "&avoid=unpavedRoads";
    let res;
    try { res = await fetch(url); } catch (e) { throw new Error("Χωρίς σύνδεση."); }
    if (res.status === 403 || res.status === 401) throw new Error("Το κλειδί TomTom δεν δέχτηκε. Έλεγξέ το στις Ρυθμίσεις → Κλειδιά.");
    if (!res.ok) throw new Error("Το TomTom δεν βρήκε διαδρομή.");
    return parseTomTom(await res.json());
  }

  // ---------- Αναζήτηση (ίδια λογική με την Android) ----------
  // Photon σε κάθε γράμμα (και εκδοχές με τόνο, και ο δρόμος χωρίς αριθμό)· στο Enter και Nominatim·
  // με κλειδί TomTom και TomTom (ξέρει σχεδόν όλους τους αριθμούς σπιτιών). Ταξινόμηση: πόσο ταιριάζει
  // το όνομα, μετά πόλεις/χωριά, μετά η απόσταση.
  const snorm = (s) => (s || "").toLowerCase().normalize("NFD").replace(/\p{Mn}+/gu, "").replace(/ς/g, "σ").trim();
  const STREET_TYPES = new Set(["λεωφορος", "λεωφ", "λ", "οδος", "οδ", "πλατεια", "πλ", "παροδος", "παρ", "πεζοδρομος", "εθνικη", "επαρχιακη", "οδου", "λεωφορου", "πλατειας"]);
  const STREET_KINDS = new Set(["street", "road", "residential", "primary", "secondary", "tertiary", "trunk", "motorway", "unclassified", "living_street", "service",
    "pedestrian", "primary_link", "secondary_link", "tertiary_link", "trunk_link", "track", "house"]);
  const PLACE_KINDS = new Set(["city", "town", "village", "hamlet", "suburb", "municipality", "locality", "neighbourhood", "quarter", "island", "administrative", "county", "state", "region"]);
  function expandAbbr(q) {
    return q.replace(/(^|\s)(λεωφ\.?|λ\.|λ)(?=\s)/giu, "$1Λεωφόρος").replace(/(^|\s)(πλ\.?)(?=\s)/giu, "$1Πλατεία").replace(/(^|\s)(οδ\.?)(?=\s)/giu, "$1Οδός").replace(/\s+/g, " ").trim();
  }
  const stripType = (s) => { const w = snorm(s).split(/[\s,.]+/).filter(Boolean); while (w.length && STREET_TYPES.has(w[0])) w.shift(); return w.join(" "); };
  const ACC = { α: "ά", ε: "έ", η: "ή", ι: "ί", ο: "ό", υ: "ύ", ω: "ώ" };
  const DIPH = new Set(["αι", "ει", "οι", "ου", "υι", "αυ", "ευ"]);
  function accentVariants(q) {
    const words = q.trim().split(/\s+/).filter(Boolean);
    let ti = -1;
    words.forEach((w, i) => { if (w.length >= 4 && /^[α-ωΑ-Ως]+$/.test(w) && (ti < 0 || w.length > words[ti].length)) ti = i; });
    if (ti < 0) return [];
    let w = words[ti].toLowerCase();
    if (w.endsWith("σ")) w = w.slice(0, -1) + "ς";
    const nuc = [];
    for (let i = 0; i < w.length; i++) {
      if (!ACC[w[i]]) continue;
      if (i + 1 < w.length && DIPH.has(w.substr(i, 2))) { nuc.push(i + 1); i++; continue; }
      nuc.push(i);
    }
    if (nuc.length < 2) return [];
    return nuc.slice(-3).reverse().map((pos) => {
      const acc = w.slice(0, pos) + ACC[w[pos]] + w.slice(pos + 1);
      const c = words.slice(); c[ti] = acc; return c.join(" ");
    });
  }
  function splitNumber(q) {
    const t = q.trim();
    let m = /^(.*\D)[\s,]+(\d+\p{L}?)$/u.exec(t);
    if (m && m[1].trim().replace(/,$/, "").length >= 3) return [m[1].trim().replace(/,$/, ""), m[2]];
    m = /^(\d+\p{L}?)[\s,]+(\D.*)$/u.exec(t);
    if (m && m[2].trim().length >= 3) return [m[2].trim(), m[1]];
    return null;
  }
  function textScore(query, name) {
    const q = snorm(query), n = snorm(name);
    if (!q) return 3;
    if (n === q) return 0;
    const qc = stripType(query), nc = stripType(name);
    if (qc && nc === qc) return 0;
    if (n.startsWith(q)) return 1;
    if (qc && (nc.startsWith(qc) || nc.endsWith(" " + qc))) return 1;
    const words = n.split(/[\s,.\-]+/).filter(Boolean);
    if (words.includes(q)) return 1;
    if (n.includes(q)) return 2;
    const stem = q.length >= 6 ? q.slice(0, -2) : q;
    if (stem.length >= 4 && words.some((x) => x.startsWith(stem))) return 2;
    return 3;
  }
  function looseMatch(query, name) {
    const qw = snorm(query).split(/[\s,.\-]+/).filter((x) => x.length >= 3);
    if (!qw.length) return false;
    const nw = snorm(name).split(/[\s,.\-&]+/).filter(Boolean);
    return qw.every((q) => { const k = Math.min(4, q.length); return nw.some((x) => x.length >= k && x.slice(0, k) === q.slice(0, k)); });
  }
  const getJson = async (url, ms) => {
    const ctl = new AbortController();
    const t = setTimeout(() => ctl.abort(), ms || 6000);
    try { const r = await fetch(url, { signal: ctl.signal }); if (!r.ok) throw new Error(r.status); return await r.json(); } finally { clearTimeout(t); }
  };
  function parsePhoton(j) {
    const seen = new Set();
    return (j.features || []).map((f) => {
      const p = f.properties || {};
      const street = [p.street, p.housenumber].filter(Boolean).join(" ");
      const town = p.city || p.district || p.locality || "";
      const name = p.name || street || town;
      if (!name) return null;
      const sub = [street !== name ? street : "", town !== name ? town : "", p.county || p.state || "", (p.countrycode || "").toUpperCase() !== "GR" ? p.country : ""]
        .filter(Boolean).filter((x, i, a) => a.indexOf(x) === i).join(", ");
      const it = { lat: f.geometry.coordinates[1], lon: f.geometry.coordinates[0], name, sub, kind: p.housenumber && !p.name ? "house" : p.osm_value || "" };
      const k = name + "|" + it.lat.toFixed(4) + "|" + it.lon.toFixed(4);
      if (seen.has(k)) return null;
      seen.add(k);
      return it;
    }).filter(Boolean);
  }
  function parseNominatim(arr) {
    return (arr || []).map((o) => {
      const a = o.address || {};
      const road = [a.road, a.house_number].filter(Boolean).join(" ");
      const name = o.name || road || String(o.display_name || "").split(",")[0];
      if (!name) return null;
      const town = a.city || a.town || a.village || a.municipality || a.suburb || "";
      const sub = [road !== name ? road : "", town !== name ? town : "", a.county || a.state_district || a.state || "", (a.country_code || "") !== "gr" ? a.country : ""]
        .filter(Boolean).filter((x, i, l) => l.indexOf(x) === i).join(", ");
      return { lat: +o.lat, lon: +o.lon, name, sub, kind: a.house_number ? "house" : o.addresstype || o.type || "" };
    }).filter(Boolean);
  }
  function parseTomTomSearch(j) {
    return (j.results || []).map((o) => {
      const a = o.address || {}, pos = o.position;
      if (!pos) return null;
      const street = [a.streetName, a.streetNumber].filter(Boolean).join(" ");
      const poi = o.poi && o.poi.name;
      const name = poi || street || a.municipality || a.freeformAddress;
      if (!name) return null;
      const sub = [street !== name ? street : "", (a.municipalitySubdivision || a.municipality) !== name ? a.municipalitySubdivision || a.municipality : "", a.countrySecondarySubdivision]
        .filter(Boolean).filter((x, i, l) => l.indexOf(x) === i).join(", ");
      const kind = { "Point Address": "house", "Address Range": "house", Street: "street", Geography: "town" }[o.type] || "poi";
      return { lat: pos.lat, lon: pos.lon, name, sub, kind };
    }).filter(Boolean);
  }
  function rank(query, primary, secondary, near) {
    const split = splitNumber(query);
    const nameQ = split ? split[0] : query, num = split && split[1];
    const numRe = num ? new RegExp("(^|\\s)" + num.replace(/[.*+?^${}()|[\]\\]/g, "\\$&") + "($|\\s)") : null;
    const all = [];
    const add = (list, bonus) => list.forEach((p, i) => {
      let sc = textScore(nameQ, p.name.replace(/\s*\d+\p{L}?$/u, ""));
      if (numRe) sc += numRe.test(p.name) ? -0.3 : 0.2;
      if (PLACE_KINDS.has(p.kind)) sc -= 1.2;
      if (near) sc += Math.log10(Geo.distance(near, p) / 1000 + 1) * 0.6;
      all.push({ p, sc: sc + i * 0.03 + bonus });
    });
    add(secondary, 0); add(primary, 0.01);
    const out = [];
    all.sort((a, b) => a.sc - b.sc).forEach(({ p }) => {
      if (!out.some((o) => snorm(o.name) === snorm(p.name) && Geo.distance(o, p) < (PLACE_KINDS.has(p.kind) ? 3000 : 300))) out.push(p);
    });
    const top = out[0];
    const streetHit = out.some((x) => STREET_KINDS.has(x.kind) && textScore(nameQ, x.name) <= 1);
    if (near && !num && !streetHit && !(top && PLACE_KINDS.has(top.kind) && textScore(nameQ, top.name) === 0)) {
      const close = out.filter((x) => !PLACE_KINDS.has(x.kind) && !STREET_KINDS.has(x.kind) && Geo.distance(near, x) <= 5000 && looseMatch(nameQ, x.name))
        .sort((a, b) => Geo.distance(near, a) - Geo.distance(near, b));
      if (close.length) return close.concat(out.filter((x) => !close.includes(x))).slice(0, 20);
    }
    // Έγραψες αριθμό αλλά βρέθηκε μόνο ο δρόμος: το λέμε, για να μη νομίζεις ότι σε πάει στην πόρτα.
    if (numRe) out.forEach((p) => { if (STREET_KINDS.has(p.kind) && p.kind !== "house" && !numRe.test(p.name)) p.sub = [`χωρίς τον αριθμό ${num}`, p.sub].filter(Boolean).join(" · "); });
    return out.slice(0, 20);
  }
  async function search(q0, near, opts) {
    const o = opts || {};
    const q = expandAbbr(q0);
    if (q.length < 2) return [];
    const ph = (t) => `${PHOTON}/api/?q=${encodeURIComponent(t)}&limit=15` + (near ? `&lat=${near.lat.toFixed(5)}&lon=${near.lon.toFixed(5)}` : "");
    const split = splitNumber(q);
    const variants = accentVariants(split ? split[0] : q).map((v) => (split ? `${v} ${split[1]}` : v));
    const ms = o.thorough ? 10000 : 5000;
    const jobs = [getJson(ph(q), ms).then(parsePhoton)]
      .concat(variants.map((v) => getJson(ph(v), ms).then(parsePhoton)))
      .concat(split ? [split[0]].concat(accentVariants(split[0])).map((v) => getJson(ph(v), ms).then(parsePhoton)) : []);
    const second = [];
    if (o.thorough) second.push(getJson("https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=1&limit=10&accept-language=el&q=" + encodeURIComponent(q) +
      (near ? `&viewbox=${near.lon - 1},${near.lat + 1},${near.lon + 1},${near.lat - 1}` : ""), ms).then(parseNominatim));
    if (o.ttKey && q.length >= 3) second.push(getJson(`https://api.tomtom.com/search/2/search/${encodeURIComponent(q)}.json?limit=10&countrySet=GR&language=el-GR&typeahead=${o.thorough ? "false" : "true"}&key=${encodeURIComponent(o.ttKey)}` +
      (near ? `&lat=${near.lat.toFixed(5)}&lon=${near.lon.toFixed(5)}` : ""), ms).then(parseTomTomSearch));
    const r1 = await Promise.allSettled(jobs), r2 = await Promise.allSettled(second);
    if (r1.concat(r2).every((r) => r.status === "rejected")) throw new Error("offline");
    const val = (rs) => rs.filter((r) => r.status === "fulfilled").flatMap((r) => r.value);
    return rank(q, val(r1), val(r2), near);
  }
  async function reverse(p) {
    try {
      const r = await fetch(`${PHOTON}/reverse?lat=${p.lat}&lon=${p.lon}&limit=1`);
      const j = await r.json();
      const f = j.features && j.features[0];
      if (!f) return null;
      const q = f.properties;
      return q.name || [q.street, q.housenumber].filter(Boolean).join(" ") || q.city || null;
    } catch (e) { return null; }
  }

  // ---------- Διόδια μοτοσικλέτας (κατηγορία 1), ίδιος πίνακας 2026 με την Android ----------
  const tnorm = (s) => s.toLowerCase().normalize("NFD").replace(/\p{Mn}+/gu, "").replace(/ς/g, "σ").trim();
  const TS = (road, name, stems, main, price, status, last) => ({ road, name, stems: stems.split(",").map(tnorm), main, price, status: status || "OK", last: last || null });
  const OL = "Ολυμπία Οδός", MO = "Μορέας", NO = "Νέα Οδός", IO = "Ιόνια Οδός", KO = "Κεντρική Οδός", AE = "Αυτοκινητόδρομος Αιγαίου", EG = "Εγνατία Οδός";
  const TOLLS = [
    TS("Γέφυρα Ρίου–Αντιρρίου", "Γέφυρα Ρίου–Αντιρρίου", "αντιρρι,χαριλαος,gefyra", null, 2.50),
    TS(OL, "Ελευσίνας", "ελευσιν", true, 1.70), TS(OL, "Ισθμού", "ισθμ", true, 1.50), TS(OL, "Κιάτου", "κιατ", true, 1.90),
    TS(OL, "Ελαιώνα", "ελαιων", true, 2.70), TS(OL, "Ρίου", "ριου", true, 1.90), TS(OL, "Πατρών", "πατρ", true, 2.50),
    TS(OL, "Πύργου", "πυργ", true, 1.50), TS(OL, "Νέας Περάμου", "περαμ", false, 1.10), TS(OL, "Πάχης", "παχη", false, 0.70),
    TS(OL, "Αγίων Θεοδώρων", "θεοδωρ", false, 0.40), TS(OL, "Ζευγολατιού", "ζευγολατ", false, 0.60), TS(OL, "Κιάτου (πλευρικός)", "κιατ", false, 0.70),
    TS(OL, "Δερβενίου", "δερβεν", false, 1.10), TS(OL, "Ακράτας", "ακρατ", false, 1.40), TS(OL, "Καλαβρύτων", "καλαβρυτ", false, 2.00),
    TS(OL, "Δρεπάνου", "δρεπαν", false, 1.40), TS(OL, "Κάτω Αχαΐας", "αχαι", false, 1.50), TS(OL, "Αμαλιάδας", "αμαλιαδ", false, 0.90),
    TS(MO, "Σπαθοβουνίου", "σπαθοβουν", true, 2.00), TS(MO, "Νεστάνης", "νεσταν", true, 1.90), TS(MO, "Γέφυρας Μάναρη", "μαναρ", true, 1.60),
    TS(MO, "Βελιγοστής", "βελιγοστ", true, 1.00), TS(MO, "Καλαμάτας", "καλαματ", true, 1.50), TS(MO, "Πετρίνας", "πετριν", true, 2.40),
    TS(MO, "Παραδεισίων", "παραδεισ", false, 0.60), TS(MO, "Αρφαρών", "αρφαρ", false, 0.60), TS(MO, "Θουρίας", "θουρι", false, 0.40),
    TS("Αττική Οδός", "Αττική Οδός (είσοδος)", "αττικ", null, 1.25),
    TS(NO, "Αφίδνες", "αφιδν", true, 2.70, "OP"), TS(NO, "Καπανδρίτι", "καπανδριτ", false, 1.65, "OP"),
    TS(NO, "Μαλακάσα", "μαλακασα", false, 1.15, "OP"), TS(NO, "Οινόφυτα", "οινοφυτ", false, 0.55, "OP"),
    TS(NO, "Θήβα", "θηβ", true, 3.20, "OP"), TS(NO, "Θήβα (πλευρικός)", "θηβ", false, 1.25, "OP"),
    TS(NO, "Τραγάνα", "τραγαν", true, 3.15, "OP"), TS(NO, "Τραγάνα (πλευρικός)", "τραγαν", false, 2.55, "OP"),
    TS(IO, "Κλόκοβα", "κλοκοβ", true, 2.50), TS(IO, "Γαβρολίμνη", "γαβρολιμν", false, 1.75), TS(IO, "Μεσολόγγι", "μεσολογγ", false, 1.05),
    TS(IO, "Αγγελόκαστρο", "αγγελοκαστρ", true, 2.90), TS(IO, "Κουβαράς", "κουβαρα", false, 1.35), TS(IO, "Μενίδι", "μενιδ", true, 2.50),
    TS(IO, "Άρτα", "αρτα", false, 0.60), TS(IO, "Γοργόμυλος", "γοργομυλ", false, 0.85), TS(IO, "Τέροβο", "τεροβ", true, 2.55),
    TS(KO, "Αγία Τριάδα", "αγια τριαδα", true, 1.45, "OP"), TS(KO, "Μώλος", "μωλο", false, 0.25, "OP"),
    TS(KO, "Μπράλος (Θερμοπύλες)", "μπραλ,θερμοπυλ", false, 0.50, "OP"), TS(KO, "Μαυρομαντήλα", "μαυρομαντηλ", true, 1.55, "OP"),
    TS(KO, "Αγία Μαρίνα", "αγια μαρινα", false, 1.00, "OP"), TS(KO, "Στυλίδα", "στυλιδ", false, 0.50, "OP"),
    TS(KO, "Λιανοκλάδι", "λιανοκλαδ", true, 1.40, "OP"), TS(KO, "Ανάβρα", "αναβρ", false, 1.50, "OP"),
    TS(KO, "Σοφάδες", "σοφαδ", true, 2.60, "OP"), TS(KO, "Προάστιο", "προαστι", false, 0.85, "OP"),
    TS(KO, "Τρίκαλα", "τρικαλ", true, 2.25, "OP"), TS(KO, "Τρίκαλα (πλευρικός)", "τρικαλ", false, 0.60, "OP"),
    TS(KO, "Καλαμπάκα", "καλαμπακ", false, 0.65, "OP"), TS(KO, "Οξύνεια", "οξυνει", true, 3.15, "OP"),
    TS(KO, "Αγιόφυλλο", "αγιοφυλλ", false, 1.10, "OP"),
    TS(AE, "Πελασγία", "πελασγ", true, null, "OLD", "2,60 (2024)"), TS(AE, "Μοσχοχώρι", "μοσχοχωρ", true, null, "OLD", "3,00 (2024)"),
    TS(AE, "Μακρυχώρι", "μακρυχωρ", true, null, "OLD", "1,90 (2024)"), TS(AE, "Λεπτοκαρυά", "λεπτοκαρυ", true, null, "OLD", "2,40 (2024)"),
    TS(AE, "Κλειδί", "κλειδ,αιγινι", true, null, "OLD", "1,70 (2024)"), TS(AE, "Γλύφα", "γλυφ", false, null, "OLD", "1,90 (2024)"),
    TS(AE, "Βελεστίνο", "βελεστιν", false, null, "OLD", "0,90 (2024)"), TS(AE, "Μ. Μοναστήρι", "μοναστηρ", false, null, "OLD", "1,40 (2024)"),
    TS(AE, "Κιλελέρ", "κιλελερ", false, null, "OLD", "1,80 (2024)"), TS(AE, "Γυρτώνη", "γυρτων", false, null, "OLD", "0,50 (2024)"),
    TS(AE, "Ευαγγελισμός", "ευαγγελισμ", false, null, "OLD", "0,90 (2024)"), TS(AE, "Πυργετός", "πυργετ", false, null, "OLD", "1,30 (2024)"),
    TS(AE, "Πλαταμώνας", "πλαταμων", false, null, "OLD", "0,50 (2024)"),
    ...["Τύρια:τυρι", "Παμβώτιδα:παμβωτιδ", "Μαλακάσι:μαλακασι", "Σιάτιστα:σιατιστ", "Πολύμυλος:πολυμυλ", "Μάλγαρα:μαλγαρ", "Ανάληψη:αναληψ",
      "Ασπροβάλτα:ασπροβαλτ", "Μουσθένη:μουσθεν", "Καβάλα:καβαλ", "Ίασμος:ιασμ", "Μέστη:μεστη", "Αρδάνιο:αρδανι", "Ιεροπηγή:ιεροπηγ",
      "Εύζωνοι:ευζων", "Στρυμονικό:στρυμονικ", "Προμαχώνας:προμαχων"].map((x) => { const [n, st] = x.split(":"); return TS(EG, n, st, true, null, "MISSING"); }),
    TS("Ζεύξη Ακτίου–Πρέβεζας", "Σήραγγα Ακτίου", "ακτι,πρεβεζ", null, null, "OLD", "0,70 (2021)"),
  ];
  function tollMatch(osmName, main) {
    const n = " " + tnorm(osmName) + " ";
    const hits = TOLLS.filter((t) => t.stems.some((s) => s && n.includes(s)));
    if (!hits.length) return null;
    if (hits.length === 1 || main == null) return hits[0];
    return hits.find((t) => t.main === main) || hits[0];
  }
  /** Κουτιά κατά μήκος της διαδρομής (~25 km το καθένα), για ερωτήσεις μόνο κοντά στη γραμμή. */
  function routeBoxes(route, pad) {
    const out = [];
    let box = null, startAt = 0;
    route.points.forEach((p, i) => {
      if (!box) { box = [p.lat, p.lon, p.lat, p.lon]; startAt = route.cum[i]; }
      box = [Math.min(box[0], p.lat), Math.min(box[1], p.lon), Math.max(box[2], p.lat), Math.max(box[3], p.lon)];
      if (route.cum[i] - startAt > 25000) { out.push(box); box = null; }
    });
    if (box) out.push(box);
    return out.map((b) => [b[0] - pad, b[1] - pad, b[2] + pad, b[3] + pad].map((v) => v.toFixed(4)).join(","));
  }
  /** Σταθμοί διοδίων που περνάει η διαδρομή, με τιμή μοτοσικλέτας (ή «άγνωστη»). */
  async function tollsOnRoute(route) {
    const q = `[out:json][timeout:50];(${routeBoxes(route, 0.003).map((b) => `node["barrier"="toll_booth"](${b});`).join("")})->.t;.t out body;way(bn.t)["highway"];out body;`;
    const els = await overpass(q);
    const nodeMain = {};
    els.filter((e) => e.type === "way").forEach((w) => {
      const hw = (w.tags && w.tags.highway) || "";
      const main = /_link$/.test(hw) ? false : /^(motorway|trunk|primary)$/.test(hw) ? true : null;
      if (main == null) return;
      (w.nodes || []).forEach((id) => { nodeMain[id] = (nodeMain[id] == null ? true : nodeMain[id]) && main; });
    });
    const on = els.filter((e) => e.type === "node").map((e) => {
      const t = e.tags || {};
      const name = [t["name:el"], t.name, t.operator].filter(Boolean).join(" ");
      const near = root.MotoNav.nearestOnRoute(route, { lat: e.lat, lon: e.lon });
      return near.d <= 35 ? { along: near.along, name, st: tollMatch(name, nodeMain[e.id]) } : null;
    }).filter(Boolean).sort((a, b) => a.along - b.along);
    const out = [];
    on.forEach((t) => { if (!out.length || t.along - out[out.length - 1].along >= 250) out.push(t); });
    const known = out.reduce((s, t) => s + (t.st && t.st.price != null ? t.st.price : 0), 0);
    return { list: out, known, unknown: out.filter((t) => !t.st || t.st.price == null).length };
  }

  // ---------- «Επόμενα στη διαδρομή» (βενζίνη, καφέ, φαγητό, νερό) ----------
  const NEXT_Q = { FUEL: 'nwr["amenity"="fuel"]', CAFE: 'nwr["amenity"="cafe"]', FOOD: 'nwr["amenity"~"^(restaurant|fast_food)$"]', WATER: 'node["amenity"="drinking_water"]' };
  async function nextOnRoute(route, kinds) {
    if (!kinds.length) return [];
    const boxes = routeBoxes(route, 0.002);
    const q = `[out:json][timeout:50];(${kinds.map((k) => boxes.map((b) => `${NEXT_Q[k]}(${b});`).join("")).join("")});out center tags 2000;`;
    const els = await overpass(q);
    const out = [];
    els.forEach((el) => {
      const p = centerOf(el); if (!p) return;
      const t = el.tags || {};
      const k = t.amenity === "fuel" ? "FUEL" : t.amenity === "cafe" ? "CAFE" : t.amenity === "drinking_water" ? "WATER" : "FOOD";
      if (!kinds.includes(k)) return;
      const near = root.MotoNav.nearestOnRoute(route, p);
      if (near.d <= 150) out.push({ k, along: near.along, name: t.name || "" });
    });
    return out.sort((a, b) => a.along - b.along);
  }

  // ---------- Overpass ----------
  async function overpass(query) {
    let last;
    for (const url of OVERPASS) {
      try {
        const res = await fetch(url, { method: "POST", body: "data=" + encodeURIComponent(query), headers: { "Content-Type": "application/x-www-form-urlencoded" } });
        if (!res.ok) { last = new Error("Overpass " + res.status); continue; }
        return (await res.json()).elements || [];
      } catch (e) { last = e; }
    }
    throw last || new Error("Overpass");
  }
  const centerOf = (e) => (e.lat != null ? { lat: e.lat, lon: e.lon } : e.center ? { lat: e.center.lat, lon: e.center.lon } : null);

  const CATEGORIES = {
    fuel: { label: "Βενζινάδικα", emoji: "⛽", q: 'nwr["amenity"="fuel"]', tt: "7311" },
    cafe: { label: "Καφέ", emoji: "☕", q: 'nwr["amenity"="cafe"]', tt: "9376" },
    food: { label: "Φαγητό", emoji: "🍽", q: 'nwr["amenity"~"^(restaurant|fast_food)$"]', tt: "7315" },
    sleep: { label: "Ύπνος", emoji: "🛏", q: 'nwr["tourism"~"^(hotel|guest_house|hostel|camp_site)$"]', tt: "7314,7360" },
    moto: { label: "Συνεργεία μηχανών", emoji: "🔧", q: 'nwr["shop"~"^(motorcycle|motorcycle_repair)$"]' },
    view: { label: "Θέα", emoji: "🏞", q: 'nwr["tourism"="viewpoint"]', tt: "7337" },
    wash: { label: "Πλυντήριο", emoji: "🧽", q: 'nwr["amenity"="car_wash"]', tt: "9155" },
    water: { label: "Νερό", emoji: "💧", q: 'node["amenity"="drinking_water"]' },
  };
  async function category(key, near, radiusM, ttKey) {
    const c = CATEGORIES[key];
    // Με κλειδί TomTom: γρήγορο (1–2″). Αλλιώς ή αν δεν βρει τίποτα: OpenStreetMap (Overpass).
    if (ttKey && c.tt) {
      try {
        const j = await getJson(`https://api.tomtom.com/search/2/nearbySearch/.json?lat=${near.lat.toFixed(6)}&lon=${near.lon.toFixed(6)}&radius=${radiusM || 8000}&limit=50&categorySet=${c.tt}&language=el-GR&key=${encodeURIComponent(ttKey)}`, 8000);
        const l = parseTomTomSearch(j).map((p) => Object.assign(p, { d: Geo.distance(near, p) })).sort((a, b) => a.d - b.d);
        if (l.length) return l;
      } catch (e) { /* OpenStreetMap */ }
    }
    const els = await overpass(`[out:json][timeout:25];${c.q}(around:${radiusM || 8000},${near.lat},${near.lon});out center tags 60;`);
    return els.map((e) => {
      const p = centerOf(e);
      if (!p) return null;
      const t = e.tags || {};
      return { lat: p.lat, lon: p.lon, name: t["name:el"] || t.name || t.brand || c.label, sub: [t.brand, t["addr:street"]].filter(Boolean).join(" · "),
        d: Geo.distance(near, p) };
    }).filter(Boolean).sort((a, b) => a.d - b.d).slice(0, 60);
  }

  /** Βενζινάδικα κοντά στη διαδρομή (≤ 300 m), με τη θέση τους πάνω της. */
  async function fuelOnRoute(route) {
    let s = 90, w = 180, n = -90, e = -180;
    route.points.forEach((p) => { s = Math.min(s, p.lat); n = Math.max(n, p.lat); w = Math.min(w, p.lon); e = Math.max(e, p.lon); });
    const pad = 0.004;
    const els = await overpass(`[out:json][timeout:25];nwr["amenity"="fuel"](${s - pad},${w - pad},${n + pad},${e + pad});out center tags 400;`);
    const out = [];
    els.forEach((el) => {
      const p = centerOf(el);
      if (!p) return;
      const near = root.MotoNav.nearestOnRoute(route, p);
      if (near.d > 300) return;
      const t = el.tags || {};
      out.push({ lat: p.lat, lon: p.lon, name: t.brand || t.name || "Βενζινάδικο", along: near.along });
    });
    return out.sort((a, b) => a.along - b.along);
  }

  // Μέρη για μηχανόβιους (ίδιο ερώτημα με την Android): ανά κελί 0,25°, κρατιούνται 30 μέρες.
  const SPOT_KINDS = {
    VIEW: { label: "Θέα", emoji: "🏞" }, PASS: { label: "Αυχένας", emoji: "⛰" }, WATER: { label: "Νερό", emoji: "💧" },
    BIKER_CAFE: { label: "Στέκι μηχανόβιων", emoji: "☕" }, MOTO_SHOP: { label: "Συνεργείο μηχανών", emoji: "🔧" },
    WASH: { label: "Πλυντήριο", emoji: "🚿" }, PICNIC: { label: "Στάση/πικνίκ", emoji: "🧺" },
  };
  function spotKind(t) {
    if (t.tourism === "viewpoint") return "VIEW";
    if (t.mountain_pass === "yes") return "PASS";
    if (t.amenity === "drinking_water" || t.natural === "spring") return "WATER";
    if (t.shop === "motorcycle" || t.shop === "motorcycle_repair") return "MOTO_SHOP";
    if (t.amenity === "car_wash") return "WASH";
    if (t.tourism === "picnic_site") return "PICNIC";
    if (t.motorcycle === "yes" || t["motorcycle:friendly"] === "yes") return "BIKER_CAFE";
    return null;
  }
  async function spotsCell(i, j) {
    const key = `motonav.spots.${i}.${j}`;
    try {
      const c = JSON.parse(localStorage.getItem(key) || "null");
      if (c && Date.now() - c.t < 30 * 864e5) return c.list;
    } catch (e) { /* */ }
    const s = i * 0.25, w = j * 0.25, n = s + 0.25, e = w + 0.25;
    const els = await overpass(`[out:json][timeout:25][bbox:${s},${w},${n},${e}];(nwr["tourism"="viewpoint"];node["mountain_pass"="yes"];node["amenity"="drinking_water"];node["natural"="spring"]["drinking_water"!="no"];nwr["shop"~"^(motorcycle|motorcycle_repair)$"];nwr["amenity"="car_wash"];nwr["tourism"="picnic_site"];nwr["amenity"~"^(cafe|bar|restaurant)$"]["motorcycle"="yes"];);out center tags 3000;`);
    const list = els.map((el) => {
      const p = centerOf(el);
      const t = el.tags || {};
      const k = p && spotKind(t);
      if (!k) return null;
      return { id: el.type + el.id, k, lat: +p.lat.toFixed(5), lon: +p.lon.toFixed(5), n: t["name:el"] || t.name || "", ele: t.ele || "" };
    }).filter(Boolean);
    try { localStorage.setItem(key, JSON.stringify({ t: Date.now(), list })); } catch (e) { /* γεμάτο */ }
    return list;
  }

  // ---------- Καιρός ----------
  const SKY = (code) => code >= 95 ? "⛈" : code >= 71 && code <= 86 ? "❄" : code >= 51 ? "🌧" : code >= 45 ? "🌫" : code >= 2 ? "⛅" : "☀";
  async function weatherNow(p) {
    const r = await fetch(`https://api.open-meteo.com/v1/forecast?latitude=${p.lat.toFixed(3)}&longitude=${p.lon.toFixed(3)}&current=temperature_2m,weather_code,wind_speed_10m`);
    const c = (await r.json()).current;
    return { temp: Math.round(c.temperature_2m), icon: SKY(c.weather_code), wind: c.wind_speed_10m };
  }
  /** Καιρός πάνω στη διαδρομή την ώρα που θα περάσεις (σημεία ανά ~15 km). */
  async function weatherOnRoute(route) {
    const n = Math.min(12, Math.max(2, Math.ceil(route.length / 15000)));
    const samples = [];
    for (let k = 0; k <= n; k++) {
      const at = (route.length * k) / n;
      samples.push({ at, p: root.MotoNav.pointAt(route, at), t: Date.now() + route.duration * (at / route.length) * 1000 });
    }
    const lats = samples.map((s) => s.p.lat.toFixed(3)).join(","), lons = samples.map((s) => s.p.lon.toFixed(3)).join(",");
    const r = await fetch(`https://api.open-meteo.com/v1/forecast?latitude=${lats}&longitude=${lons}&hourly=precipitation_probability,weather_code,temperature_2m,wind_speed_10m&forecast_days=2&timezone=auto`);
    let j = await r.json();
    if (!Array.isArray(j)) j = [j];
    return samples.map((s, i) => {
      const h = j[i] && j[i].hourly;
      if (!h) return null;
      let best = 0, bd = Infinity;
      h.time.forEach((t, k) => { const d = Math.abs(new Date(t).getTime() - s.t); if (d < bd) { bd = d; best = k; } });
      return { at: s.at, rain: h.precipitation_probability[best], code: h.weather_code[best], temp: h.temperature_2m[best], wind: h.wind_speed_10m[best] };
    }).filter(Boolean);
  }
  function weatherBad(w) {
    if (w.code >= 95) return "καταιγίδα";
    if (w.code >= 71 && w.code <= 86) return "χιόνι";
    if (w.rain >= 50) return "βροχή";
    if (w.wind >= 45) return "δυνατός αέρας";
    if (w.temp <= 2) return "παγωνιά";
    return null;
  }

  // ---------- ElevenLabs ----------
  async function elevenVoices(key) {
    const r = await fetch("https://api.elevenlabs.io/v1/voices", { headers: { "xi-api-key": key } });
    if (!r.ok) throw new Error("Το κλειδί ElevenLabs δεν δέχτηκε.");
    return ((await r.json()).voices || []).filter((v) => v.category === "premade" || v.category === "generated")
      .map((v) => ({ id: v.voice_id, name: v.name, preview: v.preview_url, desc: [v.labels && v.labels.gender, v.labels && v.labels.accent].filter(Boolean).join(" · ") }));
  }
  async function elevenSpeak(key, voiceId, text, en) {
    const r = await fetch(`https://api.elevenlabs.io/v1/text-to-speech/${voiceId}?output_format=mp3_44100_64`, {
      method: "POST",
      headers: { "xi-api-key": key, "Content-Type": "application/json" },
      body: JSON.stringify({ text, model_id: "eleven_flash_v2_5", language_code: en ? "en" : "el" }),
    });
    if (!r.ok) throw new Error("ElevenLabs " + r.status);
    return URL.createObjectURL(await r.blob());
  }

  root.MotoServices = { splitNumber, accentVariants, expandAbbr, textScore, osmInfo, tollsOnRoute, nextOnRoute, route, alternatives, search, reverse, category, CATEGORIES, fuelOnRoute, SPOT_KINDS, spotsCell,
    weatherNow, weatherOnRoute, weatherBad, elevenVoices, elevenSpeak };
})(typeof window !== "undefined" ? window : globalThis);
