/* eslint-disable */
// Accretion Disc 3 — Originkit (given by the user). Ported to plain JS for Campusly:
// TypeScript types removed, the fixed 1200x800 minimum size removed, defaults tuned for the
// Home page. The rendering code (shaders, particle cloud) is unchanged.
import { useEffect, useRef, useState } from 'react';

const TAU = Math.PI * 2;
const DPR_CAP = 2;
const ROUT = 100;
const FOV_DEG = 34;
const FOCAL = 1 / Math.tan((FOV_DEG * Math.PI) / 180 / 2);
const RIN_FLOOR = 1.0;
const THICKNESS = 2.4;
const WIND = 3.40;
const ARM_SHARPNESS = 2.6;
const ARM_PULL = 0.45;
const ARM_SPIN = 0.06;
const JET_FLOW = 0.09;
const JET_HELIX = 0.0055;
const JET_SHARE = 0.32;
const FOCUS_MULT = 1.75;
const HALO = 1.7;
const ORBIT_REF = 0.449;
const DOT_REF = 0.16;
const BLUR_REF = 0.64;
const COUNT_BASE = 20000;
const COUNT_PER = 3600;
const TIME_WRAP = 1e5;

const PARTICLE_VERT = `
precision highp float;
attribute vec4 aSeed;
attribute float aKind;
uniform float uTime;
uniform float uTilt;
uniform float uYaw;
uniform float uBulge;
uniform float uDist;
uniform float uAspect;
uniform float uHalfH;
uniform float uDotSize;
uniform float uBlur;
uniform float uScatter;
uniform float uCore;
uniform float uArms;
uniform float uJetAmount;
uniform float uJetLen;
uniform float uJetSpread;
varying float vAlpha;
varying float vRamp;
varying float vCore;
varying vec3 vTint;
varying float vTintAmt;
const float FOCAL = ${FOCAL.toFixed(6)};
const float ROUT = ${ROUT.toFixed(1)};
const float WIND = ${WIND.toFixed(3)};
const float THICKNESS = ${THICKNESS.toFixed(2)};
const float ORBIT = ${ORBIT_REF.toFixed(4)};
void kill() {
    gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
    gl_PointSize = 0.0;
    vAlpha = 0.0;
    vRamp = 0.0;
    vCore = 0.0;
    vTint = vec3(1.0);
    vTintAmt = 0.0;
}
// CAMPUSLY: turn the galaxy around its axis (the hub can be dragged)
vec3 yawed(vec3 v) { float c = cos(uYaw), s = sin(uYaw); return vec3(c * v.x - s * v.z, v.y, s * v.x + c * v.z); }
void main() {
    float rIn = max(uCore * 1.32, ${RIN_FLOOR.toFixed(1)});
    vec3 p;
    float bright;
    float ramp;
    float coreGlow = 0.0;
    vec3 tint = vec3(1.0);
    float tintAmt = 0.0;
    if (aKind == 0.0) {
        float r = sqrt(mix(0.0, ROUT * ROUT, aSeed.x));
        float f = clamp(r / max(ROUT, 1e-3), 0.0, 1.0);
        float th = aSeed.y + ORBIT * pow(max(rIn, 0.1) / max(r, 0.1), 1.5) * uTime;
        float armAngle = uArms * (th - WIND * log(max(r, 0.1) / max(rIn, 0.1)))
                       - ${ARM_SPIN.toFixed(3)} * uTime * min(uArms, 1.0);
        th -= ${ARM_PULL.toFixed(2)} * sin(armAngle) / max(uArms, 1.0);
        float arm = pow(0.5 + 0.5 * cos(armAngle), ${ARM_SHARPNESS.toFixed(1)});
        float flare = 0.30 + 0.70 * pow(f, 1.2);
        float y = aSeed.z * THICKNESS * uScatter * flare;
        float bulge = exp(-pow(f / 0.17, 2.0)) * uBulge;   // CAMPUSLY: thick, glowing core
        y += aSeed.z * ROUT * 0.085 * bulge * (0.6 + 0.4 * aSeed.w);
        coreGlow = bulge;
        p = yawed(vec3(r * cos(th), y, r * sin(th)));
        float radial = 1.0 - smoothstep(0.45, 1.0, f);
        radial *= 1.0 + 1.4 * exp(-pow((f - 0.32) / 0.20, 2.0));
        float farSide = 0.5 - 0.5 * (p.z / max(r, 1e-3));
        bright = radial * (0.34 + 0.75 * arm) * mix(0.62, 1.0, farSide) * 1.45 * (1.0 + 0.9 * coreGlow);
        ramp = clamp((1.0 - f) * 0.55 + arm * 0.55, 0.0, 1.0);
        // CAMPUSLY: pink star-forming knots and young blue clusters on the arms, dark dust lanes beside them
        float knot = step(0.94, aSeed.w) * step(0.55, arm) * step(0.18, f) * (1.0 - step(0.88, f));
        float young = step(0.86, aSeed.w) * (1.0 - step(0.94, aSeed.w)) * step(0.5, arm) * step(0.15, f);
        float dust = pow(0.5 + 0.5 * cos(armAngle + 0.9), 8.0) * smoothstep(0.12, 0.3, f) * (1.0 - smoothstep(0.75, 1.0, f));
        bright *= (1.0 - 0.55 * dust) * (1.0 + 0.9 * knot + 0.4 * young);
        tint = knot > 0.5 ? vec3(1.0, 0.42, 0.78) : vec3(0.55, 0.82, 1.0);
        tintAmt = knot * 0.85 + young * 0.6;
    } else if (uBulge > 0.0) {
        // CAMPUSLY: the jet stars are not used on the hub, so they become a round, glowing bulge
        if (aSeed.z > 0.62) { kill(); return; }
        float rb = ROUT * 0.30 * pow(aSeed.x, 1.6) * uBulge + 0.6;
        float az = aSeed.y + ORBIT * 0.35 * uTime;
        float v = aSeed.w * 2.0 - 1.0, hz = sqrt(max(0.0, 1.0 - v * v));
        p = yawed(vec3(rb * hz * cos(az), rb * 0.7 * v, rb * hz * sin(az)));
        float fb = rb / (ROUT * 0.30);
        bright = (1.0 - smoothstep(0.0, 1.0, fb)) * 0.55 + 0.08;
        ramp = 0.9;
        coreGlow = 1.0 - 0.6 * fb;
    } else {
        if (aSeed.w > uJetAmount) { kill(); return; }
        float u = fract(aSeed.x + ${JET_FLOW.toFixed(3)} * uTime);
        float climb = pow(u, 1.35) * uJetLen;
        float cone = tan(uJetSpread) * climb * (0.30 + 0.70 * u) + uCore * 0.35;
        float rr = aSeed.z * cone;
        float az = aSeed.y + climb * ${JET_HELIX.toFixed(4)};
        p = yawed(vec3(rr * cos(az), aKind * climb, rr * sin(az)));
        bright = mix(1.0, 0.20, smoothstep(0.0, 1.0, u)) * (0.28 + 0.72 * (1.0 - aSeed.z)) * 1.75;
        ramp = 0.30 + 0.40 * (1.0 - u);
    }
    float c = cos(uTilt);
    float s = sin(uTilt);
    vec3 camPos = vec3(0.0, uDist * s, uDist * c);
    vec3 rel = p - camPos;
    vec3 q = vec3(rel.x, c * rel.y - s * rel.z, s * rel.y + c * rel.z);
    float depth = -q.z;
    if (depth < 1.0) { kill(); return; }
    gl_Position = vec4(q.x * FOCAL / (depth * uAspect), q.y * FOCAL / depth, 0.0, 1.0);
    float ppw = FOCAL * uHalfH / depth;
    float focusD = uDist * ${FOCUS_MULT.toFixed(2)};
    float coc = uBlur * max(0.0, focusD - depth) / focusD;
    float px = (uDotSize + coc) * ppw * ${HALO.toFixed(2)};
    vAlpha = bright * pow(uDotSize / max(uDotSize + coc, 1e-5), 1.6);
    float optical = px / ${HALO.toFixed(2)};
    if (optical < 1.0) vAlpha *= optical * optical;
    vRamp = ramp;
    vCore = coreGlow;
    vTint = tint;
    vTintAmt = tintAmt;
    gl_PointSize = clamp(px, 1.0, 96.0);
}
`;

