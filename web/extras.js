/*
 * Streetwolf web: όργανο g με 0–100, κουμπιά ζουμ και 2D/3D, κίνηση σε όλους τους δρόμους (TomTom),
 * και η «Αλλαγή διάταξης»: σέρνεις τα στοιχεία όπου θες. Κανόνας (όπως στην Android): κανένα στοιχείο
 * δεν πέφτει πάνω σε άλλο, δεν βγαίνει από την οθόνη, και μένει πάντα το κενό των ρυθμίσεων ανάμεσα.
 */
(function () {
  "use strict";
  const A = window.App;
  const { P, S, map, store, setPref, toast } = A;
  const $ = (id) => document.getElementById(id);
  const IOS = /iphone|ipad|ipod/i.test(navigator.userAgent) || (navigator.platform === "MacIntel" && navigator.maxTouchPoints > 1);

  // ---------- g και 0–100 ----------
  // Λωρίδα στη δεξιά άκρη: πράσινο προς τα κάτω (γκάζι), κόκκινο προς τα πάνω (φρένο). Πάτημα: κουτάκι με g,
  // μέγιστα και 0–100· παρατεταμένο πάτημα στο κουτάκι: μηδενισμός.
  const gb = document.createElement("div");
  gb.id = "gbar"; gb.className = "gbar hidden";
  gb.innerHTML = `<div class="gpanel hidden" id="gpanel"><b id="gNow" class="num">+0,00 g</b><small id="gMax" class="num"></small><small id="g100" class="num"></small></div>
    <div class="gtrack"><i id="gFill"></i><i class="gmid"></i><i id="gMaxA" class="gmk a"></i><i id="gMaxB" class="gmk b"></i></div>`;
  document.body.appendChild(gb);
  const G = { now: 0, a: 0, b: 0, last: null, sensorT: 0, run: null, best: store.get("best100", null), lastRun: null };
  const fmt = (v) => Math.abs(v).toFixed(2).replace(".", ",");
  function gShow() {
    const v = Math.max(-1, Math.min(1, G.now));
    const f = $("gFill");
    f.style.top = v >= 0 ? "50%" : `${50 + v * 50}%`;
    f.style.height = `${Math.abs(v) * 50}%`;
    f.className = v >= 0 ? "acc" : "brk";
    $("gMaxA").style.top = `${50 + Math.min(1, G.a) * 50}%`; $("gMaxA").style.display = G.a > 0.02 ? "" : "none";
    $("gMaxB").style.top = `${50 - Math.min(1, G.b) * 50}%`; $("gMaxB").style.display = G.b > 0.02 ? "" : "none";
    if ($("gpanel").classList.contains("hidden")) return;
    const n = $("gNow");
    n.textContent = (G.now >= 0 ? "+" : "−") + fmt(G.now) + " g";
    n.style.color = G.now > 0.05 ? "var(--success, #4ADE80)" : G.now < -0.05 ? "var(--danger, #FF5A5A)" : "";
    $("gMax").textContent = `▼${fmt(G.a)} ▲${fmt(G.b)}`;
    const r = G.run ? (Date.now() - G.run) / 1000 : null;
    $("g100").textContent = "0–100: " + (r != null ? r.toFixed(1).replace(".", ",") + "″…" : G.lastRun != null ? G.lastRun.toFixed(1).replace(".", ",") + "″" : "–") +
      (G.best != null ? ` · ★${G.best.toFixed(1).replace(".", ",")}″` : "");
  }
  function gPush(g) {
    G.now = G.now * 0.8 + g * 0.2;
    if (S.me && S.me.speed > 2) { if (G.now > 0) G.a = Math.max(G.a, G.now); else G.b = Math.max(G.b, -G.now); }
  }
  // Αισθητήρας: το κινητό όρθιο στη βάση, η πλάτη του κοιτάει μπροστά → επιτάχυνση = −z.
  window.addEventListener("devicemotion", (e) => {
    const a = e.acceleration;
    if (!a || a.z == null) return;
    const z = IOS ? -a.z : a.z;
    G.sensorT = Date.now();
    gPush(Math.max(-1.5, Math.min(1.5, -z / 9.81)));
  });
  setInterval(() => { if (P.gMeter) gShow(); }, 100);
  A.fixHooks.push((me) => {
    const v = me.speed || 0, t = me.t;
    // Χωρίς αισθητήρα (δεν δόθηκε άδεια): από τη διαφορά της ταχύτητας του GPS.
    if (G.last && Date.now() - G.sensorT > 2000) {
      const dt = (t - G.last.t) / 1000;
      if (dt > 0.3 && dt < 3) gPush(Math.max(-1.5, Math.min(1.5, (v - G.last.v) / dt / 9.81)));
    }
    G.last = { v, t };
    const kmh = v * 3.6;
    if (kmh < 3) G.run = null, G.armed = true;
    else if (G.armed && !G.run) { G.run = t; G.armed = false; }
    if (G.run && kmh >= 100) {
      const s = (t - G.run) / 1000;
      G.run = null;
      if (s > 1.5 && s < 60) {
        G.lastRun = s;
        if (G.best == null || s < G.best) { G.best = s; store.set("best100", s); }
        toast(`0–100 σε ${s.toFixed(1).replace(".", ",")}″`);
      }
    }
    if (G.run && (t - G.run) > 60000) G.run = null;
  });
  gb.addEventListener("click", (e) => { if (layoutEditing) return; if (!e.target.closest(".gpanel")) $("gpanel").classList.toggle("hidden"); else $("gpanel").classList.add("hidden"); gShow(); resolveSoon(); });
  let gLong = 0;
  $("gpanel").addEventListener("pointerdown", () => { gLong = setTimeout(() => { G.a = G.b = 0; G.lastRun = null; G.best = null; store.set("best100", null); toast("Μηδενίστηκε."); gShow(); }, 650); });
  ["pointerup", "pointerleave", "pointercancel"].forEach((ev) => $("gpanel").addEventListener(ev, () => clearTimeout(gLong)));

  // ---------- Κουμπιά ζουμ και 2D/3D ----------
  const zc = document.createElement("div");
  zc.id = "zoomCol"; zc.className = "zoom-col hidden";
  zc.innerHTML = `<button class="fab small" id="zIn" aria-label="Ζουμ +">+</button><button class="fab small" id="zOut" aria-label="Ζουμ −">−</button><button class="fab small" id="z3d" aria-label="2D / 3D"></button>`;
  document.body.appendChild(zc);
  $("zIn").onclick = () => !layoutEditing && A.zoomBy(1);
  $("zOut").onclick = () => !layoutEditing && A.zoomBy(-1);
  const tiltTxt = () => { $("z3d").textContent = (P.navTilt || 0) > 0 ? "3D" : "2D"; };
  $("z3d").onclick = () => {
    if (layoutEditing) return;
    setPref("navTilt", (P.navTilt || 0) > 0 ? 0 : 56);
    tiltTxt();
    if (!S.nav) map.easeTo({ pitch: P.navTilt ? 50 : 0, duration: 400 });
  };
  tiltTxt();

  // ---------- Κίνηση σε όλους τους δρόμους (TomTom, με το κλειδί του χρήστη) ----------
  function traffic() {
    const want = !!(P.trafficLayer && (P.ttKey || "").trim());
    const has = !!map.getSource("tt-flow");
    if (!want) { if (has) { map.removeLayer("tt-flow"); map.removeSource("tt-flow"); } return; }
    if (has) return;
    map.addSource("tt-flow", { type: "raster", tileSize: 256, maxzoom: 18,
      tiles: [`https://api.tomtom.com/traffic/map/4/tile/flow/relative0/{z}/{x}/{y}.png?key=${encodeURIComponent(P.ttKey.trim())}&tileSize=256`] });
    // Κάτω από τη διαδρομή και τα ονόματα.
    const before = ["alts", "route-casing"].find((id) => map.getLayer(id));
    map.addLayer({ id: "tt-flow", type: "raster", source: "tt-flow", minzoom: 9, paint: { "raster-opacity": 0.75 } }, before);
  }
  map.on("styledata", () => { try { traffic(); } catch (e) { /* το στυλ φορτώνει ακόμα */ } });

  function apply() {
    gb.classList.toggle("hidden", !P.gMeter);
    zc.classList.toggle("hidden", !P.zoomButtons);
    tiltTxt();
    try { traffic(); } catch (e) { /* */ }
    resolveSoon();
  }
  A.extrasApply = apply;

  // ---------- Διάταξη: χωρίς επικαλύψεις, μέσα στην οθόνη, με κενό ----------
  // Μετακινούμενα: ταχύτητα, κουμπιά δεξιά, ζουμ, g. Σταθερά εμπόδια: πάνω μπάρα, οδηγία, κάτω αριστερά στην πλοήγηση.
  const MOVABLE = ["gauge", "rightCol", "zoomCol", "gbar"];
  const FIXED = ["pills", "instr", "navPills", "navLeft", "simPill", "recPill", "catPill", "plTop", "plPanel", "plRes"];
  const pillsEl = document.querySelector(".pills");
  const el = (id) => (id === "pills" ? pillsEl : $(id));
  const visible = (e) => e && !e.classList.contains("hidden") && e.offsetParent !== null && getComputedStyle(e).display !== "none";
  let layoutEditing = false;
  function id2parts(e) {
    if (e === pillsEl) return Array.from(e.children);
    if (e.id === "navLeft") return Array.from(e.querySelectorAll(":scope > *:not(.nav-bottom), .nav-bottom > *"));
    return [e];
  }
  // Το σημείο του στοιχείου χωρίς τη δική μας μετατόπιση.
  function baseRect(e) {
    const r = e.getBoundingClientRect();
    const dx = parseFloat(e.dataset.dx || 0), dy = parseFloat(e.dataset.dy || 0);
    return { l: r.left - dx, t: r.top - dy, r: r.right - dx, b: r.bottom - dy };
  }
  // Τα στοιχεία έχουν zoom (μέγεθος κουμπιών)· η μετατόπιση μετριέται σε px οθόνης.
  function setOff(e, dx, dy) {
    e.dataset.dx = dx; e.dataset.dy = dy;
    const z = parseFloat(getComputedStyle(e).zoom) || 1;
    e.style.translate = dx || dy ? `${dx / z}px ${dy / z}px` : "";
  }
  const hit = (a, b, gap) => a.l < b.r + gap && a.r > b.l - gap && a.t < b.b + gap && a.b > b.t - gap;
  const probe = document.createElement("div");
  probe.style.cssText = "position:fixed;inset:0;visibility:hidden;pointer-events:none;padding:var(--st) var(--sr) var(--sb) var(--sl)";
  document.body.appendChild(probe);
  function screenBox() {
    const cs = getComputedStyle(probe);
    return { l: parseFloat(cs.paddingLeft) || 0, t: parseFloat(cs.paddingTop) || 0, r: innerWidth - (parseFloat(cs.paddingRight) || 0), b: innerHeight - (parseFloat(cs.paddingBottom) || 0) };
  }
  function fits(r, obst, scr, gap) {
    if (r.l < scr.l + gap / 2 || r.t < scr.t + gap / 2 || r.r > scr.r - gap / 2 || r.b > scr.b - gap / 2) return false;
    return !obst.some((o) => hit(r, o, gap));
  }
  /** Η πιο κοντινή ελεύθερη θέση γύρω από τη ζητούμενη (σπιράλ ανά 6 px). */
  function place(base, want, obst, scr, gap) {
    const w = base.r - base.l, h = base.b - base.t;
    const at = (dx, dy) => ({ l: base.l + dx, t: base.t + dy, r: base.l + dx + w, b: base.t + dy + h });
    // Πρώτα μέσα στην οθόνη.
    let dx = Math.min(Math.max(want.dx, scr.l + gap / 2 - base.l), scr.r - gap / 2 - base.l - w);
    let dy = Math.min(Math.max(want.dy, scr.t + gap / 2 - base.t), scr.b - gap / 2 - base.t - h);
    if (fits(at(dx, dy), obst, scr, gap)) return { dx, dy };
    for (let rad = 6; rad < 700; rad += 6) {
      const n = Math.max(8, Math.round(rad / 4));
      let best = null;
      for (let k = 0; k < n; k++) {
        const a = (k / n) * Math.PI * 2;
        const cx = dx + Math.round(Math.cos(a) * rad), cy = dy + Math.round(Math.sin(a) * rad);
        if (fits(at(cx, cy), obst, scr, gap)) { best = { dx: cx, dy: cy }; break; }
      }
      if (best) return best;
    }
    return null;
  }
  function resolve(dragId) {
    const gap = Math.max(0, +P.layoutGap || 8);
    const scr = screenBox();
    // Εμπόδια: τα ορατά κομμάτια (όχι το άδειο κουτί που τα κρατάει).
    const obst = [];
    FIXED.map(el).filter(visible).forEach((e) => {
      const parts = id2parts(e);
      parts.filter(visible).forEach((p) => { const r = p.getBoundingClientRect(); if (r.width && r.height) obst.push({ l: r.left, t: r.top, r: r.right, b: r.bottom }); });
    });
    const order = dragId ? MOVABLE.filter((x) => x !== dragId).concat([dragId]) : MOVABLE;
    const L = P.layout || {};
    for (const id of order) {
      const e = el(id);
      if (!visible(e)) continue;
      const base = baseRect(e);
      const key = id + (innerWidth > innerHeight ? ":land" : "");
      const want = L[key] || { dx: 0, dy: 0 };
      const got = place(base, want, obst, scr, gap) || want;
      setOff(e, got.dx, got.dy);
      obst.push({ l: base.l + got.dx, t: base.t + got.dy, r: base.r + got.dx, b: base.b + got.dy });
    }
  }
  let rq = 0;
  function resolveSoon() { cancelAnimationFrame(rq); rq = requestAnimationFrame(() => { try { resolve(); } catch (e) { /* */ } }); }
  addEventListener("resize", resolveSoon);
  addEventListener("orientationchange", () => setTimeout(resolveSoon, 300));
  new MutationObserver(resolveSoon).observe(document.body, { attributes: true, attributeFilter: ["class"], subtree: true });

  // Επεξεργασία: σύρσιμο με το δάχτυλο.
  const bar = document.createElement("div");
  bar.id = "layoutBar"; bar.className = "layout-bar hidden";
  bar.innerHTML = `<span>Σύρε τα στοιχεία όπου θες</span><button class="chip" id="lyReset">Επαναφορά</button><button class="chip on" id="lyDone">Έτοιμο</button>`;
  document.body.appendChild(bar);
  let drag = null;
  function startEdit() {
    layoutEditing = true;
    A.closeSheets();
    document.body.classList.add("layout-edit");
    bar.classList.remove("hidden");
    // Δείξε όλα όσα μπορούν να μετακινηθούν (και τα κρυμμένα που είναι ανοιχτά στις ρυθμίσεις).
    resolveSoon();
  }
  function endEdit() {
    layoutEditing = false;
    document.body.classList.remove("layout-edit");
    bar.classList.add("hidden");
    resolveSoon();
  }
  $("lyDone").onclick = endEdit;
  $("lyReset").onclick = () => { setPref("layout", {}); MOVABLE.forEach((id) => el(id) && setOff(el(id), 0, 0)); resolveSoon(); toast("Έγινε επαναφορά."); };
  MOVABLE.forEach((id) => {
    const e = el(id);
    if (!e) return;
    e.addEventListener("pointerdown", (ev) => {
      if (!layoutEditing) return;
      ev.preventDefault(); ev.stopPropagation();
      e.setPointerCapture(ev.pointerId);
      drag = { id, e, x: ev.clientX, y: ev.clientY, dx: parseFloat(e.dataset.dx || 0), dy: parseFloat(e.dataset.dy || 0) };
      e.classList.add("dragging");
    }, true);
    e.addEventListener("pointermove", (ev) => {
      if (!drag || drag.e !== e) return;
      setOff(e, drag.dx + ev.clientX - drag.x, drag.dy + ev.clientY - drag.y);
    });
    const up = () => {
      if (!drag || drag.e !== e) return;
      const L = Object.assign({}, P.layout || {});
      L[id + (innerWidth > innerHeight ? ":land" : "")] = { dx: parseFloat(e.dataset.dx || 0), dy: parseFloat(e.dataset.dy || 0) };
      e.classList.remove("dragging");
      drag = null;
      setPref("layout", L);
      resolve(id);
      // Αποθηκεύουμε εκεί που κατέληξε (αν μετακινήθηκε για να μη πέσει πάνω σε άλλο).
      L[id + (innerWidth > innerHeight ? ":land" : "")] = { dx: parseFloat(e.dataset.dx || 0), dy: parseFloat(e.dataset.dy || 0) };
      setPref("layout", L);
    };
    e.addEventListener("pointerup", up);
    e.addEventListener("pointercancel", up);
    // Στην επεξεργασία, τα πατήματα δεν κάνουν τίποτα άλλο.
    e.addEventListener("click", (ev) => { if (layoutEditing) { ev.stopPropagation(); ev.preventDefault(); } }, true);
  });
  A.layoutEdit = startEdit;
  A.layoutResolve = resolveSoon;
  apply();
  setTimeout(resolveSoon, 500);
})();
