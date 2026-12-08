/*
 * Campusly galaxy engine (plain JavaScript, canvas 2D, no libraries).
 * Draws the full-screen starfield behind every page and, on the hub page, the seven celestial
 * portals, the central explorer, the 1st-person holographic hand and the cosmic tether beam.
 * It only draws and reports hover / enter events; app.js decides what the portals open.
 * The hub is 3D: drag to turn the galaxy (left/right) or tilt it (up/down), double-click to reset.
 * The WebGL galaxy (dist/hub-disc.js) reads the same camera, so stars and portals turn together.
 * The sky behind the hub and the explorer in the middle are 3D too, drawn through the same camera.
 */
'use strict';

/* ---------- the seven portals (one per Campusly feature) ---------- */
const DESTINATIONS = [
  {
    id: 'teammates', route: '#/teams', navKey: 'teams', n: '01',
    code: 'UNIVERSE-01 // TEAMMATE FINDER', name: 'Constellation Hall', feature: 'Teammate finder',
    summary: 'Cluster of student stars linked by live light threads to form hackathon & project squads.',
    accent: '#00F0FF', rx: -0.19, ry: -0.17, elevation: 0, iconType: 'constellation', telemetry: 'SCANNING…'
  },
  {
    id: 'lostfound', route: '#/lost', navKey: 'lost', n: '02',
    code: 'UNIVERSE-02 // LOST & FOUND', name: 'The Echo Drift', feature: 'Lost & found',
    summary: 'Drifting zero-gravity debris stream of glowing item silhouettes & alert comets.',
    accent: '#FFB800', rx: 0.33, ry: -0.04, elevation: -8, iconType: 'comets', telemetry: 'SCANNING…'
  },
  {
    id: 'marketplace', route: '#/market', navKey: 'market', n: '03',
    code: 'UNIVERSE-03 // PASS IT ON', name: 'The Merchant Black Hole', feature: 'Secondhand market',
    summary: 'Dark singularity ringed by an accretion disc of textbooks, tech & dorm gear.',
    accent: '#FF5500', rx: 0.32, ry: 0.19, elevation: 6, iconType: 'blackhole', telemetry: 'SCANNING…'
  },
  {
    id: 'semester', route: '#/spectrum', navKey: 'spectrum', n: '04',
    code: 'UNIVERSE-04 // YOUR SEMESTER', name: 'The Orbit System', feature: 'Spectrum courses & deadlines',
    summary: 'Miniature solar system where planetary brightness reflects real-time attendance vitality.',
    accent: '#6366F1', rx: -0.28, ry: 0.22, elevation: 0, iconType: 'solarsystem', telemetry: 'SCANNING…'
  },
  {
    id: 'calendar', route: '#/calendar', navKey: 'calendar', n: 'NAV',
    code: 'NAVIGATION // CHRONO-CRAFT', name: 'Calendar Starship', feature: 'Calendar',
    summary: 'Command vessel parked beside the core to chart weekly warp-jump timetables.',
    accent: '#E2E8F0', rx: -0.11, ry: 0.13, elevation: 0, iconType: 'spaceship', telemetry: 'SCANNING…'
  },
  {
    id: 'resume', route: '#/resume', navKey: 'resume', n: '05',
    code: 'UNIVERSE-05 // RÉSUMÉ GENERATOR', name: 'Career City', feature: 'Résumé builder',
    summary: 'Planetary skyline whose illuminated districts expand as your achievements compile.',
    accent: '#10B981', rx: 0.13, ry: 0.29, elevation: -6, iconType: 'cityplanet', telemetry: 'SCANNING…'
  },
  {
    id: 'ai', route: '#/assistant', navKey: 'assistant', n: '06',
    code: 'UNIVERSE-06 // ASK CAMPUS AI', name: 'The Oracle', feature: 'Campus assistant',
    summary: 'Colossal deity-like eye-nebula hovering above the galactic plane; brightest core entity.',
    accent: '#E0AAFF', rx: 0.0, ry: -0.35, elevation: -28, iconType: 'eyenebula', telemetry: 'SCANNING…'
  }
];