const PARTICLE_FRAG = `
precision highp float;
uniform vec3 uBase;
uniform vec3 uAccent;
varying float vAlpha;
varying float vRamp;
varying float vCore;
varying vec3 vTint;
varying float vTintAmt;
void main() {
    vec2 d = gl_PointCoord - 0.5;
    float r2 = dot(d, d) * 4.0;
    if (r2 > 1.0) discard;
    float core = max(0.0, exp(-r2 * 9.25) - 0.0000961);
    float skirt = max(0.0, exp(-r2 * 1.80) - 0.165299);
    float g = core + 0.30 * skirt;
    float e = g * vAlpha;
    vec3 col = mix(uBase, uAccent, vRamp);
    col = mix(col, vTint, vTintAmt);   // CAMPUSLY: coloured star clusters
    col = mix(col, vec3(1.0, 0.70, 0.40), clamp(vCore, 0.0, 1.0) * 0.85);   // CAMPUSLY: warm core
    gl_FragColor = vec4(col * e, e);
}
`;

function compile(gl, type, src) {
  const sh = gl.createShader(type);
  gl.shaderSource(sh, src);
  gl.compileShader(sh);
  if (!gl.getShaderParameter(sh, gl.COMPILE_STATUS)) console.warn('AccretionDisc shader:', gl.getShaderInfoLog(sh));
  return sh;
}
function link(gl, vs, fs) {
  const p = gl.createProgram();
  gl.attachShader(p, compile(gl, gl.VERTEX_SHADER, vs));
  gl.attachShader(p, compile(gl, gl.FRAGMENT_SHADER, fs));
  gl.linkProgram(p);
  if (!gl.getProgramParameter(p, gl.LINK_STATUS)) console.warn('AccretionDisc link:', gl.getProgramInfoLog(p));
  return p;
}
function parseColor(input) {
  let hx = String(input || '#000').trim().replace('#', '');
  if (hx.length === 3 || hx.length === 4) hx = hx.split('').map(ch => ch + ch).join('');
  hx = hx.padEnd(6, '0');
  const v = i => { const n = parseInt(hx.slice(i, i + 2), 16); return Number.isFinite(n) ? n / 255 : 0; };
  return [v(0), v(2), v(4)];
}
function mulberry32(a) {
  return () => {
    a |= 0; a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
function gauss(rnd) {
  const u1 = Math.max(1e-9, rnd()), u2 = rnd();
  const g = Math.sqrt(-2 * Math.log(u1)) * Math.cos(TAU * u2);
  return Math.max(-3, Math.min(3, g));
}
function buildCloud(count) {
  const seed = new Float32Array(count * 4), kind = new Float32Array(count);
  const rnd = mulberry32(0x9e3779b9);
  for (let i = 0; i < count; i++) {
    const o = i * 4;
    if (rnd() >= JET_SHARE) { seed[o] = rnd(); seed[o + 1] = rnd() * TAU; seed[o + 2] = gauss(rnd); seed[o + 3] = rnd(); kind[i] = 0; }
    else { seed[o] = rnd(); seed[o + 1] = rnd() * TAU; seed[o + 2] = Math.sqrt(rnd()); seed[o + 3] = rnd(); kind[i] = rnd() < 0.5 ? 1 : -1; }
  }
  return { seed, kind };
}

export default function AccretionDisc({
  baseColor = '#1900FF',
  accentColor = '#A0C0FF',
  density = 61,
  dotSize = 127,
  speed = 100,
  distance = 320,
  scatter = 0, blur = 0,
  tilt = 14, core = 7, arms = 4,
  jetAmount = 0, jetLength = 200, jetSpread = 34,
  className = '', style,
  bulge = 0,     // CAMPUSLY: 0 = flat (original), 100 = thick glowing core
  view = null   // CAMPUSLY: { yaw, tilt } in radians, read every frame (the hub camera)
}) {
  const hostRef = useRef(null);
  const canvasRef = useRef(null);
  const [gen, setGen] = useState(0);   // CAMPUSLY: +1 when the WebGL context is lost -> new canvas
  const live = useRef({});
  live.current = {
    base: parseColor(baseColor), accent: parseColor(accentColor),
    count: Math.round(COUNT_BASE + density * COUNT_PER),
    dotSize: (DOT_REF * dotSize) / 100, speed, distance,
    scatter: scatter / 100, blur: (BLUR_REF * blur) / 100,
    view, bulge: bulge / 100, tilt: (tilt * Math.PI) / 180, core: (core / 100) * ROUT, arms,
    jetAmount: jetAmount / 100, jetLen: (jetLength / 100) * ROUT, jetSpread: (jetSpread * Math.PI) / 180
  };

  useEffect(() => {
    const host = hostRef.current, canvas = canvasRef.current;
    if (!host || !canvas) return undefined;
    const gl = canvas.getContext('webgl', { alpha: true, antialias: false, premultipliedAlpha: true, preserveDrawingBuffer: true });
    if (!gl) return undefined;
    // CAMPUSLY: if the browser drops this WebGL context (too many open), start again on a fresh canvas
    const onLost = e => { e.preventDefault(); setGen(g => g + 1); };
    canvas.addEventListener('webglcontextlost', onLost);
    const reduce = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false;
    const prog = link(gl, PARTICLE_VERT, PARTICLE_FRAG);
    const names = ['uTime', 'uTilt', 'uYaw', 'uBulge', 'uDist', 'uAspect', 'uHalfH', 'uDotSize', 'uBlur', 'uScatter', 'uCore', 'uArms', 'uJetAmount', 'uJetLen', 'uJetSpread', 'uBase', 'uAccent'];
    const pu = {}; names.forEach(n => { pu[n] = gl.getUniformLocation(prog, n); });
    const aSeed = gl.getAttribLocation(prog, 'aSeed'), aKind = gl.getAttribLocation(prog, 'aKind');
    const seedBuf = gl.createBuffer(), kindBuf = gl.createBuffer();
    let built = 0;
    const rebuild = count => {
      const { seed, kind } = buildCloud(count);
      gl.bindBuffer(gl.ARRAY_BUFFER, seedBuf); gl.bufferData(gl.ARRAY_BUFFER, seed, gl.STATIC_DRAW);
      gl.bindBuffer(gl.ARRAY_BUFFER, kindBuf); gl.bufferData(gl.ARRAY_BUFFER, kind, gl.STATIC_DRAW);
      built = count;
    };
    gl.disable(gl.DEPTH_TEST); gl.enable(gl.BLEND);
    let bw = 1, bh = 1;
    const resize = () => {
      const dpr = Math.min(window.devicePixelRatio || 1, DPR_CAP);
      const w = Math.max(1, Math.round((canvas.clientWidth || host.clientWidth) * dpr));
      const h = Math.max(1, Math.round((canvas.clientHeight || host.clientHeight) * dpr));
      if (canvas.width !== w || canvas.height !== h) { canvas.width = w; canvas.height = h; }
      bw = w; bh = h; gl.viewport(0, 0, w, h);
    };
    resize();
    const ro = new ResizeObserver(resize); ro.observe(canvas);
    let visible = true;
    const io = new IntersectionObserver(es => { visible = es.some(e => e.isIntersecting); }); io.observe(host);
    let raf = 0, last = 0, t = 0, drawn = '';
    const frame = now => {
      raf = requestAnimationFrame(frame);
      if (!visible || document.hidden) { last = 0; return; }
      const dt = last === 0 ? 0 : Math.min(0.05, Math.max(0, (now - last) / 1000));
      last = now;
      const s = live.current;
      t = (t + dt * (reduce ? 0 : s.speed / 50)) % TIME_WRAP;
      // CAMPUSLY: a galaxy that does not turn is drawn only once for each size
      const key = bw + 'x' + bh; if (s.speed === 0 && drawn === key) return; drawn = key;
      if (built !== s.count) rebuild(s.count);
      gl.clearColor(0, 0, 0, 0); gl.clear(gl.COLOR_BUFFER_BIT);
      gl.blendFunc(gl.ONE, gl.ONE);
      gl.useProgram(prog);
      gl.uniform1f(pu.uTime, t); gl.uniform1f(pu.uTilt, s.view ? s.view.tilt : s.tilt); gl.uniform1f(pu.uYaw, s.view ? s.view.yaw : 0); gl.uniform1f(pu.uBulge, s.bulge); gl.uniform1f(pu.uDist, s.distance);
      gl.uniform1f(pu.uAspect, bw / Math.max(bh, 1)); gl.uniform1f(pu.uHalfH, bh * 0.5);
      gl.uniform1f(pu.uDotSize, s.dotSize); gl.uniform1f(pu.uBlur, s.blur); gl.uniform1f(pu.uScatter, s.scatter);
      gl.uniform1f(pu.uCore, s.core); gl.uniform1f(pu.uArms, s.arms); gl.uniform1f(pu.uJetAmount, s.jetAmount);
      gl.uniform1f(pu.uJetLen, s.jetLen); gl.uniform1f(pu.uJetSpread, s.jetSpread);
      gl.uniform3fv(pu.uBase, s.base); gl.uniform3fv(pu.uAccent, s.accent);
      gl.bindBuffer(gl.ARRAY_BUFFER, seedBuf); gl.enableVertexAttribArray(aSeed); gl.vertexAttribPointer(aSeed, 4, gl.FLOAT, false, 0, 0);
      gl.bindBuffer(gl.ARRAY_BUFFER, kindBuf); gl.enableVertexAttribArray(aKind); gl.vertexAttribPointer(aKind, 1, gl.FLOAT, false, 0, 0);
      gl.drawArrays(gl.POINTS, 0, built);
    };
    raf = requestAnimationFrame(frame);
    return () => {
      canvas.removeEventListener('webglcontextlost', onLost);
      cancelAnimationFrame(raf); ro.disconnect(); io.disconnect();
      gl.deleteBuffer(seedBuf); gl.deleteBuffer(kindBuf); gl.deleteProgram(prog); gl.getExtension('WEBGL_lose_context')?.loseContext();   // free the context slot now
    };
  }, [gen]);

  return (
    <div ref={hostRef} className={className} style={{ position: 'relative', width: '100%', height: '100%', overflow: 'hidden', ...style }}>
      <canvas key={gen} ref={canvasRef} style={{ position: 'absolute', inset: 0, width: '100%', height: '100%', display: 'block' }} />
    </div>
  );
}
