/* eslint-disable */
// Cobalt Sprite (MarbleSprite) — Originkit (given by the user). Ported to plain JS for Campusly:
// Framer controls and TypeScript removed; the canvas is transparent (alpha) so many small sprites
// can float on the galaxy; the adaptive-resolution pacing was dropped (the sprites are tiny).
// The ray-traced glass capsule shader and the look/blink/lean logic are unchanged.
import { useEffect, useRef } from 'react';

const DEF = {
  restX: 12, restY: 10, roll: -10, maxTurn: 38, seamAngle: 55, seamTilt: 64, seamOffset: -5,
  shell: 4.5, lip: 6, spriteSize: 59.3, eyeGap: 45, eyeLength: 34, eyeWidth: 10, eyeColor: '#F3F2F8',
  lightAngle: 0, gloss: 100, glow: 100, grain: 0, followMs: 90, blinkMs: 150
};

const VERT = `attribute vec2 aPos; void main(){ gl_Position = vec4(aPos, 0.0, 1.0); }`;

const FRAG = `
uniform vec2  uCenter;
uniform float uRadius;
uniform vec3  uSeamN;
uniform float uSeamD;
uniform float uRi;
uniform float uLip;
uniform vec3  uBallC;
uniform float uBallR;
uniform mat3  uRot;
uniform vec4  uEye;
uniform float uFace;
uniform vec3  uBall;
uniform vec3  uEyeCol;
uniform vec3  uBg;
uniform float uFrost;
uniform float uGloss;
uniform float uGlow;
uniform float uGrain;
uniform vec2  uLight;
uniform float uDpr;
uniform float uTime;
const float IOR = 1.5;
float hash13(vec3 p) { p = fract(p * 0.1031); p += dot(p, p.zyx + 31.32); return fract((p.x + p.y) * p.z); }
float stad(vec2 m, vec2 c, float a, float hl, float hw, float blur) {
    vec2 d = m - c; float ca = cos(a), sa = sin(a);
    vec2 q = vec2(ca * d.x + sa * d.y, -sa * d.x + ca * d.y);
    q.x = max(abs(q.x) - hl, 0.0);
    float w = hw + blur; float k = length(q) / w;
    float v = smoothstep(1.0, 0.6, k) * 0.8 + exp(-k * k * 0.9) * 0.2;
    return v * (hw / w) * ((hl + hw) / (hl + w));
}
vec2 polar(float r, float deg) { float a = radians(deg); return r * vec2(cos(a), sin(a)); }
vec3 env(vec3 R, float blur, float ring, float mz, float upper) {
    vec3 h = R + vec3(0.0, 0.0, 1.0); float lh = length(h);
    vec2 m = lh > 1e-4 ? h.xy / lh : normalize(R.xy + 1e-6);
    m *= mz;
    m = vec2(uLight.x * m.x + uLight.y * m.y, -uLight.y * m.x + uLight.x * m.y);
    float rm = length(m);
    vec3 c = vec3(0.0);
    float mg = 0.3 + blur * 3.0;
    if (m.x > -0.25 - mg && m.y > 0.25 - mg) {
        float s = 0.0;
        s += stad(m, polar(0.884, 92.7), radians(161.0), 0.040, 0.024, blur) * upper;
        s += stad(m, polar(0.839, 73.1), radians(149.0), 0.130, 0.040, blur) * upper;
        s += stad(m, polar(0.892, 61.1), radians(144.0), 0.145, 0.033, blur) * upper;
        s += stad(m, polar(0.884, 33.4), radians(120.0), 0.160, 0.036, blur) * 0.9;
        s += stad(m, polar(0.825, 34.2), radians(116.0), 0.105, 0.040, blur);
        c = vec3(1.0, 0.99, 0.98) * 30.0 * s;
    }
    c += vec3(0.93, 0.95, 1.0) * 3.2 * smoothstep(0.982, 0.999, rm) * ring;
    c += vec3(0.9, 0.93, 1.0) * 0.05 * smoothstep(-0.2, 0.9, m.y) * (1.0 - rm * rm * 0.5);
    return c;
}
float fres(float c) { c = clamp(c, 0.0, 1.0); return 0.04 + 0.96 * pow(1.0 - c, 5.0); }
float frostLight(vec3 P, float ext) {
    vec3 n = normalize(P);
    float kl = max(dot(n, normalize(vec3(-0.95, -0.15, 0.30))), 0.0);
    float kb = max(dot(n, normalize(vec3(0.55, -0.60, -0.60))), 0.0);
    vec3 Lo = normalize(vec3(-0.10, 0.15, 0.98));
    vec3 oc = uBallC - P; float tc = max(dot(oc, Lo), 0.0);
    float dist = length(oc - Lo * tc);
    float shade = smoothstep(uBallR * 0.95, uBallR * 1.12, dist);
    return 0.02 + ext * 1.1 * kl * kl * kl + (0.85 * kb * kb + 0.05) * shade;
}
vec2 sphereHit(vec3 ro, vec3 rd, vec3 c, float r) {
    vec3 oc = ro - c; float b = dot(oc, rd);
    float h = b * b - (dot(oc, oc) - r * r);
    if (h < 0.0) return vec2(-1.0);
    h = sqrt(h); return vec2(-b - h, -b + h);
}
vec4 pill(vec2 q, float px) {
    float open = max(uEye.w, 0.12);
    float hl = uEye.y * open;
    float hw = uEye.z * mix(0.7, 1.0, open);
    vec2 a = vec2(q.x, max(abs(q.y) - hl, 0.0) * sign(q.y));
    a.y /= mix(0.45, 1.0, open);
    float dd = length(a);
    float cov = smoothstep(hw + px, hw - px, dd);
    float hgt = sqrt(max(hw * hw - dd * dd, 0.0));
    vec2 dir = dd > 1e-5 ? a / dd : vec2(0.0);
    return vec4(cov, dir * dd, hgt);
}
vec3 shadeBall(vec3 P, vec3 rd, float px) {
    vec3 N = normalize(P - uBallC);
    vec3 nl = N * uRot;
    vec3 albedo = uBall; float eye = 0.0; vec3 Ns = N;
    if (uFace > 0.5 && nl.z > cos(min(uEye.x + uEye.y + uEye.z + 0.05, 3.0))) {
        float lon = atan(nl.x, nl.z);
        float lat = asin(clamp(nl.y, -1.0, 1.0));
        float cl = cos(lat);
        float pa = px / uBallR * 1.2;
        float side = lon < 0.0 ? -1.0 : 1.0;
        vec2 q = vec2((lon - side * uEye.x) * cl, lat);
        vec4 e = pill(q, pa);
        if (e.x > 0.0) {
            vec3 tu = vec3(cos(lon), 0.0, -sin(lon));
            vec3 tv = vec3(-sin(lat) * sin(lon), cl, -sin(lat) * cos(lon));
            vec3 bent = normalize(nl * max(e.w, 1e-4) + (tu * e.y + tv * e.z) * 0.85);
            Ns = normalize(uRot * bent);
            eye = e.x;
            albedo = mix(albedo, uEyeCol, e.x);
        }
    }
    vec3 n = normalize(mix(N, Ns, eye));
    vec3 Lk = normalize(vec3(0.62, 0.62, 0.48));
    float d = clamp((dot(n, Lk) + 0.6) / 1.6, 0.0, 1.0);
    vec3 c = albedo * (0.80 + 0.30 * d);
    float rimLift = pow(1.0 - clamp(n.z, 0.0, 1.0), 1.6) * smoothstep(-0.5, 0.7, dot(n.xy, vec2(0.55, 0.83)));
    c += vec3(0.30, 0.31, 0.29) * rimLift * (1.0 - eye);
    float wash = pow(max(dot(n, normalize(vec3(0.62, 0.62, 0.35))), 0.0), 1.5);
    c += vec3(0.45, 0.46, 0.42) * wash * (1.0 - eye);
    c += vec3(0.30) * pow(max(dot(n, normalize(vec3(0.58, 0.50, 0.64))), 0.0), 2.2) * eye;
    vec3 R = reflect(rd, n);
    float F = 0.04 + 0.96 * pow(1.0 - max(dot(-rd, n), 0.0), 5.0);
    c += env(R, mix(0.06, 0.04, eye), 0.10, 1.15, 0.15) * mix(F * 1.2, F * 1.8 + 0.03, eye) * uGloss;
    c = mix(c, c * vec3(0.86, 0.87, 1.0), eye * (1.0 - d));
    return c;
}
vec3 backWall(vec3 Pw, vec3 rd, float px) {
    vec3 Nin = -Pw / uRi;
    float side = dot(uSeamN, Pw) - uSeamD;
    float fm = smoothstep(0.012, -0.012, side) * min(uFrost, 1.0);
    float F = fres(dot(-rd, Nin));
    vec3 clear = uBg * 0.85 + env(reflect(rd, Nin), 0.02, 0.4, 1.0, 1.0) * F * 0.55 * uGloss;
    float g = smoothstep(0.25, 0.8, 1.0 - abs(dot(rd, Nin)));
    clear += vec3(0.003, 0.0035, 0.005) + vec3(0.040, 0.042, 0.052) * g * g;
    if (fm <= 0.0) return clear;
    vec3 frosted = vec3(0.84, 0.88, 0.97) * 0.42 * frostLight(Pw, 0.25);
    return mix(clear, frosted, fm);
}
vec4 seamBand(vec2 p, float px) {
    if (abs(uSeamN.z) < 1e-3) return vec4(0.0, 0.0, -9.0, 0.0);
    float zp = (uSeamD - uSeamN.x * p.x - uSeamN.y * p.y) / uSeamN.z;
    vec3 P = vec3(p, zp);
    float rp = length(P);
    if (rp < uLip - 0.02 || rp > 1.0) return vec4(0.0, 0.0, zp, 0.0);
    vec2 g = (P.xy - P.z * uSeamN.xy / uSeamN.z) / max(rp, 1e-4);
    float sw = 1.0 - uLip;
    float s = (rp - uLip) / sw;
    float ds = length(g) * px / sw;
    float body = smoothstep(-ds, ds, s) * smoothstep(1.0 + ds, 1.0 - ds, s);
    float w = max(1.3 * ds, 0.07);
    float lines = 0.0;
    lines += 1.00 * smoothstep(max(1.8 * ds, 0.14), 0.0, abs(s - 0.90));
    lines += 0.70 * smoothstep(w, 0.0, abs(s - 0.50));
    lines += 0.85 * smoothstep(w, 0.0, abs(s - 0.08));
    float dark = 0.0;
    dark += smoothstep(w * 1.3, 0.0, abs(s - 0.70));
    dark += smoothstep(w * 1.1, 0.0, abs(s - 0.29));
    return vec4(body, clamp(lines, 0.0, 1.0), zp, clamp(dark, 0.0, 1.0));
}
float tone(float x) { return x < 0.8 ? x : 0.8 + 0.2 * (1.0 - exp(-(x - 0.8) / 0.2)); }
void main() {
    float px = 1.0 / uRadius;
    vec2 p = (gl_FragCoord.xy - uCenter) * px;
    float r = length(p);
    vec3 rd = vec3(0.0, 0.0, -1.0);
    float x = max(r - 1.0, 0.0);
    vec3 halo = vec3(0.92, 0.95, 1.0) * (0.11 * exp(-x / 0.006) + 0.03 * exp(-x / 0.02)) * uGlow;
    vec3 col = uBg;
    float cov = 1.0 - smoothstep(1.0 - px, 1.0 + px, r);
    if (cov > 0.0) {
        float rr = min(r, 0.99999);
        vec3 P0 = vec3(p, sqrt(1.0 - rr * rr));
        vec3 N0 = P0;
        float Fo = fres(N0.z);
        vec3 refl = env(reflect(rd, N0), 0.0, 1.0, 1.0, 1.0) * Fo * uGloss;
        float frontSide = dot(uSeamN, P0) - uSeamD;
        float fm = smoothstep(0.012, -0.012, frontSide) * min(uFrost, 1.0);
        float thick = max(uFrost - 1.0, 0.0);
        vec3 r1 = refract(rd, N0, 1.0 / IOR);
        vec2 hi = sphereHit(P0, r1, vec3(0.0), uRi);
        vec3 Pi = P0 + r1 * hi.x;
        vec3 Ni = Pi / uRi;
        vec3 r2 = refract(r1, Ni, IOR);
        vec3 inner;
        float ballZ = -9.0;
        float tir = 1.0 - step(0.0, hi.x) * step(1e-4, dot(r2, r2));
        if (tir < 0.5) {
            vec2 hb = sphereHit(Pi, r2, uBallC, uBallR);
            if (hb.x > 0.0) { vec3 Pb = Pi + r2 * hb.x; ballZ = Pb.z; inner = shadeBall(Pb, r2, px); }
            else { vec2 hw = sphereHit(Pi, r2, vec3(0.0), uRi); inner = backWall(Pi + r2 * hw.y, r2, px); }
            inner *= vec3(0.96, 0.975, 0.985);
            if (fm > 0.0) {
                vec3 oc = uBallC - Pi; float tc = max(dot(oc, r2), 0.0);
                float dist = length(oc - r2 * tc);
                float bc = smoothstep(uBallR + 0.24, uBallR - 0.22, dist);
                vec3 behind = mix(inner * 0.35, uBall * 0.60, bc);
                float milk = pow(smoothstep(0.80 + 0.2 * thick, 0.22, N0.z), 1.8 - 1.0 * thick);
                float sharp = smoothstep(0.75, 0.95, N0.z) * (1.0 - thick);
                behind = mix(behind, inner, sharp * 0.3);
                float scatter = (0.55 + frostLight(P0, 0.85)) * (0.02 + 0.98 * milk);
                vec3 frosted = behind * (1.0 - milk * 0.8) + vec3(0.88, 0.90, 0.97) * scatter;
                inner = mix(inner, frosted, fm);
            }
        } else {
            vec3 rt = reflect(r1, normalize(Pi));
            if (hi.x <= 0.0) rt = r1;
            vec2 ho = sphereHit(P0 + r1 * max(hi.x, 0.0), rt, vec3(0.0), 1.0);
            vec3 P2 = P0 + r1 * max(hi.x, 0.0) + rt * ho.y;
            vec3 r3 = refract(rt, -normalize(P2), IOR);
            if (dot(r3, r3) < 1e-4) r3 = rt;
            float b = (r - uRi) / (1.0 - uRi);
            vec3 clearRim = uBg * 0.6 + env(r3, 0.03, 0.05, 1.0, 1.0) * 0.20 + vec3(0.040, 0.042, 0.052) * (0.8 + 0.6 * b);
            clearRim += vec3(0.9, 0.93, 1.0) * 0.6 * exp(-pow(b / 0.12, 2.0)) * smoothstep(-0.1, 0.8, p.y);
            inner = clearRim;
            if (fm > 0.0) { vec3 frostRim = vec3(0.88, 0.90, 0.97) * (0.55 + frostLight(P0, 0.85)) * 1.15; inner = mix(clearRim, frostRim, fm); }
        }
        col = inner * (1.0 - Fo) + refl;
        vec4 sb = seamBand(p, px);
        if (sb.x > 0.0 && sb.z > ballZ) {
            float hidden = sb.z < 0.0 ? fm * 0.85 : 0.0;
            float a = sb.x * (1.0 - hidden);
            vec3 edge = vec3(0.95, 0.97, 1.0) * 1.6;
            vec3 c2 = col * 0.62 + vec3(0.12, 0.125, 0.15) * (0.6 + 0.6 * min(uFrost, 1.0));
            c2 = mix(c2, c2 * 0.35, sb.w * 0.8);
            c2 = mix(c2, edge, sb.y);
            col = mix(col, c2, a);
        }
    }
    // CAMPUSLY: transparent outside the capsule (premultiplied alpha), keeping the soft halo
    col = mix(halo, col, cov);
    col = vec3(tone(col.r), tone(col.g), tone(col.b));
    col = pow(clamp(col, 0.0, 1.0), vec3(1.0 / 2.2));
    float alpha = max(cov, clamp(max(col.r, max(col.g, col.b)) * (1.0 - cov), 0.0, 1.0));
    gl_FragColor = vec4(col, alpha);
}
`;