const Galaxy = (() => {
  const canvas = document.getElementById('sky');
  const ctx = canvas.getContext('2d');
  const reduceMotion = window.matchMedia && matchMedia('(prefers-reduced-motion: reduce)').matches;
  const S = {
    mode: 'ambient',            // 'ambient' (starfield only) | 'hub' (portals + explorer + tether)
    pov: '3rd',                 // '3rd' | '1st'
    hoveredId: null, selectedId: null,
    accent: '#00F0FF',
    mouse: { x: window.innerWidth * 0.62, y: window.innerHeight * 0.45 },
    tip: { x: 0, y: 0 }
  };
  let W = 0, H = 0, DPR = 1, time = 0, hits = [];
  const alerts = {};              // portal id -> number of red meteors that circle it
  let listeners = [], enterCb = null, target = null, burstTimer = null;

  /* ---------- scene data ---------- */
  const tints = ['#FFFFFF', '#00F0FF', '#E0AAFF', '#FFB800', '#818CF8'];
  const spiralStars = Array.from({ length: 1600 }, (_, i) => {
    const arm = i % 3, d = Math.pow(Math.random(), 0.72);
    return {
      radius: 32 + d * 410,
      angle: (arm * Math.PI * 2) / 3 + d * 3.8 + (Math.random() - 0.5) * 0.55,
      size: Math.random() * 1.85 + 0.4, alpha: Math.random() * 0.65 + 0.18,
      h: (Math.random() - Math.random()) * (2 + 16 * Math.exp(-Math.pow((32 + d * 410) / 120, 2))),   // thick core, thin arms
      color: i % 5 === 0 ? tints[i % tints.length] : '#FFFFFF'
    };
  });
  const bgStars = Array.from({ length: 420 }, () => ({ x: Math.random(), y: Math.random(), r: Math.random() * 1.2 + 0.25, phase: Math.random() * Math.PI * 2 }));
  const streamParticles = Array.from({ length: 28 }, (_, i) => ({ offset: i / 28, speed: 0.008 + (i % 4) * 0.0025, spread: ((i % 5) - 2) * 3.5, size: 1.5 + (i % 3) * 0.8 }));

  /* ---------- 3D camera (same maths as the WebGL disc: distance 250, 34 degree view, centre at 55.5% height) ---------- */
  const DIST = 250, FOCAL = 1 / Math.tan(17 * Math.PI / 180), PITCH0 = 24 * Math.PI / 180, PITCH_MIN = 8 * Math.PI / 180, PITCH_MAX = 62 * Math.PI / 180, RMAX = 92;   // portals stay inside the disc (radius 100)
  const cam = { yaw: 0, pitch: PITCH0, vYaw: 0, vPitch: 0, drag: null, moved: false, reset: false };
  const view = { yaw: 0, tilt: PITCH0 };   // read by the WebGL disc every frame
  const clampPitch = v => Math.max(PITCH_MIN, Math.min(PITCH_MAX, v));
  /** World point (x, y up, z) -> screen point, for the camera angle (yaw, pitch). k = size factor (1 at the centre). */
  function project(wx, wy, wz, yaw = cam.yaw, pitch = cam.pitch) {
    const cy = Math.cos(yaw), sy = Math.sin(yaw), c = Math.cos(pitch), s = Math.sin(pitch);
    const x1 = cy * wx - sy * wz, z1 = sy * wx + cy * wz;
    const ry = wy - DIST * s, rz = z1 - DIST * c;
    const qy = c * ry - s * rz, depth = -(s * ry + c * rz);
    const f = FOCAL / Math.max(depth, 1) * H / 2;
    return { x: W / 2 + x1 * f, y: H * 0.555 - qy * f, depth, k: DIST / Math.max(depth, 1) };
  }
  /** Screen point at the default view -> world point on the plane y = h (where each portal sits). */
  function unproject(sx, sy, h) {
    const c = Math.cos(PITCH0), s = Math.sin(PITCH0);
    const nx = (sx - W / 2) / (H / 2) / FOCAL, ny = -(sy - H * 0.555) / (H / 2) / FOCAL;
    const dx = nx, dy = c * ny - s, dz = -s * ny - c;
    const t = (h - DIST * s) / dy;
    return { x: t * dx, y: h, z: DIST * c + t * dz };
  }
  const unitPx = () => FOCAL / DIST * H / 2;   // screen pixels per world unit at the centre

  /* ---------- 3D sky: stars on a far-away sphere, so the background turns with the hub camera ---------- */
  const SKY_N = 9000, sky = new Float32Array(SKY_N * 6);   // per star: direction x y z, size, twinkle phase, colour
  const SKY_COLS = ['#FFFFFF', '#DCE6FF', '#A9C8FF', '#FFE2B0', '#FFB3D9', '#9FF3FF'];
  const unit = (x, y, z) => { const l = Math.hypot(x, y, z) || 1; return [x / l, y / l, z / l]; };
  const BAND = unit(0.8, -0.5, 0.25);   // the Milky Way band goes around this axis (it crosses the hub sky diagonally)
  const BU = unit(BAND[1], -BAND[0], 0), BV = unit(BAND[1] * BU[2] - BAND[2] * BU[1], BAND[2] * BU[0] - BAND[0] * BU[2], BAND[0] * BU[1] - BAND[1] * BU[0]);
  const inBand = (a, off) => unit(Math.cos(a) * BU[0] + Math.sin(a) * BV[0] + off * BAND[0], Math.cos(a) * BU[1] + Math.sin(a) * BV[1] + off * BAND[1], Math.cos(a) * BU[2] + Math.sin(a) * BV[2] + off * BAND[2]);
  for (let i = 0; i < SKY_N; i++) {
    let d;
    if (i % 5 < 2) d = inBand(Math.random() * Math.PI * 2, (Math.random() + Math.random() + Math.random() - 1.5) * 0.2);   // 40% in the band
    else { const z = Math.random() * 2 - 1, t = Math.random() * Math.PI * 2, r = Math.sqrt(1 - z * z); d = [r * Math.cos(t), z, r * Math.sin(t)]; }
    const o = i * 6, k = Math.random();
    sky[o] = d[0]; sky[o + 1] = d[1]; sky[o + 2] = d[2];
    sky[o + 3] = 0.35 + Math.pow(Math.random(), 7) * 2.2;
    sky[o + 4] = Math.random() * Math.PI * 2;
    sky[o + 5] = k < 0.55 ? 0 : k < 0.75 ? 1 : k < 0.86 ? 2 : k < 0.93 ? 3 : k < 0.97 ? 4 : 5;
  }
  const NEBULAE = Array.from({ length: 24 }, (_, i) => ({
    d: inBand(i * 0.262 + Math.random() * 0.2, (Math.random() - 0.5) * 0.22), r: 0.12 + Math.random() * 0.2,
    col: ['140, 90, 255', '255, 90, 170', '60, 150, 255', '0, 200, 255'][i % 4]
  }));
  const glowSprite = col => {   // a small soft glow, drawn once and reused for the bright stars
    const c = document.createElement('canvas'); c.width = c.height = 32; const g = c.getContext('2d'), r = g.createRadialGradient(16, 16, 0, 16, 16, 16);
    r.addColorStop(0, '#FFFFFF'); r.addColorStop(0.18, col); r.addColorStop(0.45, col + '55'); r.addColorStop(1, col + '00');
    g.fillStyle = r; g.fillRect(0, 0, 32, 32); return c;
  };
  const SKY_GLOW = SKY_COLS.map(glowSprite);

  function drawSky() {
    const cyw = Math.cos(cam.yaw), syw = Math.sin(cam.yaw), c = Math.cos(cam.pitch), s = Math.sin(cam.pitch);
    const f = FOCAL * H / 2, ox = W / 2, oy = H * 0.555;
    const camX = syw * DIST * c, camY = DIST * s, camZ = cyw * DIST * c;   // the camera, in galaxy space
    const behindDisc = (x, y, z) => {   // stars seen through the galaxy disc are dimmed, as if the disc hides them
      if (y >= -0.01) return 1;
      const t = -camY / y, r = Math.hypot(camX + t * x, camZ + t * z);
      return Math.max(0.2, Math.min(1, (r - 55) / 55));
    };
    NEBULAE.forEach(n => {
      const [x, y, z] = n.d, x1 = cyw * x - syw * z, z1 = syw * x + cyw * z, d = -(s * y + c * z1);
      if (d <= 0.15) return;
      const sx = ox + x1 / d * f, sy = oy - (c * y - s * z1) / d * f, R = n.r * f / d;
      if (sx < -R || sx > W + R || sy < -R || sy > H + R) return;
      const g = ctx.createRadialGradient(sx, sy, 0, sx, sy, R), a = 0.15 * behindDisc(x, y, z);
      g.addColorStop(0, `rgba(${n.col}, ${a})`); g.addColorStop(0.5, `rgba(${n.col}, ${a * 0.4})`); g.addColorStop(1, `rgba(${n.col}, 0)`);
      ctx.fillStyle = g; ctx.fillRect(sx - R, sy - R, R * 2, R * 2);
    });
    for (let i = 0; i < SKY_N; i++) {
      const o = i * 6, x = sky[o], y = sky[o + 1], z = sky[o + 2];
      const x1 = cyw * x - syw * z, z1 = syw * x + cyw * z, d = -(s * y + c * z1);
      if (d <= 0.05) continue;
      const sx = ox + x1 / d * f, sy = oy - (c * y - s * z1) / d * f;
      if (sx < -8 || sx > W + 8 || sy < -8 || sy > H + 8) continue;
      const size = sky[o + 3], col = sky[o + 5];
      ctx.globalAlpha = (0.3 + 0.3 * size) * (0.6 + 0.4 * Math.sin(time * 2.6 + sky[o + 4])) * behindDisc(x, y, z);
      if (size > 1.25) { const R = size * 4.2; ctx.drawImage(SKY_GLOW[col], sx - R, sy - R, R * 2, R * 2); }
      else { ctx.fillStyle = SKY_COLS[col]; ctx.fillRect(sx - size * 0.6, sy - size * 0.6, size * 1.2, size * 1.2); }
    }
    ctx.globalAlpha = 1;
  }

  /* ---------- 3D explorer: the dark explorer (tapered body, round head, glowing visor) as a real 3D shape ----------
     It stands on the core, turns to the hovered portal and points at it; the tether starts from its hand. */
  const EXP = { face: 0, point: 0 };
  const V = (x, y, z) => ({ x, y, z });
  const vsub = (a, b) => V(a.x - b.x, a.y - b.y, a.z - b.z);
  const vadd = (a, b, k = 1) => V(a.x + b.x * k, a.y + b.y * k, a.z + b.z * k);
  const vnorm = a => { const l = Math.hypot(a.x, a.y, a.z) || 1; return V(a.x / l, a.y / l, a.z / l); };
  const vcross = (a, b) => V(a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x);
  const vdot = (a, b) => a.x * b.x + a.y * b.y + a.z * b.z;
  const rgbOf = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)];

  function drawExplorer(cx, cy, act) {
    const accent = act ? act.accent : '#00F0FF', ac = rgbOf(accent).join(', '), hov = 0.4 + Math.sin(time * 1.8) * 0.3;
    // turn toward the hovered portal (or back to the front), and raise the arm
    const goal = act ? Math.atan2(act.wx, act.wz) : 0;
    let turn = goal - EXP.face; turn = Math.atan2(Math.sin(turn), Math.cos(turn)); EXP.face += turn * 0.08;
    EXP.point += ((act ? 1 : 0) - EXP.point) * 0.1;
    const fa = EXP.face, R = V(Math.cos(fa), 0, -Math.sin(fa)), F = V(Math.sin(fa), 0, Math.cos(fa));
    const L = (x, y, z) => V(R.x * x + F.x * z, hov + y, R.z * x + F.z * z);   // body space -> galaxy space
    const P = v => project(v.x, v.y, v.z);
    const cyw = Math.cos(cam.yaw), syw = Math.sin(cam.yaw), c = Math.cos(cam.pitch), s = Math.sin(cam.pitch);
    const eye = V(syw * DIST * c, DIST * s, cyw * DIST * c);
    const key = vnorm(V(cyw * -0.55 + syw * 0.65, 0.8, -syw * -0.55 + cyw * 0.65));   // light from the upper left of the screen
    const toEye = m => vnorm(vsub(eye, m));
    const poly = pts => { ctx.beginPath(); pts.forEach((q, i) => i ? ctx.lineTo(q.x, q.y) : ctx.moveTo(q.x, q.y)); ctx.closePath(); };

    // the glow under the feet, lying flat on the galaxy
    const g0 = P(V(0, 0, 0)), gr = 8.5 * unitPx() * g0.k;
    const ped = ctx.createRadialGradient(0, 0, 2, 0, 0, gr);
    ped.addColorStop(0, act ? `${accent}88` : 'rgba(255,255,255,0.45)'); ped.addColorStop(1, 'rgba(5,5,16,0)');
    ctx.save(); ctx.translate(g0.x, g0.y); ctx.scale(1, Math.max(0.12, s)); ctx.fillStyle = ped; ctx.beginPath(); ctx.arc(0, 0, gr, 0, Math.PI * 2); ctx.fill(); ctx.restore();

    // body: a tapered block (wide at the feet, narrow at the shoulders), dark glass with white edges
    const B = 3.4, T = 2.1, HT = 9;
    const bot = [L(-B, 0, B), L(B, 0, B), L(B, 0, -B), L(-B, 0, -B)], top = [L(-T, HT, T), L(T, HT, T), L(T, HT, -T), L(-T, HT, -T)];
    const mid = L(0, HT / 2, 0), faces = [top, [...bot].reverse()];
    for (let k = 0; k < 4; k++) faces.push([bot[k], bot[(k + 1) % 4], top[(k + 1) % 4], top[k]]);
    const body = [];
    faces.forEach(f => {
      const m = V(f.reduce((a, v) => a + v.x, 0) / 4, f.reduce((a, v) => a + v.y, 0) / 4, f.reduce((a, v) => a + v.z, 0) / 4);
      let n = vnorm(vcross(vsub(f[1], f[0]), vsub(f[3], f[0]))); if (vdot(n, vsub(m, mid)) < 0) n = V(-n.x, -n.y, -n.z);
      if (vdot(n, toEye(m)) <= 0) return;   // only the sides that face the camera
      body.push({ q: f.map(P), depth: P(m).depth, light: Math.max(0, vdot(n, key)) });
    });

    // arm: from the shoulder toward the portal
    const sh = L(T + 0.2, HT - 0.9, 0);
    let hand = sh;
    if (act && EXP.point > 0.02) hand = vadd(sh, vnorm(vsub(V(act.wx, act.wy, act.wz), sh)), 3 * EXP.point);
    const drawArm = () => {
      if (hand === sh) return;
      const a = P(sh), b = P(hand);
      ctx.strokeStyle = accent; ctx.lineWidth = 2.2; ctx.beginPath(); ctx.moveTo(a.x, a.y); ctx.lineTo(b.x, b.y); ctx.stroke();
      ctx.fillStyle = '#FFFFFF'; ctx.beginPath(); ctx.arc(b.x, b.y, 3, 0, Math.PI * 2); ctx.fill();
    };
    const armBehind = P(sh).depth > P(mid).depth;
    if (armBehind) drawArm();
    body.sort((a, b) => b.depth - a.depth).forEach(f => {
      poly(f.q); ctx.fillStyle = '#070B19'; ctx.fill();
      ctx.fillStyle = `rgba(255,255,255,${0.07 + 0.2 * f.light})`; ctx.fill();
      ctx.strokeStyle = '#FFFFFF'; ctx.lineWidth = 1.3; ctx.lineJoin = 'round'; ctx.stroke();
    });

    // head: a dark ball with a white rim, and the visor on its front side
    const hc = L(0, HT + 2.5, 0), hq = P(hc), hr = 1.55 * unitPx() * hq.k;
    const hg = ctx.createRadialGradient(hq.x - hr * 0.35, hq.y - hr * 0.4, 0, hq.x, hq.y, hr);
    hg.addColorStop(0, '#26304F'); hg.addColorStop(1, '#070B19');
    ctx.fillStyle = hg; ctx.strokeStyle = '#FFFFFF'; ctx.lineWidth = 1.4; ctx.beginPath(); ctx.arc(hq.x, hq.y, hr, 0, Math.PI * 2); ctx.fill(); ctx.stroke();
    const front = vdot(F, toEye(hc));
    if (front > 0.02) {   // the visor turns with the head, and hides when it faces away
      const vis = Array.from({ length: 24 }, (_, i) => {
        const a = i / 24 * Math.PI * 2, ph = 0.72 * Math.cos(a), el = 0.26 * Math.sin(a);   // a band across the face
        const d = vadd(V(F.x * Math.cos(ph) * Math.cos(el), Math.sin(el), F.z * Math.cos(ph) * Math.cos(el)), R, Math.sin(ph) * Math.cos(el));
        return P(vadd(hc, d, 1.55));
      });
      ctx.globalAlpha = Math.min(1, front * 4); poly(vis); ctx.fillStyle = accent; ctx.fill(); ctx.globalAlpha = 1;
    }
    if (!armBehind) drawArm();
    const o = act && hand !== sh ? P(hand) : P(L(0, HT + 4.2, 0));
    return { ox: o.x, oy: o.y };
  }

  const byId = id => DESTINATIONS.find(d => d.id === id) || null;
  const activeId = () => S.hoveredId || S.selectedId;

  function resize() {
    DPR = Math.min(window.devicePixelRatio || 1, 2);
    W = window.innerWidth; H = window.innerHeight;
    canvas.width = Math.round(W * DPR); canvas.height = Math.round(H * DPR);
    ctx.setTransform(DPR, 0, 0, DPR, 0, 0);
  }
  window.addEventListener('resize', resize);
  resize();

  /* ---------- 1st-person hand overlay (DOM + SVG) ---------- */
  const layer = document.createElement('div');
  layer.id = 'hand-layer'; layer.hidden = true;
  layer.innerHTML = '<div class="reticle"><div class="ring"><i></i></div><div class="burst"><b></b><b class="w"></b></div></div><svg id="hand" viewBox="0 0 400 400" fill="none" aria-hidden="true"></svg>';
  document.body.appendChild(layer);
  const reticle = layer.querySelector('.reticle'), ring = layer.querySelector('.ring'), burst = layer.querySelector('.burst'), handSvg = layer.querySelector('#hand');
  let handKey = '';

  function handMarkup(accent, active, locked) {
    return `<defs><linearGradient id="cyberHandGrad" x1="130" y1="55" x2="360" y2="395" gradientUnits="userSpaceOnUse">
        <stop offset="0%" stop-color="${accent}" stop-opacity="0.9"/><stop offset="50%" stop-color="#FFFFFF" stop-opacity="0.24"/><stop offset="100%" stop-color="#050510" stop-opacity="0"/></linearGradient></defs>
      <path d="M276 400 L214 244 L296 218 L386 400 Z" fill="url(#cyberHandGrad)" stroke="${accent}" stroke-width="1.2"/>
      <ellipse cx="256" cy="236" rx="44" ry="10" transform="rotate(-17 256 236)" stroke="${accent}" stroke-width="1.3" stroke-dasharray="4 3"/>
      <path d="M214 244 L182 182 L212 152 L272 162 L296 218 Z" fill="url(#cyberHandGrad)" stroke="${accent}" stroke-width="1.2"/>
      <path d="${active ? 'M192 170 L130 62 L148 54 L212 155 Z' : 'M192 170 L156 100 L174 93 L212 155 Z'}" fill="url(#cyberHandGrad)" stroke="#FFFFFF" stroke-width="1.6"/>
      <circle cx="${active ? 138 : 164}" cy="${active ? 58 : 96}" r="${active ? (locked ? 9 : 6.5) : 3.5}" fill="${active ? accent : '#FFFFFF'}"/>
      ${active ? `<circle cx="138" cy="58" r="${locked ? 16 : 12}" stroke="#FFFFFF" stroke-width="1" stroke-dasharray="3 3"/>` : ''}
      <path d="M214 154 L198 112 L216 108 L234 156 Z" fill="url(#cyberHandGrad)" stroke="rgba(255,255,255,0.45)" stroke-width="1"/>
      <path d="M236 157 L226 122 L244 119 L255 160 Z" fill="url(#cyberHandGrad)" stroke="rgba(255,255,255,0.38)" stroke-width="1"/>
      <path d="M258 161 L252 134 L268 132 L274 166 Z" fill="url(#cyberHandGrad)" stroke="rgba(255,255,255,0.32)" stroke-width="1"/>
      <path d="M185 198 L146 175 L155 160 L195 178 Z" fill="url(#cyberHandGrad)" stroke="rgba(255,255,255,0.48)" stroke-width="1"/>`;
  }
  function syncHand() {
    const show = S.mode === 'hub' && S.pov === '1st';
    layer.hidden = !show;
    document.body.classList.toggle('pov-first', show);
    if (!show) return;
    const a = byId(activeId());
    const accent = a ? a.accent : '#00F0FF', locked = !!byId(S.selectedId);
    const key = accent + (a ? 1 : 0) + locked;
    if (key !== handKey) { handKey = key; handSvg.innerHTML = handMarkup(accent, !!a, locked); }
    ring.classList.toggle('on', !!a);
    ring.style.setProperty('--c', accent);
    moveHand();
  }
  function moveHand() {
    reticle.style.left = S.mouse.x + 'px'; reticle.style.top = S.mouse.y + 'px';
    const dx = S.mouse.x - W * 0.5, dy = S.mouse.y - H * 0.5;
    handSvg.style.transform = `translate(${dx * 0.15}px, ${dy * 0.11}px) rotate(${dx * -0.014}deg)`;
  }

  /* ---------- state changes ---------- */
  function emit() { listeners.forEach(fn => fn(S)); syncHand(); }
  function set(patch) {
    let changed = false;
    for (const k in patch) if (S[k] !== patch[k]) { S[k] = patch[k]; changed = true; }
    if (changed) emit();
  }
  function select(id) {
    set({ selectedId: id });
    const n = byId(id);
    if (n) {
      burst.style.setProperty('--c', n.accent); burst.classList.remove('on'); void burst.offsetWidth; burst.classList.add('on');
      clearTimeout(burstTimer); burstTimer = setTimeout(() => burst.classList.remove('on'), 600);
    }
  }
  function enter(id) { const n = byId(id); if (n && enterCb) enterCb(n); }

  /* ---------- pointer / keyboard on the hub ---------- */
  function hitAt(x, y) { return hits.find(n => Math.hypot(x - n.x, y - n.y) <= n.hitRadius) || null; }
  const inUi = e => e.target.closest && e.target.closest('.hub-ui');
  function onDown(e) {
    if (inUi(e) || e.button !== 0 || S.mode !== 'hub') return;
    cam.drag = { x: e.clientX, y: e.clientY }; cam.moved = false; cam.reset = false; cam.vYaw = 0; cam.vPitch = 0;
  }
  function onDrag(e) {
    const d = cam.drag; if (!d) return;
    const dx = e.clientX - d.x, dy = e.clientY - d.y;
    if (!cam.moved && Math.hypot(dx, dy) < 5) return;       // a small wobble is still a click
    if (!cam.moved) { cam.moved = true; document.body.classList.add('hub-dragging'); set({ hoveredId: null }); }
    cam.yaw -= dx * 0.0055; cam.pitch = clampPitch(cam.pitch + dy * 0.0035);   // the near side follows the mouse
    const lim = v => Math.max(-0.06, Math.min(0.06, v));   // a flick glides, but never spins for long
    cam.vYaw = lim(-dx * 0.0055); cam.vPitch = lim(dy * 0.0035);
    d.x = e.clientX; d.y = e.clientY;
  }
  function onUp() {
    if (!cam.drag) return;
    cam.drag = null; document.body.classList.remove('hub-dragging');
  }
  function onDbl(e) {   // double-click: back to the front view (and do not leave a word selected)
    if (inUi(e)) return;
    cam.reset = true; const sel = window.getSelection && window.getSelection(); if (sel) sel.removeAllRanges();
  }
  window.addEventListener('pointermove', onDrag);
  window.addEventListener('pointerup', onUp);
  window.addEventListener('pointercancel', onUp);
  function onMove(e) {
    if (inUi(e) || cam.drag) return;
    S.mouse = { x: e.clientX, y: e.clientY };
    const h = hitAt(e.clientX, e.clientY);
    document.body.classList.toggle('hub-hover', !!h);
    if (S.pov === '1st') moveHand();
    set({ hoveredId: h ? h.id : null });
  }
  function onClick(e) {
    if (inUi(e)) return;
    if (cam.moved) { cam.moved = false; return; }   // the end of a drag is not a click
    S.mouse = { x: e.clientX, y: e.clientY };
    const h = hitAt(e.clientX, e.clientY);
    if (h) enter(h.id);                       // one click opens the portal
  }
  function onKey(e) {
    if (e.key === 'Enter' && S.hoveredId && !/INPUT|TEXTAREA|SELECT|BUTTON|A/.test(document.activeElement.tagName)) enter(S.hoveredId);
  }
  function attach(el) {
    detach(); target = el;
    el.addEventListener('mousemove', onMove); el.addEventListener('click', onClick); el.addEventListener('pointerdown', onDown); el.addEventListener('dblclick', onDbl); document.addEventListener('keydown', onKey);
  }
  function detach() {
    if (target) { target.removeEventListener('mousemove', onMove); target.removeEventListener('click', onClick); target.removeEventListener('pointerdown', onDown); target.removeEventListener('dblclick', onDbl); }
    onUp();
    document.removeEventListener('keydown', onKey); target = null;
    document.body.classList.remove('hub-hover');
    S.hoveredId = null; S.selectedId = null;
  }

  /* ---------- drawing ---------- */
  function drawGlyph(node) {
    if (node.iconType === 'constellation') {
      ctx.strokeStyle = '#00F0FF'; ctx.lineWidth = 1.3; ctx.beginPath();
      ctx.moveTo(-12, -7); ctx.lineTo(10, -10); ctx.lineTo(12, 8); ctx.lineTo(-9, 10); ctx.closePath(); ctx.stroke();
      [[-12, -7], [10, -10], [12, 8], [-9, 10], [0, 0]].forEach(([px, py]) => { ctx.fillStyle = '#FFFFFF'; ctx.beginPath(); ctx.arc(px, py, 2.5, 0, Math.PI * 2); ctx.fill(); });
    } else if (node.iconType === 'comets') {
      [[-14, 9, 11, -7], [-8, 15, 15, 2]].forEach(([x1, y1, x2, y2], idx) => {
        ctx.strokeStyle = '#FFB800'; ctx.lineWidth = idx === 0 ? 1.8 : 1.1; ctx.beginPath(); ctx.moveTo(x1, y1);
        ctx.quadraticCurveTo((x1 + x2) / 2, y1 - 5, x2, y2); ctx.stroke();
        ctx.fillStyle = idx === 0 ? '#FFB800' : '#FFFFFF'; ctx.beginPath(); ctx.arc(x2, y2, idx === 0 ? 4 : 2.5, 0, Math.PI * 2); ctx.fill();
      });
    } else if (node.iconType === 'blackhole') {
      ctx.strokeStyle = '#FF5500'; ctx.lineWidth = 2.4; ctx.beginPath(); ctx.ellipse(0, 0, 21, 7.5, -0.25, 0, Math.PI * 2); ctx.stroke();
      ctx.fillStyle = '#050510'; ctx.beginPath(); ctx.arc(0, 0, 8.5, 0, Math.PI * 2); ctx.fill();
      ctx.strokeStyle = '#FFFFFF'; ctx.lineWidth = 1.1; ctx.stroke();
    } else if (node.iconType === 'solarsystem') {
      ctx.fillStyle = '#FFFFFF'; ctx.beginPath(); ctx.arc(0, 0, 5, 0, Math.PI * 2); ctx.fill();
      [11, 17].forEach((or, idx) => {
        ctx.strokeStyle = 'rgba(99,102,241,0.75)'; ctx.lineWidth = 1; ctx.beginPath(); ctx.arc(0, 0, or, 0, Math.PI * 2); ctx.stroke();
        const a = time * (2.4 - idx * 0.7) + idx;
        ctx.fillStyle = idx === 0 ? '#818CF8' : '#00F0FF'; ctx.beginPath(); ctx.arc(Math.cos(a) * or, Math.sin(a) * or, 2.8, 0, Math.PI * 2); ctx.fill();
      });
    } else if (node.iconType === 'spaceship') {
      ctx.fillStyle = '#F8FAFC'; ctx.beginPath(); ctx.moveTo(0, -14); ctx.lineTo(9, 9); ctx.lineTo(0, 5); ctx.lineTo(-9, 9); ctx.closePath(); ctx.fill();
      ctx.fillStyle = '#00F0FF'; ctx.beginPath(); ctx.arc(0, -2, 2.4, 0, Math.PI * 2); ctx.fill();
    } else if (node.iconType === 'cityplanet') {
      ctx.fillStyle = '#064E3B'; ctx.beginPath(); ctx.arc(0, 0, 12.5, 0, Math.PI * 2); ctx.fill();
      ctx.strokeStyle = '#10B981'; ctx.lineWidth = 1.6; ctx.stroke();
      ctx.fillStyle = '#6EE7B7';
      [[-5, -4], [3, -5], [-3, 3], [4, 2], [0, -1]].forEach(([lx, ly]) => ctx.fillRect(lx, ly, 2.4, 2.4));
    } else if (node.iconType === 'eyenebula') {
      ctx.strokeStyle = '#FFFFFF'; ctx.lineWidth = 1.7; ctx.beginPath(); ctx.moveTo(-28, 0);
      ctx.quadraticCurveTo(0, -15, 28, 0); ctx.quadraticCurveTo(0, 15, -28, 0); ctx.stroke();
      ctx.fillStyle = '#E0AAFF'; ctx.beginPath(); ctx.arc(0, 0, 7, 0, Math.PI * 2); ctx.fill();
      ctx.fillStyle = '#FFFFFF'; ctx.beginPath(); ctx.arc(0, 0, 3, 0, Math.PI * 2); ctx.fill();
    }
  }

  /** Red meteors with fading tails that circle a portal: one for every course with low attendance. */
  function drawMeteors(x, y, count) {
    for (let m = 0; m < count; m++) {
      const head = time * 2.6 + m * Math.PI * 2 / count, rx = 40 + m % 4 * 6, ry = 24 + m % 4 * 5, tilt = -0.35 + m % 4 * 0.4;
      for (let k = 22; k >= 0; k--) {
        const a = head - k * 0.055, ex = Math.cos(a) * rx, ey = Math.sin(a) * ry;
        const px = x + ex * Math.cos(tilt) - ey * Math.sin(tilt), py = y + ex * Math.sin(tilt) + ey * Math.cos(tilt);
        ctx.globalAlpha = Math.pow(1 - k / 23, 1.6); ctx.fillStyle = k === 0 ? '#FFE1E1' : '#FF3347';
        if (k === 0) { ctx.shadowColor = '#FF3347'; ctx.shadowBlur = 16; }
        ctx.beginPath(); ctx.arc(px, py, k === 0 ? 3.6 : 2.8 * (1 - k / 26), 0, Math.PI * 2); ctx.fill(); ctx.shadowBlur = 0;
      }
    }
    ctx.globalAlpha = 1;
  }

  function drawTether(ox, oy, t, locked) {
    const dx = t.x - ox, dy = t.y - oy, dist = Math.hypot(dx, dy), ang = Math.atan2(dy, dx);
    const px = -Math.sin(ang), py = Math.cos(ang);
    const arc = Math.min(55, dist * 0.14) * (t.x >= ox ? -1 : 1);
    const mx = (ox + t.x) / 2 + px * arc, my = (oy + t.y) / 2 + py * arc;
    const bez = (u, a, c, b) => (1 - u) * (1 - u) * a + 2 * (1 - u) * u * c + u * u * b;
    const g = ctx.createLinearGradient(ox, oy, t.x, t.y);
    g.addColorStop(0, '#FFFFFF'); g.addColorStop(0.45, t.accent); g.addColorStop(1, t.accent);
    ctx.save();
    ctx.strokeStyle = g; ctx.lineWidth = 10; ctx.globalAlpha = 0.16; ctx.beginPath(); ctx.moveTo(ox, oy); ctx.quadraticCurveTo(mx, my, t.x, t.y); ctx.stroke();
    ctx.globalAlpha = 0.92; ctx.lineWidth = 1.8; ctx.shadowColor = t.accent; ctx.shadowBlur = 14;
    ctx.beginPath(); ctx.moveTo(ox, oy); ctx.quadraticCurveTo(mx, my, t.x, t.y); ctx.stroke(); ctx.shadowBlur = 0;
    ctx.strokeStyle = '#FFFFFF'; ctx.globalAlpha = 0.42; ctx.lineWidth = 0.9; ctx.beginPath();
    for (let s = 0; s <= 48; s++) {
      const u = s / 48, env = Math.sin(u * Math.PI), wave = Math.sin(u * 14 - time * 7) * 11 * env;
      const x = bez(u, ox, mx, t.x) + px * wave, y = bez(u, oy, my, t.y) + py * wave;
      if (s === 0) ctx.moveTo(x, y); else ctx.lineTo(x, y);
    }
    ctx.stroke();
    streamParticles.forEach((sp, idx) => {
      const u = (sp.offset + time * sp.speed * 18) % 1, env = Math.sin(u * Math.PI);
      ctx.fillStyle = idx % 3 === 0 ? '#FFFFFF' : t.accent; ctx.globalAlpha = 0.85 * env + 0.15;
      ctx.beginPath(); ctx.arc(bez(u, ox, mx, t.x) + px * sp.spread * env, bez(u, oy, my, t.y) + py * sp.spread * env, sp.size, 0, Math.PI * 2); ctx.fill();
    });
    [0.28, 0.55, 0.8].forEach((u, idx) => {
      ctx.save(); ctx.translate(bez(u, ox, mx, t.x), bez(u, oy, my, t.y)); ctx.rotate(Math.PI / 4 + time * (idx % 2 === 0 ? 1 : -1));
      ctx.strokeStyle = idx === 1 ? '#FFFFFF' : t.accent; ctx.globalAlpha = 0.85; ctx.lineWidth = 1.1; ctx.strokeRect(-4, -4, 8, 8); ctx.restore();
    });
    ctx.globalAlpha = 0.9; ctx.font = '10px ui-monospace, Menlo, Consolas, monospace'; ctx.fillStyle = t.accent;
    ctx.fillText(`LINK // ${Math.round(dist)} AU • CONNECTED`, mx + 10, my - 8);
    ctx.restore();
  }

  function render() {
    // CAMPUSLY: the React public pages (body.space) draw their own space; skip this canvas there
    if (document.body.classList.contains('space')) { canvas.style.display = 'none'; requestAnimationFrame(render); return; }
    if (canvas.style.display) canvas.style.display = '';
    time += reduceMotion ? 0.002 : 0.01;
    const hub = S.mode === 'hub';
    // camera: glide after a drag; ease back to the front view on double-click or on other pages
    if (!cam.drag) {
      cam.yaw += cam.vYaw; cam.pitch = clampPitch(cam.pitch + cam.vPitch); cam.vYaw *= 0.94; cam.vPitch *= 0.85;
      if (cam.reset || !hub) {
        const home = Math.round(cam.yaw / (Math.PI * 2)) * Math.PI * 2;
        cam.yaw += (home - cam.yaw) * 0.08; cam.pitch += (PITCH0 - cam.pitch) * 0.08; cam.vYaw = 0; cam.vPitch = 0;
        if (Math.abs(home - cam.yaw) < 1e-3 && Math.abs(PITCH0 - cam.pitch) < 1e-3) { cam.yaw = 0; cam.pitch = PITCH0; cam.reset = false; }
      }
    }
    view.yaw = cam.yaw; view.tilt = cam.pitch;
    const cx = W / 2, cy = H * (hub ? 0.555 : 0.5), tilt = hub ? Math.sin(cam.pitch) : 0.54;
    const act = byId(activeId());
    ctx.clearRect(0, 0, W, H);   // transparent: the Welcome-style starfield (#app-bg) shows through

    if (hub) drawSky();   // the hub sky is 3D and turns with the camera
    else bgStars.forEach(st => {
      ctx.fillStyle = `rgba(255,255,255,${0.22 + 0.35 * Math.sin(time * 2.2 + st.phase)})`;
      ctx.beginPath(); ctx.arc(st.x * W, st.y * H, st.r, 0, Math.PI * 2); ctx.fill();
    });

    const disc = document.body.classList.contains('hub-disc-on');   // the WebGL galaxy replaces the spiral
    const glowR = Math.min(W, H) * 0.45;
    const accent = hub ? (act ? act.accent : null) : S.accent;
    const core = ctx.createRadialGradient(cx, cy, 8, cx, cy, glowR);
    core.addColorStop(0, hub ? 'rgba(255,255,255,0.16)' : 'rgba(255,255,255,0.12)');
    core.addColorStop(0.28, accent ? `${accent}${hub ? '24' : '1A'}` : 'rgba(0,240,255,0.11)');
    core.addColorStop(0.65, 'rgba(99,102,241,0.05)'); core.addColorStop(1, 'rgba(5,5,16,0)');
    ctx.fillStyle = disc ? 'transparent' : core; ctx.beginPath(); ctx.ellipse(cx, cy, Math.min(W, H) * 0.48, Math.min(W, H) * 0.48 * tilt, 0, 0, Math.PI * 2); ctx.fill();
    if (hub && disc) {   // warm glow around the thick core of the 3D galaxy
      const gr = Math.min(W, H) * 0.24, warm = ctx.createRadialGradient(0, 0, 0, 0, 0, gr);
      warm.addColorStop(0, 'rgba(255, 214, 160, 0.40)'); warm.addColorStop(0.35, 'rgba(255, 150, 90, 0.14)'); warm.addColorStop(1, 'rgba(255, 120, 60, 0)');
      ctx.save(); ctx.translate(cx, cy); ctx.scale(1, Math.max(0.6, tilt)); ctx.fillStyle = warm;   // squash the round glow, so it fades out evenly
      ctx.beginPath(); ctx.arc(0, 0, gr, 0, Math.PI * 2); ctx.fill(); ctx.restore();
    }

    const dim = hub ? 1 : 0.8, spin = hub ? 0.14 : 0.06;
    if (!disc) spiralStars.forEach(p => {
      const th = p.angle + time * spin;
      ctx.fillStyle = p.color; ctx.globalAlpha = p.alpha * dim;
      if (hub) {   // stars lie on the galaxy plane, seen through the 3D camera
        const r = p.radius / unitPx(), q = project(Math.cos(th) * r, p.h, Math.sin(th) * r);
        ctx.beginPath(); ctx.arc(q.x, q.y, p.size * Math.min(1.6, q.k), 0, Math.PI * 2); ctx.fill();
      } else {
        ctx.beginPath(); ctx.arc(cx + Math.cos(th) * p.radius * 1.5, cy + Math.sin(th) * p.radius * 1.5 * tilt, p.size, 0, Math.PI * 2); ctx.fill();
      }
    });
    ctx.globalAlpha = 1;

    if (!hub) { hits = []; requestAnimationFrame(render); return; }

    const narrow = W < 900, spread = W < 760 ? 1.3 : 1;   // narrow screens: wider spread, labels under the portals
    const nodes = DESTINATIONS.map(d => {
      // where the portal sits at the front view -> its place in the galaxy -> where it is now
      const sx = Math.max(52, Math.min(W - 52, cx + d.rx * W * spread)), sy = cy + d.ry * H + d.elevation;
      const w = unproject(sx, sy, -d.elevation / (Math.cos(PITCH0) * unitPx()));
      const r = Math.hypot(w.x, w.z);
      if (r > RMAX) {   // too far out: move it in, then lift it so the front view still shows it in the same place
        w.x *= RMAX / r; w.z *= RMAX / r;
        let lo = -40, hi = 400; for (let i = 0; i < 28; i++) { const mid = (lo + hi) / 2; if (project(w.x, mid, w.z, 0, PITCH0).y > sy) lo = mid; else hi = mid; }
        w.y = (lo + hi) / 2;
      }
      const q = project(w.x, w.y, w.z);
      return { ...d, wx: w.x, wy: w.y, wz: w.z, x: q.x, y: q.y + Math.sin(time * 1.8 + d.rx * 10) * 4, depth: q.depth, k: Math.max(0.65, Math.min(1.45, q.k)), isCurrent: act && act.id === d.id };
    });

    ctx.strokeStyle = 'rgba(255,255,255,0.06)'; ctx.lineWidth = 0.7; ctx.beginPath();
    nodes.forEach((n, i) => { if (i === 0) ctx.moveTo(n.x, n.y); else ctx.lineTo(n.x, n.y); });
    ctx.closePath(); ctx.stroke();

    let ox = cx, oy = cy - 22;
    if (S.pov === '3rd') {
      const o = drawExplorer(cx, cy, nodes.find(n => n.isCurrent)); ox = o.ox; oy = o.oy;
    } else {
      const hs = W < 640 ? 320 : 420, dx = S.mouse.x - W * 0.5, dy = S.mouse.y - H * 0.5;
      S.tip = { x: W - hs + ((act ? 138 : 164) / 400) * hs + dx * 0.15, y: H - hs + ((act ? 58 : 96) / 400) * hs + dy * 0.11 };
      ox = S.tip.x; oy = S.tip.y;
    }

    const tn = nodes.find(n => n.isCurrent);
    if (tn) drawTether(ox, oy, tn, S.selectedId === tn.id);

    const hitList = [];
    [...nodes].sort((a, b) => b.depth - a.depth).forEach(node => {   // far portals first, near ones on top
      const scale = (node.isCurrent ? 1.48 : 1) * node.k;
      hitList.push({ id: node.id, x: node.x, y: node.y, hitRadius: Math.max(38, 44 / (W < 760 ? 1 : 1)) * scale });
      const hr = (node.id === 'ai' ? 68 : 46) * scale;
      const halo = ctx.createRadialGradient(node.x, node.y, 2, node.x, node.y, hr);
      halo.addColorStop(0, node.accent); halo.addColorStop(1, 'rgba(5,5,16,0)');
      ctx.globalAlpha = node.isCurrent ? 0.72 : node.id === 'ai' ? 0.45 : 0.28; ctx.fillStyle = halo;
      ctx.beginPath(); ctx.arc(node.x, node.y, hr, 0, Math.PI * 2); ctx.fill(); ctx.globalAlpha = 1;

      ctx.save(); ctx.translate(node.x, node.y); ctx.scale(scale, scale);
      if (disc) { ctx.shadowColor = 'rgba(0,0,0,.8)'; ctx.shadowBlur = 8; }
      drawGlyph(node);
      if (node.isCurrent) {
        ctx.strokeStyle = node.accent; ctx.lineWidth = 1.3; ctx.beginPath(); ctx.arc(0, 0, 26, 0, Math.PI * 2); ctx.stroke();
        ctx.save(); ctx.rotate(time * 1.5); ctx.strokeStyle = '#FFFFFF'; ctx.lineWidth = 1; ctx.setLineDash([6, 6]);
        ctx.beginPath(); ctx.arc(0, 0, 32, 0, Math.PI * 2); ctx.stroke(); ctx.restore();
      }
      ctx.restore();

      if (alerts[node.id]) drawMeteors(node.x, node.y, alerts[node.id]);
      ctx.font = `${node.isCurrent ? 'bold ' : ''}10px ui-monospace, Menlo, Consolas, monospace`;
      ctx.fillStyle = node.isCurrent ? node.accent : 'rgba(255,255,255,0.9)';
      const label = node.isCurrent && !narrow ? node.code : node.name.toUpperCase();
      const onLeft = !narrow && node.x > cx + W * 0.25;   // labels near the right edge go on the left
      ctx.textAlign = narrow ? 'center' : onLeft ? 'right' : 'left';
      const half = ctx.measureText(label).width / 2 + 6;
      if (narrow) ctx.fillText(label, Math.max(half, Math.min(W - half, node.x)), node.y + 38 * scale);
      else ctx.fillText(label, node.x + (onLeft ? -28 : node.id === 'ai' ? 36 : 24) * scale, node.y + 4);
      ctx.textAlign = 'left';
    });
    hits = hitList.reverse();   // the nearest portal wins when two overlap
    requestAnimationFrame(render);
  }
  requestAnimationFrame(render);

  return {
    state: S, byId, activeId, view,
    resetView() { cam.reset = true; },
    setMode(m) { set({ mode: m }); },
    setPov(p) { set({ pov: p }); },
    setAccent(a) { S.accent = a; },
    hover(id) { set({ hoveredId: id }); },
    setAlert(id, n) { alerts[id] = n; },
    select, enter, attach, detach,
    onChange(fn) { listeners = [fn]; },
    onEnter(fn) { enterCb = fn; }
  };
})();
