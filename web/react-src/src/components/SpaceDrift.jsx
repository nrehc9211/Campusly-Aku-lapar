// Campusly's own background: deep space that slowly drifts past. Nothing spins and clicks do nothing.
// Far, middle and near stars move at different speeds over soft clouds of coloured gas.
import { useEffect, useRef } from 'react';

const VERT = `attribute vec2 p; void main() { gl_Position = vec4(p, 0.0, 1.0); }`;
const FRAG = `precision highp float;
uniform vec2 uRes; uniform float uTime; uniform float uDim;
float hash(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
float noise(vec2 p) { vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);
  return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y); }
float fbm(vec2 p) { float v = 0.0, a = 0.5; for (int i = 0; i < 5; i++) { v += a * noise(p); p = p * 2.03 + vec2(17.1, 9.2); a *= 0.5; } return v; }
// one layer of stars: at most one star in each cell
vec3 stars(vec2 uv, float scale, float seed, float bright) {
  vec2 g = uv * scale, id = floor(g), f = fract(g) - 0.5; float r = hash(id + seed);
  if (r < 0.58) return vec3(0.0);
  vec2 off = (vec2(hash(id + seed + 3.7), hash(id + seed + 9.1)) - 0.5) * 0.5; float d = length(f - off);
  float big = smoothstep(0.972, 1.0, r), size = mix(0.018, 0.05, hash(id + seed + 5.3)) * (1.0 + big * 1.2);
  float tw = 0.72 + 0.28 * sin(uTime * (0.5 + r * 1.1) + r * 40.0);
  float core = smoothstep(size, 0.0, d), h = smoothstep(0.24, 0.0, d), glow = big * 0.38 * h * h;
  float t = hash(id + seed + 12.0); vec3 c = t < 0.6 ? vec3(0.93, 0.95, 1.0) : t < 0.8 ? vec3(0.66, 0.78, 1.0) : t < 0.92 ? vec3(0.88, 0.74, 1.0) : vec3(1.0, 0.87, 0.72);
  return c * (core + glow) * tw * bright;
}
void main() {
  vec2 uv = (gl_FragCoord.xy - 0.5 * uRes) / uRes.y;
  // a straight, slow drift with a little floating up and down
  vec2 drift = vec2(uTime * 0.0075, uTime * 0.0022) + 0.012 * vec2(sin(uTime * 0.09), cos(uTime * 0.07));
  vec2 p = uv * 1.15 + drift * 0.55;
  vec2 q = vec2(fbm(p + vec2(0.0, uTime * 0.004)), fbm(p + vec2(5.2, 1.3)));
  float gas = fbm(p * 1.3 + q * 1.5), gas2 = fbm(p * 0.8 - q + vec2(8.3, 2.8));
  vec3 col = mix(vec3(0.008, 0.010, 0.030), vec3(0.016, 0.018, 0.058), smoothstep(-0.6, 0.6, uv.y + uv.x * 0.3));
  col += vec3(0.17, 0.12, 0.42) * pow(smoothstep(0.28, 0.78, gas), 1.35) * 1.05;
  col += vec3(0.04, 0.22, 0.34) * pow(smoothstep(0.34, 0.78, gas2), 1.4) * 0.95;
  col += vec3(0.34, 0.09, 0.30) * pow(smoothstep(0.44, 0.78, q.x * 0.6 + gas * 0.5), 2.0) * 0.7;
  col *= 1.0 - 0.55 * smoothstep(0.55, 0.75, q.y) * smoothstep(0.3, 0.6, gas);   // dark dust
  col += stars(uv + drift * 0.8, 34.0, 1.0, 0.45);
  col += stars(uv + drift * 1.5, 19.0, 21.0, 0.75);
  col += stars(uv + drift * 2.6, 9.0, 47.0, 1.0);
  col *= uDim; col += (hash(gl_FragCoord.xy + fract(uTime)) - 0.5) / 255.0;       // no colour bands
  gl_FragColor = vec4(col, 1.0);
}`;

export default function SpaceDrift({ dim = 1 }) {
  const ref = useRef(null), dimRef = useRef(dim);
  dimRef.current = dim;
  useEffect(() => {
    const canvas = ref.current, gl = canvas.getContext('webgl', { antialias: false, depth: false, alpha: false });
    if (!gl) return undefined;                       // the dark page colour stays
    const shader = (type, src) => { const s = gl.createShader(type); gl.shaderSource(s, src); gl.compileShader(s); return s; };
    const pr = gl.createProgram();
    gl.attachShader(pr, shader(gl.VERTEX_SHADER, VERT)); gl.attachShader(pr, shader(gl.FRAGMENT_SHADER, FRAG)); gl.linkProgram(pr);
    if (!gl.getProgramParameter(pr, gl.LINK_STATUS)) { console.error(gl.getProgramInfoLog(pr)); return undefined; }
    gl.useProgram(pr);
    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer()); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW);
    const at = gl.getAttribLocation(pr, 'p'); gl.enableVertexAttribArray(at); gl.vertexAttribPointer(at, 2, gl.FLOAT, false, 0, 0);
    const u = n => gl.getUniformLocation(pr, n), uRes = u('uRes'), uTime = u('uTime'), uDim = u('uDim');
    const still = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    let raf = 0, last = 0, time = 40;
    const draw = () => { gl.uniform2f(uRes, canvas.width, canvas.height); gl.uniform1f(uTime, time); gl.uniform1f(uDim, dimRef.current); gl.drawArrays(gl.TRIANGLES, 0, 3); };
    const resize = () => { const k = Math.min(window.devicePixelRatio || 1, 1.25); canvas.width = Math.max(1, Math.round(canvas.clientWidth * k)); canvas.height = Math.max(1, Math.round(canvas.clientHeight * k)); gl.viewport(0, 0, canvas.width, canvas.height); draw(); };
    const tick = now => { raf = requestAnimationFrame(tick); const dt = Math.min(0.05, (now - (last || now)) / 1000); last = now; time += dt; draw(); };
    const ro = new ResizeObserver(resize); ro.observe(canvas); resize();
    if (!still) raf = requestAnimationFrame(tick);
    return () => { cancelAnimationFrame(raf); ro.disconnect(); if (!canvas.isConnected) gl.getExtension('WEBGL_lose_context')?.loseContext(); };
  }, []);
  return <canvas ref={ref} aria-hidden="true" style={{ position: 'absolute', inset: 0, width: '100%', height: '100%', display: 'block' }} />;
}