function toRGB(css) {
  let h = String(css || '#000').trim().replace('#', '');
  if (h.length === 3) h = h.split('').map(c => c + c).join('');
  const n = parseInt(h.slice(0, 6), 16) || 0;
  return [((n >> 16) & 255) / 255, ((n >> 8) & 255) / 255, (n & 255) / 255];
}
const lin = css => toRGB(css).map(c => Math.pow(c, 2.2));
function compile(gl, type, src) {
  const sh = gl.createShader(type); gl.shaderSource(sh, src); gl.compileShader(sh);
  if (!gl.getShaderParameter(sh, gl.COMPILE_STATUS)) { console.warn('MarbleSprite:', gl.getShaderInfoLog(sh)); gl.deleteShader(sh); return null; }
  return sh;
}
// CAMPUSLY: browsers allow only about 16 WebGL contexts, so every planet is drawn by ONE hidden
// WebGL canvas and then copied to its own small 2D canvas.
const UNI = ['uCenter', 'uRadius', 'uSeamN', 'uSeamD', 'uRi', 'uLip', 'uBallC', 'uBallR', 'uRot', 'uEye', 'uFace', 'uBall', 'uEyeCol', 'uBg', 'uFrost', 'uGloss', 'uGlow', 'uGrain', 'uLight', 'uDpr', 'uTime'];
let shared = null, users = 0;
function sharedGL() {
  if (shared && !shared.gl.isContextLost()) return shared;
  const canvas = document.createElement('canvas');
  const gl = canvas.getContext('webgl', { alpha: true, premultipliedAlpha: true, antialias: false, depth: false, stencil: false, powerPreference: 'low-power' });
  if (!gl) return null;
  const hp = gl.getShaderPrecisionFormat(gl.FRAGMENT_SHADER, gl.HIGH_FLOAT);
  const vs = compile(gl, gl.VERTEX_SHADER, VERT), fs = compile(gl, gl.FRAGMENT_SHADER, 'precision ' + (hp && hp.precision > 0 ? 'highp' : 'mediump') + ' float;\n' + FRAG);
  if (!vs || !fs) return null;
  const prog = gl.createProgram();
  gl.attachShader(prog, vs); gl.attachShader(prog, fs); gl.bindAttribLocation(prog, 0, 'aPos'); gl.linkProgram(prog);
  if (!gl.getProgramParameter(prog, gl.LINK_STATUS)) return null;
  gl.useProgram(prog);
  gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
  gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW);
  gl.enableVertexAttribArray(0); gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0);
  const uni = {}; UNI.forEach(n => { uni[n] = gl.getUniformLocation(prog, n); });
  canvas.addEventListener('webglcontextlost', () => { if (shared && shared.canvas === canvas) shared = null; });
  shared = { canvas, gl, uni };
  return shared;
}
function rotX(v, a) { const c = Math.cos(a), s = Math.sin(a); return [v[0], c * v[1] - s * v[2], s * v[1] + c * v[2]]; }
function rotY(v, a) { const c = Math.cos(a), s = Math.sin(a); return [c * v[0] + s * v[2], v[1], -s * v[0] + c * v[2]]; }
const DEG = Math.PI / 180;
const FIT = 0.709;

