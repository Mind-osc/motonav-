/*
 * Streetwolf web: σχεδίαση διαδρομής (όπως ο editor της Android). Πατάς σημεία στον χάρτη (ή τα βρίσκεις με
 * αναζήτηση)· κάθε νέο κομμάτι βγάζει εναλλακτικές για να διαλέξεις· κάτω φαίνεται το σύνολο με τα διόδια.
 * Την αποθηκεύεις με όνομα (Ρυθμίσεις → Σελιδοδείκτες και διαδρομές) και την ξεκινάς όποτε θες.
 */
(function () {
  "use strict";
  const A = window.App, SV = window.MotoServices, N = window.MotoNav;
  const { P, S, map, store, toast, esc } = A;
  const { Geo, Phrases, Gpx } = N;
  const $ = (id) => document.getElementById(id);

  const ui = document.createElement("div");
  ui.id = "planner";
  ui.className = "planner hidden";
  ui.innerHTML = `
    <div class="pl-top safe-top" id="plTop">
      <button class="sq" id="plBack" aria-label="Πίσω">←</button>
      <input id="plQ" type="search" placeholder="Αναζήτηση σημείου…" autocomplete="off" enterkeyhint="search">
    </div>
    <div id="plRes" class="pl-res list hidden"></div>
    <div class="pl-panel" id="plPanel">
      <div id="plHint" class="pl-hint"></div>
      <div class="pl-sum"><b id="plKm" class="num"></b><span id="plTime" class="green num"></span><span id="plTolls" class="muted"></span></div>
      <div class="chips pl-types">
        <button data-t="fast">Γρήγορη</button><button data-t="twisty">Στροφές</button><button data-t="dirt">Χώμα</button>
        <span class="pl-sep"></span>
        <button data-av="avMoto">Χωρίς εθνικές</button><button data-av="avToll">Χωρίς διόδια</button>
      </div>
      <div class="chips pl-tools">
        <button id="plHere">📍 Από εδώ</button><button id="plUndo">↶ Αναίρεση</button><button id="plDel" class="hidden">🗑 Σβήσε</button>
        <button id="plLoop">🔁 Κυκλική</button><button id="plRev">⇅ Ανάποδα</button><button id="plFit">⤢ Όλη η διαδρομή</button><button id="plClear">Καθάρισμα</button>
      </div>
      <div class="pl-actions"><button id="plSave" class="btn sec">💾 Αποθήκευση</button><button id="plGo" class="btn pri">Ξεκίνα</button></div>
    </div>`;
  document.body.appendChild(ui);

  // Κατάσταση: σημεία, κομμάτια (με επιλογές), ενεργό κομμάτι (δείχνει τις εναλλακτικές), επιλεγμένο σημείο.
  const PL = { pts: [], legs: [], active: null, sel: null, type: "twisty", avMoto: false, avToll: false, editId: null, name: null, tolls: null };

  // ---------- Στρώματα ----------
  const empty = { type: "FeatureCollection", features: [] };
  function layers() {
    if (map.getSource("pl-line")) return;
    ["pl-opt", "pl-line", "pl-pts", "pl-gap"].forEach((id) => map.addSource(id, { type: "geojson", data: empty }));
    const before = A.firstLabel();
    map.addLayer({ id: "pl-opt", type: "line", source: "pl-opt", layout: { "line-cap": "round", "line-join": "round" },
      paint: { "line-color": "#8A8F9C", "line-width": ["interpolate", ["linear"], ["zoom"], 8, 4, 16, 10], "line-opacity": 0.9 } }, before);
    map.addLayer({ id: "pl-opt-hit", type: "line", source: "pl-opt", paint: { "line-color": "#000", "line-width": 24, "line-opacity": 0.01 } });
    map.addLayer({ id: "pl-opt-label", type: "symbol", source: "pl-opt", layout: { "symbol-placement": "line-center", "text-field": ["get", "label"],
      "text-font": ["Noto Sans Bold"], "text-size": 14, "text-allow-overlap": true }, paint: { "text-color": "#fff", "text-halo-color": "#111", "text-halo-width": 2.2 } });
    map.addLayer({ id: "pl-casing", type: "line", source: "pl-line", layout: { "line-cap": "round", "line-join": "round" },
      paint: { "line-color": A.accentNow(), "line-width": ["interpolate", ["linear"], ["zoom"], 8, 6, 16, 14] } }, before);
    map.addLayer({ id: "pl-main", type: "line", source: "pl-line", layout: { "line-cap": "round", "line-join": "round" },
      paint: { "line-color": "#FFFFFF", "line-width": ["interpolate", ["linear"], ["zoom"], 8, 3, 16, 8] } }, before);
    map.addLayer({ id: "pl-gap", type: "line", source: "pl-gap", paint: { "line-color": "#FFFFFF", "line-width": 3, "line-dasharray": [1.2, 1.2] } }, before);
    map.addLayer({ id: "pl-pts", type: "circle", source: "pl-pts", paint: { "circle-radius": ["case", ["get", "sel"], 15, 12], "circle-color": A.accentNow(),
      "circle-stroke-color": ["case", ["get", "sel"], "#FFFFFF", "#0E0F13"], "circle-stroke-width": 3 } });
    map.addLayer({ id: "pl-pts-n", type: "symbol", source: "pl-pts", layout: { "text-field": ["get", "n"], "text-font": ["Noto Sans Bold"], "text-size": 12,
      "text-allow-overlap": true, "text-ignore-placement": true }, paint: { "text-color": "#0E0F13" } });
  }
  const line = (pts) => ({ type: "LineString", coordinates: pts.map((p) => [p.lon, p.lat]) });
  function draw() {
    if (!S.planner) return;
    layers();
    const legs = PL.legs.map((l) => l && l.options && l.options[l.chosen]).filter(Boolean);
    map.getSource("pl-line").setData({ type: "FeatureCollection", features: legs.map((r) => ({ type: "Feature", properties: {}, geometry: line(r.points) })) });
    // Ως το σημείο, όπου δεν φτάνει δρόμος: διακεκομμένη.
    const gaps = [];
    PL.legs.forEach((l, i) => {
      const r = l && l.options && l.options[l.chosen];
      if (!r) return;
      const end = PL.pts[i + 1], last = r.points[r.points.length - 1];
      if (Geo.distance(end, last) > 40) gaps.push({ type: "Feature", properties: {}, geometry: line([last, end]) });
    });
    map.getSource("pl-gap").setData({ type: "FeatureCollection", features: gaps });
    const act = PL.active != null ? PL.legs[PL.active] : null;
    const opts = act && act.options && act.options.length > 1 ? act.options : [];
    const best = opts.length ? Math.min(...opts.map((r) => r.duration)) : 0;
    map.getSource("pl-opt").setData({ type: "FeatureCollection", features: opts.map((r, i) => i === act.chosen ? null : {
      type: "Feature", properties: { i, label: `+${Math.max(0, Math.round((r.duration - best) / 60))}′ · ${Phrases.short(r.length)}` }, geometry: line(r.points) }).filter(Boolean) });
    map.getSource("pl-pts").setData({ type: "FeatureCollection", features: PL.pts.map((p, i) => ({ type: "Feature",
      properties: { n: i === 0 ? "A" : String(i), sel: PL.sel === i }, geometry: { type: "Point", coordinates: [p.lon, p.lat] } })) });
    summary();
  }

  // ---------- Υπολογισμός κομματιών ----------
  const opts = () => A.opts({ type: PL.type, avMoto: PL.avMoto, avToll: PL.avToll, quick: false });
  async function computeLeg(i) {
    const a = PL.pts[i], b = PL.pts[i + 1];
    if (!a || !b) return;
    PL.legs[i] = { loading: true, options: null, chosen: 0 };
    hint();
    try {
      const o = opts();
      const main = await SV.route([a, b], o);
      let alts = (main.others || []).slice();
      if (PL.type !== "twisty") try { alts = alts.concat(await SV.alternatives([a, b], o, main)); } catch (e) { /* μόνο η κύρια */ }
      const all = [main].concat(alts.filter((r) => Math.abs(r.length - main.length) > 50 || Math.abs(r.duration - main.duration) > 20)).slice(0, 4);
      if (PL.legs[i] && PL.pts[i] === a && PL.pts[i + 1] === b) PL.legs[i] = { options: all, chosen: 0 };
    } catch (e) {
      if (PL.pts[i] === a && PL.pts[i + 1] === b) {
        // Χωρίς δρόμο: ευθεία γραμμή (διακεκομμένη), για να μη χαθεί το σημείο.
        PL.legs[i] = { options: [N.makeRoute([a, b], [null, null], [], null)], chosen: 0, straight: true };
        toast("Δεν βγήκε διαδρομή: " + (e.message || ""), 3500);
      }
    }
    draw(); totals(); hint();
  }
  function recomputeAll() {
    PL.legs = PL.pts.slice(1).map(() => null);
    PL.active = PL.pts.length > 1 ? PL.pts.length - 2 : null;
    for (let i = 0; i < PL.pts.length - 1; i++) computeLeg(i);
    draw();
  }
  function merged() {
    const rs = PL.legs.map((l) => l && l.options && l.options[l.chosen]).filter(Boolean);
    if (!rs.length) return null;
    const pts = [];
    rs.forEach((r) => r.points.forEach((p, k) => { if (!(pts.length && k === 0)) pts.push(p); }));
    const dur = rs.reduce((s, r) => s + r.duration, 0);
    return N.makeRoute(pts, pts.map(() => null), [], dur);
  }
  let tollT = 0;
  function totals() {
    clearTimeout(tollT);
    PL.tolls = null;
    summary();
    const r = merged();
    if (!r || PL.legs.some((l) => !l || l.loading)) return;
    tollT = setTimeout(async () => {
      try { const t = await SV.tollsOnRoute(r); PL.tolls = t; summary(); } catch (e) { /* χωρίς διόδια */ }
    }, 600);
  }
  function summary() {
    const r = merged();
    $("plKm").textContent = r ? Phrases.short(r.length) : "";
    $("plTime").textContent = r ? dur(r.duration) : "";
    const t = PL.tolls;
    $("plTolls").textContent = t && t.list && t.list.length ? `€ ${t.known.toFixed(2).replace(".", ",")}${t.unknown ? " +;" : ""} διόδια` : "";
  }
  function dur(s) { const m = Math.round(s / 60); return m < 60 ? `${m}′` : `${Math.floor(m / 60)} ω ${m % 60}′`; }
  function hint() {
    const loading = PL.legs.some((l) => l && l.loading);
    const act = PL.active != null ? PL.legs[PL.active] : null;
    $("plHint").textContent = loading ? "Υπολογίζω…" : !PL.pts.length ? "Πάτα στον χάρτη το σημείο εκκίνησης (ή «📍 Από εδώ»)." :
      PL.pts.length === 1 ? "Πάτα το επόμενο σημείο: βγαίνουν εναλλακτικές για να διαλέξεις." :
      act && act.options && act.options.length > 1 ? "Πάτα μια γκρι γραμμή για να τη διαλέξεις, ή συνέχισε με το επόμενο σημείο." : "Πάτα το επόμενο σημείο, ή αποθήκευσε / ξεκίνα.";
    $("plDel").classList.toggle("hidden", PL.sel == null);
    ["plUndo", "plLoop", "plRev", "plFit", "plClear"].forEach((id) => { $(id).disabled = !PL.pts.length; });
    $("plSave").disabled = $("plGo").disabled = PL.pts.length < 2 || loading;
    ui.querySelectorAll("[data-t]").forEach((b) => b.classList.toggle("on", b.dataset.t === PL.type));
    ui.querySelectorAll("[data-av]").forEach((b) => b.classList.toggle("on", !!PL[b.dataset.av]));
  }

  // ---------- Ενέργειες ----------
  function addPoint(p) {
    PL.pts.push(p);
    PL.sel = null;
    if (PL.pts.length > 1) { PL.legs.push(null); PL.active = PL.pts.length - 2; computeLeg(PL.pts.length - 2); }
    draw(); hint();
  }
  function removePoint(i) {
    PL.pts.splice(i, 1);
    PL.sel = null;
    recomputeAll(); hint();
  }
  map.on("click", (e) => {
    if (!S.planner) return;
    const pad = 12, pt = e.point;
    const box = [[pt.x - pad, pt.y - pad], [pt.x + pad, pt.y + pad]];
    const hitP = map.getLayer("pl-pts") ? map.queryRenderedFeatures(box, { layers: ["pl-pts"] }) : [];
    if (hitP.length) {
      const n = hitP[0].properties.n, i = n === "A" ? 0 : +n;
      PL.sel = PL.sel === i ? null : i;
      draw(); hint();
      return;
    }
    const hitO = map.getLayer("pl-opt-hit") ? map.queryRenderedFeatures(box, { layers: ["pl-opt-hit"] }) : [];
    if (hitO.length && PL.active != null) {
      PL.legs[PL.active].chosen = hitO[0].properties.i;
      draw(); totals();
      return;
    }
    addPoint({ lat: e.lngLat.lat, lon: e.lngLat.lng });
  });
  $("plHere").onclick = () => {
    if (!S.me) { A.startGps(); toast("Δεν ξέρω ακόμα πού είσαι (άνοιξε το GPS)."); return; }
    const me = { lat: S.me.lat, lon: S.me.lon, name: "Η θέση σου" };
    if (!PL.pts.length) addPoint(me);
    else { PL.pts.unshift(me); recomputeAll(); hint(); }
  };
  $("plUndo").onclick = () => { if (!PL.pts.length) return; PL.pts.pop(); PL.legs.pop(); PL.active = PL.legs.length ? PL.legs.length - 1 : null; PL.sel = null; draw(); totals(); hint(); };
  $("plDel").onclick = () => { if (PL.sel != null) removePoint(PL.sel); };
  $("plLoop").onclick = () => { if (PL.pts.length >= 2) addPoint(Object.assign({}, PL.pts[0])); };
  $("plRev").onclick = () => { PL.pts.reverse(); recomputeAll(); hint(); };
  $("plFit").onclick = fit;
  $("plClear").onclick = () => { if (!PL.pts.length || !confirm("Καθάρισμα όλων των σημείων;")) return; PL.pts = []; PL.legs = []; PL.active = PL.sel = null; draw(); totals(); hint(); };
  ui.querySelectorAll("[data-t]").forEach((b) => { b.onclick = () => { PL.type = b.dataset.t; store.set("planType", PL.type); recomputeAll(); hint(); }; });
  ui.querySelectorAll("[data-av]").forEach((b) => { b.onclick = () => { PL[b.dataset.av] = !PL[b.dataset.av]; recomputeAll(); hint(); }; });
  function fit() {
    const r = merged();
    const pts = (r ? r.points : []).concat(PL.pts);
    if (!pts.length) return;
    const b = new maplibregl.LngLatBounds();
    pts.forEach((p) => b.extend([p.lon, p.lat]));
    const panel = ui.querySelector(".pl-panel").getBoundingClientRect().height;
    try { map.fitBounds(b, { padding: { top: 90, bottom: panel + 20, left: 40, right: 40 }, maxZoom: 15, duration: 600, bearing: 0, pitch: 0 }); } catch (e) { /* */ }
  }
  function track() { const r = merged(); return r ? Gpx.sample(r.points, 400) : null; }
  $("plSave").onclick = () => {
    const r = merged();
    if (!r) return;
    const name = prompt("Όνομα διαδρομής:", PL.name || "Η διαδρομή μου");
    if (!name) return;
    const list = store.get("saved", []).filter((x) => x.id !== PL.editId);
    const last = PL.pts[PL.pts.length - 1];
    const it = { id: PL.editId || Date.now(), name, type: PL.type, dest: { lat: last.lat, lon: last.lon, name }, stops: [], via: [], track: track(),
      km: Math.round(r.length / 100) / 10, plan: { pts: PL.pts, type: PL.type, avMoto: PL.avMoto, avToll: PL.avToll, chosen: PL.legs.map((l) => (l ? l.chosen : 0)) } };
    list.unshift(it);
    store.set("saved", list.slice(0, 100));
    PL.editId = it.id; PL.name = name;
    toast("Αποθηκεύτηκε στις διαδρομές (Ρυθμίσεις → Σελιδοδείκτες και διαδρομές).", 3500);
  };
  $("plGo").onclick = () => {
    const t = track();
    if (!t) return;
    const name = PL.name || "Η διαδρομή μου";
    close();
    A.followTrack(t, name);
  };

  // ---------- Αναζήτηση σημείου ----------
  let qT = 0, qSeq = 0;
  $("plQ").addEventListener("input", () => {
    clearTimeout(qT);
    const q = $("plQ").value.trim();
    if (q.length < 2) { $("plRes").classList.add("hidden"); return; }
    qT = setTimeout(() => find(q, false), 400);
  });
  $("plQ").addEventListener("keydown", (e) => { if (e.key === "Enter") { clearTimeout(qT); find($("plQ").value.trim(), true); } });
  async function find(q, thorough) {
    const seq = ++qSeq, box = $("plRes");
    box.classList.remove("hidden");
    box.innerHTML = '<p class="foot">Ψάχνω…</p>';
    const c = map.getCenter();
    try {
      const l = await SV.search(q, { lat: c.lat, lon: c.lng }, { thorough, ttKey: (P.ttKey || "").trim() });
      if (seq !== qSeq) return;
      box.innerHTML = l.length ? "" : '<p class="foot">Δεν βρέθηκε τίποτα.</p>';
      l.slice(0, 8).forEach((it) => {
        const b = document.createElement("button");
        b.className = "item";
        b.innerHTML = `<span class="t">${esc(it.name)}<small>${esc(it.sub || "")}</small></span><span class="muted">+</span>`;
        b.onclick = () => {
          box.classList.add("hidden"); $("plQ").value = ""; $("plQ").blur();
          addPoint({ lat: it.lat, lon: it.lon, name: it.name });
          map.easeTo({ center: [it.lon, it.lat], zoom: Math.max(map.getZoom(), 12), duration: 500 });
        };
        box.appendChild(b);
      });
    } catch (e) { if (seq === qSeq) box.innerHTML = '<p class="foot">Χωρίς σύνδεση: η αναζήτηση θέλει internet.</p>'; }
  }

  // ---------- Άνοιγμα / κλείσιμο ----------
  function open(saved) {
    A.closeSheets();
    if (S.nav) { toast("Τέλειωσε πρώτα την πλοήγηση."); return; }
    S.planner = true;
    document.body.classList.add("planner-on");
    ui.classList.remove("hidden");
    $("card").classList.add("hidden");
    PL.type = store.get("planType", "twisty"); PL.avMoto = false; PL.avToll = false;
    PL.pts = []; PL.legs = []; PL.active = PL.sel = null; PL.editId = null; PL.name = null; PL.tolls = null;
    layers();
    if (saved && saved.plan) {
      PL.editId = saved.id; PL.name = saved.name;
      PL.type = saved.plan.type || PL.type; PL.avMoto = !!saved.plan.avMoto; PL.avToll = !!saved.plan.avToll;
      PL.pts = saved.plan.pts.slice();
      recomputeAll();
      const ch = saved.plan.chosen || [];
      // οι επιλογές που είχες διαλέξει (αν βγουν ίδιες εναλλακτικές)
      const wait = setInterval(() => {
        if (PL.legs.some((l) => !l || l.loading)) return;
        clearInterval(wait);
        PL.legs.forEach((l, i) => { if (l && l.options && ch[i] < l.options.length) l.chosen = ch[i]; });
        draw(); totals(); fit();
      }, 300);
      setTimeout(() => clearInterval(wait), 30000);
    }
    draw(); hint(); summary();
  }
  function close() {
    S.planner = false;
    document.body.classList.remove("planner-on");
    ui.classList.add("hidden");
    $("plRes").classList.add("hidden");
    ["pl-opt", "pl-line", "pl-pts", "pl-gap"].forEach((id) => map.getSource(id) && map.getSource(id).setData(empty));
  }
  $("plBack").onclick = () => {
    if (PL.pts.length >= 2 && !PL.editId && !confirm("Κλείσιμο χωρίς αποθήκευση;")) return;
    close();
  };
  map.on("styledata", () => { if (S.planner && !map.getSource("pl-line")) { layers(); draw(); } });
  A.planner = { open, close };
})();
