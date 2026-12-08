// The Big Bang from the first v3 version (the user prefers this one): a bright point grows, a white
// flash, ~24k particles explode out of the centre, slow down and swirl into a spiral – then this
// layer fades out while the Accretion Disc galaxy takes over. Removed from the page when done.
import { useEffect, useRef } from 'react';
import * as THREE from 'three';

const INTRO = 3.4;     // seconds of the explosion → swirl
const FADE_AT = 2.6;   // start fading this layer out
const FADE_LEN = 1.0;
const RADIUS = 9.5;

const VERT = `
attribute vec3 aDir; attribute float aSpeed; attribute vec3 aColor; attribute float aSize; attribute float aRadius;
uniform float uT; uniform float uTime; uniform float uScale;
varying vec3 vColor; varying float vAlpha;
float easeOutExpo(float x){ return x >= 1.0 ? 1.0 : 1.0 - pow(2.0, -10.0 * x); }
float easeInOut(float x){ return x < 0.5 ? 4.0 * x * x * x : 1.0 - pow(-2.0 * x + 2.0, 3.0) / 2.0; }
void main(){
  float ang = uTime * 0.10 / (0.35 + aRadius * 0.11);
  float c = cos(ang), s = sin(ang);
  vec3 tgt = vec3(position.x * c - position.z * s, position.y, position.x * s + position.z * c);
  vec3 boom = aDir * aSpeed * easeOutExpo(clamp(uT / 0.30, 0.0, 1.0));
  float k = easeInOut(clamp((uT - 0.26) / 0.74, 0.0, 1.0));
  vec3 p = mix(boom, tgt, k);
  vec4 mv = modelViewMatrix * vec4(p, 1.0);
  gl_Position = projectionMatrix * mv;
  gl_PointSize = aSize * uScale * (1.0 + (1.0 - k) * 1.2) / -mv.z;
  vColor = mix(vec3(1.0, 0.95, 0.92), aColor, k);
  vAlpha = smoothstep(0.0, 0.05, uT);
}`;
const FRAG = `
varying vec3 vColor; varying float vAlpha;
void main(){
  float d = length(gl_PointCoord - 0.5);
  float a = smoothstep(0.5, 0.0, d); a *= a;
  gl_FragColor = vec4(vColor * a * vAlpha, a * vAlpha);
}`;

function glowTexture() {
  const c = document.createElement('canvas'); c.width = c.height = 256;
  const g = c.getContext('2d');
  const grd = g.createRadialGradient(128, 128, 0, 128, 128, 128);
  grd.addColorStop(0, 'rgba(255,255,255,1)'); grd.addColorStop(0.18, 'rgba(255,236,250,0.9)');
  grd.addColorStop(0.45, 'rgba(150,140,255,0.35)'); grd.addColorStop(1, 'rgba(60,40,160,0)');
  g.fillStyle = grd; g.fillRect(0, 0, 256, 256);
  const t = new THREE.CanvasTexture(c); t.colorSpace = THREE.SRGBColorSpace; return t;
}

