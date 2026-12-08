// "3D Hero · TBD": placeholder three.js scene for the Log in / Create account card.
// Soft glossy shapes (sphere, torus, rounded cube, capsule) that float and tilt toward the pointer.
import { useEffect, useRef } from 'react';
import * as THREE from 'three';
import { RoundedBoxGeometry } from 'three/examples/jsm/geometries/RoundedBoxGeometry.js';

export default function HeroScene() {
  const wrapRef = useRef(null);
  const canvasRef = useRef(null);

  useEffect(() => {
    const wrap = wrapRef.current, canvas = canvasRef.current;
    const reduce = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false;
    let renderer;
    try { renderer = new THREE.WebGLRenderer({ canvas, antialias: true, alpha: true }); } catch { return undefined; }
    renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 1.5));
    renderer.toneMapping = THREE.ACESFilmicToneMapping;
    const scene = new THREE.Scene();
    const camera = new THREE.PerspectiveCamera(38, 1, 0.1, 100);
    camera.position.set(0, 0, 12);

    scene.add(new THREE.AmbientLight(0x8f8cff, 0.7));
    const key = new THREE.PointLight(0xffffff, 140, 60); key.position.set(-6, 7, 9); scene.add(key);
    const rim = new THREE.PointLight(0xf0abfc, 90, 60); rim.position.set(7, -4, 5); scene.add(rim);
    const fill = new THREE.PointLight(0x67e8f9, 50, 60); fill.position.set(0, -8, 6); scene.add(fill);

    const group = new THREE.Group(); scene.add(group);
    const glossy = (color, emissive) => new THREE.MeshPhysicalMaterial({ color, emissive, emissiveIntensity: 0.25, roughness: 0.22, metalness: 0.1, clearcoat: 1, clearcoatRoughness: 0.15 });
    const items = [];
    const add = (geo, mat, p, r, s = 1) => { const m = new THREE.Mesh(geo, mat); m.position.set(...p); m.rotation.set(...r); m.scale.setScalar(s); group.add(m); items.push({ m, base: p.slice(), ph: Math.random() * 6 }); return m; };
    add(new THREE.SphereGeometry(1.6, 64, 64), glossy(0x8486ff, 0x3b3dbf), [1.4, 1.0, 0], [0, 0, 0]);
    add(new THREE.TorusGeometry(1.25, 0.5, 48, 96), glossy(0xf5c6ff, 0x7c3aed), [-1.9, -1.6, 0.6], [0.9, 0.3, -0.4]);
    add(new RoundedBoxGeometry(1.7, 1.7, 1.7, 6, 0.42), glossy(0x86efac, 0x0f766e), [2.1, -2.3, -0.4], [0.5, 0.7, 0.2]);
    add(new THREE.CapsuleGeometry(0.42, 1.6, 12, 32), glossy(0xfdba74, 0xc2410c), [-2.2, 1.9, -0.2], [0, 0, 1.0]);
    add(new THREE.SphereGeometry(0.42, 32, 32), glossy(0xffffff, 0x8486ff), [-0.6, -3.1, 1.2], [0, 0, 0]);

    // little star dust
    const D = 260, dpos = new Float32Array(D * 3);
    for (let i = 0; i < D; i++) { dpos[i * 3] = (Math.random() - 0.5) * 14; dpos[i * 3 + 1] = (Math.random() - 0.5) * 14; dpos[i * 3 + 2] = (Math.random() - 0.5) * 6 - 2; }
    const dgeo = new THREE.BufferGeometry(); dgeo.setAttribute('position', new THREE.BufferAttribute(dpos, 3));
    const dust = new THREE.Points(dgeo, new THREE.PointsMaterial({ color: 0xdcdcff, size: 0.05, transparent: true, opacity: 0.8 }));
    scene.add(dust);

    const resize = () => {
      const w = Math.max(1, wrap.clientWidth), h = Math.max(1, wrap.clientHeight);
      renderer.setSize(w, h, false); camera.aspect = w / h;
      camera.position.z = w / h < 0.9 ? 15 : 11; // fit the shapes in a tall card and on a wide screen
      // a picture taller than the window shows more above and below; the shapes keep their size
      camera.fov = 2 * Math.atan(Math.tan(19 * Math.PI / 180) * Math.max(1, h / window.innerHeight)) * 180 / Math.PI;
      camera.updateProjectionMatrix();
      if (reduce) renderer.render(scene, camera);
    };
    const ro = new ResizeObserver(resize); ro.observe(wrap); resize();

    const pointer = { x: 0, y: 0 }, look = { x: 0, y: 0 };
    const onMove = e => { pointer.x = (e.clientX / window.innerWidth) * 2 - 1; pointer.y = (e.clientY / window.innerHeight) * 2 - 1; };
    window.addEventListener('pointermove', onMove, { passive: true });

    let raf = 0, t = 0, last = performance.now();
    const tick = now => {
      const dt = Math.min(0.05, (now - last) / 1000); last = now; t += dt;
      look.x += (pointer.x - look.x) * Math.min(1, dt * 3); look.y += (pointer.y - look.y) * Math.min(1, dt * 3);
      group.rotation.y = look.x * 0.45; group.rotation.x = look.y * 0.3;
      items.forEach(({ m, base, ph }, i) => { m.position.y = base[1] + Math.sin(t * 0.9 + ph) * 0.22; m.rotation.y += dt * (0.15 + i * 0.05); });
      dust.rotation.y = t * 0.02;
      renderer.render(scene, camera);
      raf = requestAnimationFrame(tick);
    };
    if (!reduce) raf = requestAnimationFrame(tick);

    return () => {
      cancelAnimationFrame(raf); ro.disconnect(); window.removeEventListener('pointermove', onMove);
      scene.traverse(o => { o.geometry?.dispose?.(); o.material?.dispose?.(); });
      renderer.dispose(); renderer.forceContextLoss?.();
    };
  }, []);

  return <div className="hero-scene" ref={wrapRef} aria-hidden="true"><canvas ref={canvasRef} /></div>;
}
