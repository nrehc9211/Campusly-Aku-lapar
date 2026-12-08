// "Get started": drag the star into the black hole (or just click / press Enter).
// Everything that moves is a transform or an opacity run by the browser's compositor, without React renders,
// and the next page is built while the screen is already black, so nothing stutters.
import { useEffect, useRef } from 'react';

const OUT = 'cubic-bezier(.2, .8, .2, 1)';

/** Covers the screen from the hole outwards, calls `next` while it is black, then fades away. */
function swallow(x, y, next) {
  const r = Math.ceil(Math.hypot(Math.max(x, innerWidth - x), Math.max(y, innerHeight - y))) + 60;
  const cover = document.createElement('div');
  cover.className = 'bh-cover'; cover.setAttribute('aria-hidden', 'true');
  cover.innerHTML = '<i class="glow"></i><i class="dark"></i>';
  const [glow, dark] = cover.children;
  for (const el of [glow, dark]) Object.assign(el.style, { left: x - r + 'px', top: y - r + 'px', width: r * 2 + 'px', height: r * 2 + 'px' });
  document.body.append(cover);
  const grow = [{ transform: 'scale(.004)' }, { transform: 'scale(.05)', offset: 0.28, easing: 'cubic-bezier(.6, 0, .3, 1)' }, { transform: 'scale(1)' }];
  glow.animate([{ transform: 'scale(.004)', opacity: 0.9 }, { transform: 'scale(.075)', opacity: 1, offset: 0.28, easing: 'cubic-bezier(.6, 0, .3, 1)' }, { transform: 'scale(1.12)', opacity: 0 }], { duration: 750, fill: 'both' });
  const a = dark.animate(grow, { duration: 750, fill: 'both' });
  let gone = false;
  const go = () => {
    if (gone) return; gone = true;
    cover.classList.add('full');                     // plain black: the next page can load behind it
    requestAnimationFrame(() => setTimeout(() => {
      next();
      setTimeout(() => { const f = cover.animate([{ opacity: 1 }, { opacity: 0 }], { duration: 400, easing: 'ease-out', fill: 'both' }); f.onfinish = () => cover.remove(); setTimeout(() => cover.remove(), 600); }, 340);
    }, 10));
  };
  a.onfinish = go; setTimeout(go, 1050);             // a hidden tab must not get stuck
}

