// Log in / Create account (Auth v2 content, v3 galaxy look).
// - Full-screen SpaceDrift background: space slowly drifts past, clicks do nothing.
// - Curtain: the hero covers the screen until the pointer reaches the right half, then it becomes a
//   card on the left (and stays open). The card is a React Bits FlipCard (front 3D scene, back slogans).
// - All checks happen in Java: the form only sends what the user typed and shows Java's answer.
import { useEffect, useState } from 'react';
import { AnimatePresence, motion, useReducedMotion } from 'motion/react';
import SpaceDrift from '../components/SpaceDrift.jsx';
import FlipCard from '../components/FlipCard.jsx';
import Icon from '../components/Icon.jsx';
import HeroScene from './HeroScene.jsx';
import CosmicButton from '../components/CosmicButton.jsx';
import { AUTH } from '../content.js';
import './auth.css';

/** Which input should get the red border for a Java error message. */
function fieldFor(mode, msg = '') {
  const m = msg.toLowerCase();
  if (mode === 'login') {
    if (m.includes('email or student id') || m.includes('no account')) return 'login';
    if (m.includes('password')) return 'password';
    return null;
  }
  if (m.includes('valid email') || m.includes('already registered')) return 'email';
  if (m.includes('at least 6')) return 'password';
  if (m.includes('do not match')) return 'confirm';
  if (m.includes('code')) return 'code';
  return null;
}

function Field({ label, name, value, onChange, error, type = 'text', placeholder, autoComplete, mono, children }) {
  return (
    <label className={'a-field' + (error ? ' bad' : '')}>
      <span>{label}</span>
      <div className="a-input-row">
        <input name={name} type={type} value={value} placeholder={placeholder} autoComplete={autoComplete} className={mono ? 'mono-input' : ''}
          onChange={e => onChange(e.target.value)} aria-invalid={error || undefined} />
        {children}
      </div>
    </label>
  );
}

function ErrorBanner({ err }) {
  if (!err) return null;
  return (
    <motion.div className="a-error" role="alert" initial={{ opacity: 0, y: -6 }} animate={{ opacity: 1, y: 0 }}>
      <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" aria-hidden="true"><circle cx="12" cy="12" r="10" /><path d="M12 8v4" /><path d="M12 16h.01" /></svg>
      <div><span className="etype">{err.type || 'Error'}</span>{err.message}</div>
    </motion.div>
  );
}

function LoginForm({ api, onLoggedIn, go }) {
  const t = AUTH.login;
  const [login, setLogin] = useState('');
  const [password, setPassword] = useState('');
  const [err, setErr] = useState(null);
  const [busy, setBusy] = useState(false);
  const bad = err ? fieldFor('login', err.message) : null;
  const locked = !!err && /locked/i.test(err.message);
  const [demoAdmin, setDemoAdmin] = useState(false);   // Java says if this computer may use the demo Admin
  useEffect(() => { api('auth/me').then(j => setDemoAdmin(!!j.demoAdmin)).catch(() => {}); }, [api]);
  const enterAdmin = async () => {
    setBusy(true);
    try { await api('auth/demoadmin', {}); setErr(null); await onLoggedIn(); }
    catch (x) { setErr(x); }
    finally { setBusy(false); }
  };
  const submit = async e => {
    e.preventDefault(); setBusy(true);
    try { await api('auth/login', { login, password }); setErr(null); await onLoggedIn(); }
    catch (x) { setErr(x); }
    finally { setBusy(false); }
  };
  return (
    <form onSubmit={submit} noValidate>
      <div className="a-head">
        <div className="g-badge"><Icon name="spark" size={14} />{t.badge}</div>
        <h1>{t.title}</h1>
        <p>{t.sub}</p>
      </div>
      <div className="a-fields">
        <Field label="Email or student ID" name="login" value={login} onChange={setLogin} placeholder="24000001" autoComplete="username" error={bad === 'login'} />
        <Field label="Password" name="password" type="password" value={password} onChange={setPassword} placeholder="••••••••••••" autoComplete="current-password" error={bad === 'password'} />
        <small className="a-help">{t.helper}</small>
      </div>
      <div className="a-actions">
        <CosmicButton type="submit" block size="lg" disabled={busy || locked}>{busy ? 'Checking…' : t.primary}<Icon name="arrow" size={17} /></CosmicButton>
        <button type="button" className="g-btn ghost block lg" onClick={() => go('#/signup')}>{t.secondary}</button>
        {demoAdmin && <button type="button" className="g-btn ghost block lg" onClick={enterAdmin} disabled={busy}>{t.demoAdmin}</button>}
        <ErrorBanner err={err} />
      </div>
    </form>
  );
}