export default function BigBangIntro({ onDone }) {
  const wrapRef = useRef(null), canvasRef = useRef(null), flashRef = useRef(null);
  const doneRef = useRef(onDone); doneRef.current = onDone;

  useEffect(() => {
    const wrap = wrapRef.current, canvas = canvasRef.current;
    let renderer;
    try { renderer = new THREE.WebGLRenderer({ canvas, antialias: true, alpha: true }); } catch { doneRef.current?.(); return undefined; }
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    renderer.setPixelRatio(dpr);
    const scene = new THREE.Scene();
    const camera = new THREE.PerspectiveCamera(48, 1, 0.1, 400);
    camera.position.set(0, 5.2, 15.5); camera.lookAt(0, 0, 0);

    const N = 24000;
    const pos = new Float32Array(N * 3), dir = new Float32Array(N * 3), col = new Float32Array(N * 3);
    const speed = new Float32Array(N), size = new Float32Array(N), rad = new Float32Array(N);
    const inner = new THREE.Color('#fff0f6'), mid = new THREE.Color('#a5a6ff'), outer = new THREE.Color('#4338ca'), pink = new THREE.Color('#f0abfc'), cyan = new THREE.Color('#67e8f9');
    const tmp = new THREE.Color();
    for (let i = 0; i < N; i++) {
      const r = Math.pow(Math.random(), 1.45) * RADIUS, branch = ((i % 4) / 4) * Math.PI * 2, spin = r * 0.82, spread = 0.28 + r * 0.16;
      const rnd = () => Math.pow(Math.random(), 3) * (Math.random() < 0.5 ? 1 : -1) * spread;
      pos[i * 3] = Math.cos(branch + spin) * r + rnd(); pos[i * 3 + 1] = rnd() * 0.35 * (1 - r / (RADIUS * 1.3)); pos[i * 3 + 2] = Math.sin(branch + spin) * r + rnd();
      const t = r / RADIUS;
      tmp.copy(inner).lerp(mid, Math.min(1, t * 1.6)).lerp(outer, Math.max(0, t - 0.45) * 1.6);
      const roll = Math.random(); if (roll < 0.06) tmp.lerp(pink, 0.7); else if (roll < 0.09) tmp.lerp(cyan, 0.6);
      col[i * 3] = tmp.r; col[i * 3 + 1] = tmp.g; col[i * 3 + 2] = tmp.b;
      const th = Math.random() * Math.PI * 2, ph = Math.acos(2 * Math.random() - 1);
      dir[i * 3] = Math.sin(ph) * Math.cos(th); dir[i * 3 + 1] = Math.cos(ph) * 0.45; dir[i * 3 + 2] = Math.sin(ph) * Math.sin(th);
      speed[i] = 3 + Math.random() * 15; size[i] = (0.5 + Math.random() * 1.4) * (r < 1.5 ? 1.8 : 1); rad[i] = r;
    }
    const geo = new THREE.BufferGeometry();
    geo.setAttribute('position', new THREE.BufferAttribute(pos, 3)); geo.setAttribute('aDir', new THREE.BufferAttribute(dir, 3));
    geo.setAttribute('aColor', new THREE.BufferAttribute(col, 3)); geo.setAttribute('aSpeed', new THREE.BufferAttribute(speed, 1));
    geo.setAttribute('aSize', new THREE.BufferAttribute(size, 1)); geo.setAttribute('aRadius', new THREE.BufferAttribute(rad, 1));
    const mat = new THREE.ShaderMaterial({ vertexShader: VERT, fragmentShader: FRAG, transparent: true, depthWrite: false, blending: THREE.AdditiveBlending,
      uniforms: { uT: { value: 0 }, uTime: { value: 0 }, uScale: { value: 60 } } });
    scene.add(new THREE.Points(geo, mat));
    const tex = glowTexture();
    const core = new THREE.Sprite(new THREE.SpriteMaterial({ map: tex, blending: THREE.AdditiveBlending, depthWrite: false, transparent: true }));
    scene.add(core);

    const resize = () => {
      const w = Math.max(1, wrap.clientWidth), h = Math.max(1, wrap.clientHeight);
      renderer.setSize(w, h, false); camera.aspect = w / h; camera.updateProjectionMatrix();
      mat.uniforms.uScale.value = 62 * dpr * (h / 900);
    };
    const ro = new ResizeObserver(resize); ro.observe(wrap); resize();

    const start = performance.now();
    let raf = 0, finished = false;
    const tick = now => {
      const sec = (now - start) / 1000, t = Math.min(1, sec / INTRO);
      mat.uniforms.uT.value = t; mat.uniforms.uTime.value = sec;
      let cs; if (t < 0.08) cs = 0.4 + (t / 0.08) * 1.6; else if (t < 0.22) cs = 2 + ((t - 0.08) / 0.14) * 11; else cs = 13 - Math.min(1, (t - 0.22) / 0.5) * 9.6;
      core.scale.setScalar(cs);
      if (flashRef.current) { const f = t < 0.09 ? 0 : t < 0.16 ? (t - 0.09) / 0.07 : Math.max(0, 1 - (t - 0.16) / 0.3); flashRef.current.style.opacity = String(f * 0.9); }
      const fade = Math.max(0, Math.min(1, (sec - FADE_AT) / FADE_LEN));
      wrap.style.opacity = String(1 - fade);
      renderer.render(scene, camera);
      if (fade >= 1) { if (!finished) { finished = true; doneRef.current?.(); } return; }
      raf = requestAnimationFrame(tick);
    };
    raf = requestAnimationFrame(tick);
    return () => {
      cancelAnimationFrame(raf); ro.disconnect();
      geo.dispose(); mat.dispose(); tex.dispose(); core.material.dispose();
      renderer.dispose(); renderer.forceContextLoss?.();
    };
  }, []);

  return (
    <div className="bb-intro" ref={wrapRef} aria-hidden="true">
      <canvas ref={canvasRef} />
      <div className="bb-intro-flash" ref={flashRef} />
    </div>
  );
}