export default function BlackHoleStart({ label, onEnter }) {
  const btn = useRef(null), star = useRef(null), hole = useRef(null), aura = useRef(null);
  const st = useRef({ x: 0, y: 0, tx: 0, ty: 0, pull: 0, held: false, moved: false, done: false, raf: 0, hx: 0, hy: 0, sx: 0, sy: 0 });
  useEffect(() => () => cancelAnimationFrame(st.current.raf), []);

  /** Star and hole positions are measured once per drag, not on every move. */
  const measure = () => {
    const s = st.current, h = hole.current.getBoundingClientRect(), b = star.current.getBoundingClientRect();
    s.hx = h.left + h.width / 2; s.hy = h.top + h.height / 2; s.sx = b.left + b.width / 2 - s.x; s.sy = b.top + b.height / 2 - s.y;
  };
  const paint = () => {
    const s = st.current;
    star.current.style.transform = `translate3d(${s.x}px, ${s.y}px, 0) scale(${1 - s.pull * 0.4})`;
    hole.current.style.transform = `scale(${1 + s.pull * 0.28})`;
    aura.current.style.opacity = s.pull;
  };
  /** The star follows the pointer softly and is pulled harder the nearer it gets. */
  const tick = () => {
    const s = st.current;
    s.raf = 0;
    if (s.done) return;
    const d0 = Math.hypot(s.sx + s.tx - s.hx, s.sy + s.ty - s.hy), want = s.held ? Math.max(0, Math.min(1, 1 - (d0 - 24) / 210)) : 0;
    const gx = s.hx - s.sx, gy = s.hy - s.sy, g = want * want * 0.45, f = s.held ? 0.34 : 0.15;
    s.x += (s.tx + (gx - s.tx) * g - s.x) * f; s.y += (s.ty + (gy - s.ty) * g - s.y) * f; s.pull += (want - s.pull) * 0.2;
    paint();
    if (s.held && Math.hypot(s.sx + s.x - s.hx, s.sy + s.y - s.hy) < 30) { enter(); return; }
    if (s.held || Math.abs(s.x) + Math.abs(s.y) + s.pull > 0.05) s.raf = requestAnimationFrame(tick);
    else { s.x = s.y = s.pull = 0; paint(); btn.current.classList.remove('held'); }
  };
  const run = () => { if (!st.current.raf) st.current.raf = requestAnimationFrame(tick); };

  const enter = () => {
    const s = st.current;
    if (s.done) return;
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) { s.done = true; onEnter(); return; }
    measure(); s.done = true; s.held = false; cancelAnimationFrame(s.raf);
    btn.current.classList.remove('held'); btn.current.classList.add('eaten');
    const gx = s.hx - s.sx, gy = s.hy - s.sy, vx = s.x - gx, vy = s.y - gy, far = Math.hypot(vx, vy), a0 = Math.atan2(vy, vx), N = 22, frames = [];
    for (let i = 0; i <= N; i++) {                   // the star spirals in and is stretched
      const t = i / N, k = far * Math.pow(1 - t, 1.6), a = a0 + t * t * 4.2, sc = (1 - s.pull * 0.4) * (1 - t * 0.92);
      frames.push({ transform: `translate3d(${gx + Math.cos(a) * k}px, ${gy + Math.sin(a) * k * 0.75}px, 0) rotate(${a}rad) scale(${sc * (1 + t * 0.5)}, ${sc})`, opacity: t > 0.9 ? 0 : 1 });
    }
    const ms = Math.min(340, 230 + far * 0.4);
    star.current.animate(frames, { duration: ms, easing: 'cubic-bezier(.45, 0, .7, .6)', fill: 'both' });
    hole.current.animate([{ transform: `scale(${1 + s.pull * 0.28})` }, { transform: 'scale(1.5)', offset: 0.75 }, { transform: 'scale(.9)', offset: 0.9 }, { transform: 'scale(1.15)' }], { duration: ms + 120, easing: OUT, fill: 'both' });
    aura.current.animate([{ opacity: s.pull }, { opacity: 1 }], { duration: ms, fill: 'both' });
    setTimeout(() => swallow(s.hx, s.hy, onEnter), ms - 60);
  };
  const down = e => {
    const s = st.current;
    if (s.done || e.button) return;
    e.preventDefault(); e.currentTarget.setPointerCapture(e.pointerId);
    measure(); s.px = e.clientX - s.x; s.py = e.clientY - s.y; s.x0 = e.clientX; s.y0 = e.clientY; s.tx = s.x; s.ty = s.y; s.held = true; s.moved = false;
    btn.current.classList.add('held'); run();
  };
  const move = e => {
    const s = st.current;
    if (!s.held) return;
    s.tx = e.clientX - s.px; s.ty = e.clientY - s.py;
    if (Math.hypot(e.clientX - s.x0, e.clientY - s.y0) > 5) s.moved = true;
  };
  const up = () => { const s = st.current; if (!s.held) return; s.held = false; s.tx = s.ty = 0; run(); };
  const click = () => { const s = st.current; if (s.moved) { s.moved = false; return; } enter(); };
  return (
    <button ref={btn} type="button" className="bh" onClick={click} aria-label={label}>
      <span ref={aura} className="bh-aura" aria-hidden="true" />
      <span ref={star} className="bh-star" onPointerDown={down} onPointerMove={move} onPointerUp={up} onPointerCancel={up}><i /></span>
      <span className="bh-text"><b>{label}</b><small>Drag the star into the black hole, or click</small></span>
      <span ref={hole} className="bh-hole" aria-hidden="true"><i className="disc" /><i className="arc" /><i className="core" /></span>
    </button>
  );
}