function SignupForm({ api, onSignedUp, go }) {
  const t = AUTH.signup;
  const [f, setF] = useState({ email: '', password: '', confirm: '', code: '' });
  const set = k => v => setF(o => ({ ...o, [k]: v }));
  const [err, setErr] = useState(null);
  const [busy, setBusy] = useState(false);
  const [sent, setSent] = useState(null);      // { email, demoCode, until }
  const [now, setNow] = useState(Date.now());
  useEffect(() => { if (!sent) return undefined; const id = setInterval(() => setNow(Date.now()), 1000); return () => clearInterval(id); }, [sent]);
  const left = sent ? Math.max(0, Math.round((sent.until - now) / 1000)) : 0;
  const bad = err ? fieldFor('signup', err.message) : null;

  const send = async () => {
    setBusy(true);
    try { const j = await api('auth/sendcode', { email: f.email, password: f.password, confirm: f.confirm }); setSent({ email: f.email, demoCode: j.demoCode, until: Date.now() + 300000 }); setErr(null); }
    catch (x) { setErr(x); }
    finally { setBusy(false); }
  };
  const verify = async e => {
    e.preventDefault(); setBusy(true);
    try { await api('auth/verify', { ...f, code: f.code.replace(/\s+/g, '') }); setErr(null); await onSignedUp(); }
    catch (x) { setErr(x); }
    finally { setBusy(false); }
  };
  return (
    <form onSubmit={verify} noValidate>
      <div className="a-head">
        <div className="g-badge"><Icon name="spark" size={14} />{t.badge}</div>
        <h1>{t.title}</h1>
        <p>{t.sub}</p>
      </div>
      <div className="a-fields">
        <Field label="Email" name="email" type="email" value={f.email} onChange={set('email')} placeholder="ali.tan@siswa.um.edu.my" autoComplete="email" error={bad === 'email'} />
        <Field label="Password (min 6)" name="password" type="password" value={f.password} onChange={set('password')} placeholder="••••••••••••" autoComplete="new-password" error={bad === 'password'} />
        <Field label="Confirm password" name="confirm" type="password" value={f.confirm} onChange={set('confirm')} placeholder="••••••••••••" autoComplete="new-password" error={bad === 'confirm'} />
        <Field label="Email verification code" name="code" value={f.code} onChange={set('code')} placeholder="3 8 6 1 0 2" autoComplete="one-time-code" mono error={bad === 'code'}>
          <button type="button" className="g-btn ghost send" onClick={send} disabled={busy}>{sent ? 'Resend code' : 'Send code'}</button>
        </Field>
        <AnimatePresence>
          {sent && (
            <motion.div className="a-info" initial={{ opacity: 0, height: 0 }} animate={{ opacity: 1, height: 'auto' }} exit={{ opacity: 0, height: 0 }}>
              <div>We sent a 6-digit code to <b>{sent.email}</b>. {left > 0 ? <>Code expires in {Math.floor(left / 60)}:{String(left % 60).padStart(2, '0')}.</> : 'The code has expired – request a new one.'}</div>
              <div className="mono small">DEMO CODE: {sent.demoCode}</div>
            </motion.div>
          )}
        </AnimatePresence>
        <small className="a-help">{t.helper}</small>
      </div>
      <div className="a-actions">
        <CosmicButton type="submit" block size="lg" disabled={busy}>{busy ? 'Checking…' : t.primary}<Icon name="arrow" size={17} /></CosmicButton>
        <button type="button" className="g-btn ghost block lg" onClick={() => go('#/login')}>{t.secondary}</button>
        <ErrorBanner err={err} />
      </div>
    </form>
  );
}

/** Width of the trigger zone at the right edge: 10 % of the screen, between 90 and 160 px. */
const edgeZone = () => Math.max(90, Math.min(160, Math.round(window.innerWidth * 0.1)));

/** Size of the window (the card size is worked out from it). */
function useWindowSize() {
  const read = () => ({ vw: window.innerWidth, vh: window.innerHeight });
  const [s, setS] = useState(read);
  useEffect(() => {
    const on = () => setS(read());
    window.addEventListener('resize', on);
    return () => window.removeEventListener('resize', on);
  }, []);
  return s;
}

