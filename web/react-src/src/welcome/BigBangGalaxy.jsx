// Page 1 hero:
//  1. the Big Bang from the first version (BigBangIntro: flash + exploding particles that swirl),
//  2. the rotating Accretion Disc galaxy grows out of it (big: about 3/4 of the screen),
//  3. the 6 product portals (glass marble sprites whose eyes follow the cursor) fade in.
// The portals sit at fixed screen spots kept free of the headline, the hub card and the rail.
import { useEffect, useRef, useState } from 'react';
import AccretionDisc from '../components/AccretionDisc.jsx';
import MarbleSprite from '../components/MarbleSprite.jsx';
import BigBangIntro from './BigBangIntro.jsx';

// Screen point of the Big Bang / galaxy centre (fractions of the Home page). Also used by the
// particle headline, whose particles fly out of this point.
export const BANG_CENTER = [0.5, 0.58];

// left %, top % of the Home page (portal centre).
export const PORTAL_SPOTS = {
  assistant: [52, 46],
  teammate: [31, 75],
  lost: [13, 79],
  spectrum: [45, 85],
  resume: [69, 84],
  market: [87, 74]
};

export default function BigBangGalaxy({ products, active, onHover, onPick, onReady, onPhase }) {
  const [phase, setPhase] = useState('bang');      // bang -> grow -> ready
  const [introOn, setIntroOn] = useState(true);
  const cb = useRef({}); cb.current = { onReady, onPhase };

  useEffect(() => {
    const reduce = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false;
    const go = p => { setPhase(p); cb.current.onPhase?.(p); if (p === 'ready') cb.current.onReady?.(); };
    if (reduce) { setIntroOn(false); go('ready'); return undefined; }
    cb.current.onPhase?.('bang');
    const t1 = setTimeout(() => go('grow'), 1300);   // disc starts to appear while the swirl settles
    const t2 = setTimeout(() => go('ready'), 3200);
    return () => { clearTimeout(t1); clearTimeout(t2); };
  }, []);

  return (
    <div className={'bb phase-' + phase}>
      <div className="bb-disc" aria-hidden="true">
        <AccretionDisc baseColor="#1900FF" accentColor="#A0C0FF" density={61} dotSize={127} speed={100} distance={250} tilt={14} core={7} arms={4} />
      </div>
      {introOn && <BigBangIntro onDone={() => setIntroOn(false)} />}
      <div className="bb-portals">
        {products.map(p => {
          const [x, y] = PORTAL_SPOTS[p.key];
          return (
            <button key={p.key} type="button" className={`portal${active === p.key ? ' on' : ''}${x > 75 ? ' label-left' : ''}`}
              style={{ '--c': p.color, left: x + '%', top: y + '%' }}
              onMouseEnter={() => onHover(p.key)} onMouseLeave={() => onHover(null)}
              onFocus={() => onHover(p.key)} onBlur={() => onHover(null)}
              onClick={() => onPick(p.key)} aria-label={`${p.portal} – ${p.name}`}>
              <span className="portal-orb"><MarbleSprite spriteColor={p.glow} scale={128} /></span>
              <span className="portal-label">{p.portal}</span>
            </button>
          );
        })}
      </div>
    </div>
  );
}