/**
 * A glass capsule with a coloured sprite inside whose pill eyes look at the cursor and blink.
 * spriteColor tints the sprite; the eyes follow the pointer anywhere on the page.
 */
// CAMPUSLY: fx = { dizzy: 0 | 1 } is read every frame; when dizzy the eyes roll round and half close.
export default function MarbleSprite({ spriteColor = '#1400F6', scale = 125, frost = 5, reach = 10, lean = 10, blink = 10, float = 12, fx = null, className = '', style }) {
  const hostRef = useRef(null);
  const canvasRef = useRef(null);
  const propsRef = useRef(null);
  propsRef.current = { spriteColor, scale, frost, reach, lean, blink, float, fx };

  useEffect(() => {
    const host = hostRef.current, canvas = canvasRef.current;
    if (!sharedGL()) return undefined;
    users++;
    const ctx = canvas.getContext('2d');
    const reduce = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false;

    let cssW = 1, cssH = 1;
    const fit = () => {
      cssW = Math.max(1, host.clientWidth); cssH = Math.max(1, host.clientHeight);
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      canvas.width = Math.round(cssW * dpr); canvas.height = Math.round(cssH * dpr);
    };
    const ro = new ResizeObserver(fit); ro.observe(host); fit();

    const pointer = { x: 0, y: 0, active: false, down: false };
    const onMove = e => { pointer.x = e.clientX; pointer.y = e.clientY; pointer.active = true; };
    const onDown = () => { pointer.down = true; };
    const onUp = () => { pointer.down = false; };
    window.addEventListener('pointermove', onMove, { passive: true });
    window.addEventListener('pointerdown', onDown, { passive: true });
    window.addEventListener('pointerup', onUp, { passive: true });
    let visible = true;
    const io = new IntersectionObserver(es => { visible = es.some(e => e.isIntersecting); }); io.observe(host);

    let yaw = DEF.restX * DEG, pitch = DEF.restY * DEG, leanX = 0, leanY = 0, open = 1, squint = 0, dizzy = 0;
    let nextBlink = 1 + Math.random() * 3, blinkT = -1, clock = Math.random() * 10, last = 0, raf = 0;
    const rot = new Float32Array(9);

    const frame = now => {
      raf = requestAnimationFrame(frame);
      if (!visible || document.hidden) { last = 0; return; }
      const dt = last ? Math.min(0.1, (now - last) / 1000) : 0.016; last = now;
      const p = propsRef.current, a = DEF;
      clock += dt;
      const fl = reduce ? 0 : p.float / 10;
      const radius = FIT * (p.scale / 100) * Math.min(cssW, cssH) * 0.5;
      const cx = cssW * 0.5 + Math.sin(clock * 0.53) * fl * 0.035 * radius;
      const cy = cssH * 0.5 + Math.sin(clock * 0.8) * fl * 0.07 * radius;
      let tx = a.restX * DEG, ty = a.restY * DEG, lx = 0, ly = 0;
      if (pointer.active && !reduce) {
        const r = host.getBoundingClientRect();
        const k = r.width / Math.max(1, cssW);
        const dx = ((pointer.x - r.left) / k - cx) / radius;
        const dy = -((pointer.y - r.top) / k - cy) / radius;
        const D = 16 / p.reach, lim = a.maxTurn * DEG;
        tx = Math.max(-lim, Math.min(lim, Math.atan2(dx, D)));
        ty = Math.max(-lim, Math.min(lim, Math.atan2(dy, Math.hypot(dx, D))));
        const kk = (p.lean / 10) * 22 * DEG;
        lx = Math.max(-1, Math.min(1, dx / 2.5)) * kk; ly = Math.max(-1, Math.min(1, dy / 2.5)) * kk;
      }
      lx += Math.sin(clock * 0.53) * 3 * DEG * fl; ly += Math.sin(clock * 0.41 + 0.7) * 2 * DEG * fl;
      // CAMPUSLY: dizzy -> the eyes roll round in circles and the body sways
      dizzy += ((p.fx && p.fx.dizzy ? 1 : 0) - dizzy) * (1 - Math.exp(-dt / 0.25));
      if (dizzy > 0.01) {
        const lim = a.maxTurn * DEG;
        tx += (Math.cos(clock * 11) * lim - tx) * dizzy; ty += (Math.sin(clock * 11) * lim * 0.8 - ty) * dizzy;
        lx += Math.sin(clock * 7) * 0.4 * dizzy; ly += Math.cos(clock * 7) * 0.25 * dizzy;
      }
      const kf = 1 - Math.exp(-dt / (a.followMs / 1000));
      yaw += (tx - yaw) * kf; pitch += (ty - pitch) * kf;
      const kl = 1 - Math.exp(-dt / 0.35);
      leanX += (lx - leanX) * kl; leanY += (ly - leanY) * kl;
      const bd = a.blinkMs / 1000;
      if (!reduce && p.blink > 0) { nextBlink -= dt; if (nextBlink <= 0 && blinkT < 0) { blinkT = 0; nextBlink = (11 - p.blink) * (0.5 + Math.random()); } }
      let o = 1;
      if (blinkT >= 0) { blinkT += dt; const u = blinkT / bd; o = u < 0.4 ? 1 - u / 0.4 : Math.min(1, (u - 0.4) / 0.6); if (u >= 1) blinkT = -1; }
      squint += ((pointer.down ? 1 : 0) - squint) * (1 - Math.exp(-dt / 0.06));
      open = Math.min(o, 1 - squint * 0.8, 1 - dizzy * 0.45);

      // draw (device px)
      const sh = sharedGL(); if (!sh) return;
      const { gl, uni } = sh, W = canvas.width, H = canvas.height, s = W / cssW;
      if (sh.canvas.width < W) sh.canvas.width = W;
      if (sh.canvas.height < H) sh.canvas.height = H;
      gl.viewport(0, 0, W, H);
      const R = radius * s, CX = cx * s, CY = cy * s;
      const cp = Math.cos(pitch), fx = Math.sin(yaw) * cp, fy = Math.sin(pitch), fz = Math.cos(yaw) * cp;
      const rl = Math.hypot(fz, fx) || 1, rx = fz / rl, rz = -fx / rl;
      const ux = fy * rz, uy = fz * rx - fx * rz, uz = -fy * rx;
      const cr = Math.cos(a.roll * DEG), sr = Math.sin(a.roll * DEG);
      rot[0] = rx * cr + ux * sr; rot[1] = uy * sr; rot[2] = rz * cr + uz * sr;
      rot[3] = ux * cr - rx * sr; rot[4] = uy * cr; rot[5] = uz * cr - rz * sr;
      rot[6] = fx; rot[7] = fy; rot[8] = fz;
      const sa = a.seamAngle * DEG, st = a.seamTilt * DEG;
      let n = [Math.cos(sa) * Math.sin(st), Math.sin(sa) * Math.sin(st), Math.cos(st)];
      n = rotY(n, leanX); n = rotX(n, -leanY);
      const ri = 1 - a.shell / 100, lip = Math.max(0.3, ri - a.lip / 100), br = Math.min(ri - 0.02, a.spriteSize / 100);
      const by = reduce ? 0 : Math.sin(clock * 0.8 - 0.9) * fl * 0.045;
      gl.clearColor(0, 0, 0, 0); gl.clear(gl.COLOR_BUFFER_BIT);
      gl.uniform2f(uni.uCenter, CX, H - CY); gl.uniform1f(uni.uRadius, R);
      gl.uniform3f(uni.uSeamN, n[0], n[1], n[2]); gl.uniform1f(uni.uSeamD, a.seamOffset / 100);
      gl.uniform1f(uni.uRi, ri); gl.uniform1f(uni.uLip, lip);
      gl.uniform3f(uni.uBallC, 0, by, 0); gl.uniform1f(uni.uBallR, br);
      gl.uniformMatrix3fv(uni.uRot, false, rot);
      gl.uniform4f(uni.uEye, (a.eyeGap / 2) * DEG, Math.max(0, (a.eyeLength - a.eyeWidth) / 2) * DEG, (a.eyeWidth / 2) * DEG, open);
      gl.uniform1f(uni.uFace, 1);
      const bc = lin(p.spriteColor), ec = lin(a.eyeColor);
      gl.uniform3f(uni.uBall, bc[0], bc[1], bc[2]); gl.uniform3f(uni.uEyeCol, ec[0], ec[1], ec[2]);
      gl.uniform3f(uni.uBg, 0, 0, 0);
      gl.uniform1f(uni.uFrost, Math.max(0, Math.min(2, p.frost / 5)));
      gl.uniform1f(uni.uGloss, a.gloss / 100); gl.uniform1f(uni.uGlow, a.glow / 100); gl.uniform1f(uni.uGrain, 0);
      gl.uniform2f(uni.uLight, Math.cos(a.lightAngle * DEG), Math.sin(a.lightAngle * DEG));
      gl.uniform1f(uni.uDpr, s); gl.uniform1f(uni.uTime, clock % 100);
      gl.enable(gl.SCISSOR_TEST); gl.scissor(0, 0, W, H);
      gl.drawArrays(gl.TRIANGLES, 0, 3);
      ctx.clearRect(0, 0, W, H); ctx.drawImage(sh.canvas, 0, sh.canvas.height - H, W, H, 0, 0, W, H);
    };
    raf = requestAnimationFrame(frame);
    return () => {
      cancelAnimationFrame(raf); ro.disconnect(); io.disconnect();
      window.removeEventListener('pointermove', onMove); window.removeEventListener('pointerdown', onDown); window.removeEventListener('pointerup', onUp);
      users--;
      setTimeout(() => { if (!users && shared) { const old = shared; shared = null; old.gl.getExtension('WEBGL_lose_context')?.loseContext(); } }, 1500);   // nobody needs it: free the slot
    };
  }, []);

  return (
    <div ref={hostRef} className={className} style={{ position: 'relative', width: '100%', height: '100%', ...style }} aria-hidden="true">
      <canvas ref={canvasRef} style={{ position: 'absolute', inset: 0, width: '100%', height: '100%', display: 'block' }} />
    </div>
  );
}