/** One slow-out curve for everything that moves when the curtain opens. */
const EASE = [0.22, 1, 0.36, 1];

export default function Auth({ mode = 'login', api, onLoggedIn, onSignedUp, go }) {
  const reduce = useReducedMotion();
  const [open, setOpen] = useState(!!reduce);
  const [settled, setSettled] = useState(!!reduce);   // true when the card has finished shrinking
  const { vw, vh } = useWindowSize();

  // open the curtain: pointer reaches the thin zone at the RIGHT EDGE (not half the screen, so the
  // user does not open it by accident and can watch the card shrink), any key, or a tap in that zone
  useEffect(() => {
    if (open) return undefined;
    const move = e => { if (e.clientX > window.innerWidth - edgeZone()) setOpen(true); };
    const key = () => setOpen(true);
    window.addEventListener('pointermove', move);
    window.addEventListener('pointerdown', move);
    window.addEventListener('keydown', key);
    return () => { window.removeEventListener('pointermove', move); window.removeEventListener('pointerdown', move); window.removeEventListener('keydown', key); };
  }, [open]);

  const phone = vw <= 860;
  const cardW = phone ? vw - 40 : Math.min(620, Math.round(vw * 0.44));
  const cardH = phone ? Math.round(vh * 0.4) - 60 : vh - 152, gap = phone ? 20 : 40;
  // the 3D picture keeps its size and is only scaled, so nothing is redrawn at a new size while it moves
  const sceneScale = open && !phone ? Math.min(1, cardW / (vh * 1.12), cardH / (vh * 1.08)) : 1;
  const heroTarget = open
    ? { left: gap, top: gap, width: cardW, height: cardH, borderRadius: 28 }
    : { left: 0, top: 0, width: vw, height: vh, borderRadius: 0 };

  return (
    <div className={'auth' + (open ? ' is-open' : '')}>
      <div className="auth-bg" aria-hidden="true">
        <SpaceDrift />
      </div>

      <main className="auth-form-side">
        <motion.div className="auth-panel glass" initial={false} animate={open ? { opacity: 1, x: 0, scale: 1 } : { opacity: 0, x: 140, scale: 0.94 }}
          transition={reduce ? { duration: 0 } : { opacity: { duration: 0.45, delay: 0.4 }, default: { type: 'spring', stiffness: 120, damping: 17, delay: 0.4 } }}>
          <AnimatePresence mode="wait" initial={false}>
            <motion.div key={mode} initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -10 }} transition={{ duration: 0.2 }}>
              {mode === 'signup'
                ? <SignupForm api={api} onSignedUp={onSignedUp} go={go} />
                : <LoginForm api={api} onLoggedIn={onLoggedIn} go={go} />}
            </motion.div>
          </AnimatePresence>
        </motion.div>
      </main>

      <motion.div className="auth-hero" style={{ '--scene-scale': sceneScale, '--scene-w': phone ? cardW + 'px' : '100vw', '--scene-h': phone ? cardH + 'px' : '130vh' }} onAnimationComplete={() => { if (open) setSettled(true); }} initial={false} animate={heroTarget}
        transition={reduce ? { duration: 0 } : { duration: settled ? 0.2 : 1.05, ease: EASE }}>
        <FlipCard width={cardW} height={cardH} radius={28} axis="y" flipOnClick={settled} draggable={settled} tilt={settled} tiltMax={12}
          glare={settled} glareOpacity={0.22} hoverScale={settled ? 1.03 : 1} background="#24243E" color="#FFFFFF" shadow={open}
          shadowColor="#000000" shadowOpacity={0.5} ariaLabel="Campusly card – flip to read our slogan"
          front={
            <div className="hero-front">
              <HeroScene />
              <div className="wordmark">campusly</div>
              <div className="hero-hint mono" aria-hidden={open}>MOVE TO THE EDGE TO BEGIN →</div>
            </div>}
          back={
            <div className="hero-back">
              <div className="wordmark">campusly</div>
              <h2>{AUTH.slogans[0]}</h2>
              <p>{AUTH.slogans[1]}</p>
              <span className="mono small">{AUTH.slogans[2]}</span>
            </div>}
        />
      </motion.div>

      <div className="edge-zone" style={{ width: edgeZone() }} aria-hidden="true" />
      <button type="button" className="back-pill" onClick={() => go('#/welcome')}><Icon name="back" size={16} />{AUTH.back}</button>
    </div>
  );
}
