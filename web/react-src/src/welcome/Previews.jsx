// Small "screen preview" cards for each product page (content from the Figma previews).
import Icon from '../components/Icon.jsx';

const Chip = ({ children, c }) => <span className="chip" style={c ? { '--c': c } : undefined}>{children}</span>;

function Teammate({ p }) {
  return (<>
    <div className="pv-row"><div><b className="pv-title">LoopLab</b><div className="pv-muted">UM Hackathon 2026 · 10 Dec</div></div><Chip c="#4ade80">OPEN</Chip></div>
    <div className="pv-chips">{['Java', 'UI/UX', 'Python', 'Pitching'].map(s => <Chip key={s}>{s}</Chip>)}</div>
    <div className="pv-row left"><div className="avatars">{[['MT', '#8486FF'], ['AT', '#F472B6'], ['AK', '#34D399']].map(([a, c]) => <span key={a} style={{ background: c }}>{a}</span>)}</div><span className="pv-muted">3 / 4 members</span></div>
    <div className="pv-fit"><div className="ring" style={{ '--p': 86, '--c': p.color }}><span>86%</span></div><div><b>Great fit for you</b><div className="pv-muted">You have Java + UI/UX and you are free on Tue &amp; Thu evenings.</div></div></div>
    <div className="pv-btn" style={{ background: p.glow }}>Request to join</div>
  </>);
}
function Lost({ p }) {
  return (<>
    <div className="pv-photo" style={{ '--c': p.color }}><span className="pv-tag">FOUND</span><svg width="70" height="70" viewBox="0 0 24 24" fill="none" stroke={p.color} strokeWidth="1.4"><path d="M8 2h8M9 2v3l-2 3v12a2 2 0 0 0 2 2h6a2 2 0 0 0 2-2V8l-2-3V2" /></svg></div>
    <div className="pv-row"><b className="pv-title">Blue water bottle</b><Chip c="#4ade80">OPEN</Chip></div>
    <div className="pv-meta"><span>Place: FSKTM Block B, lecture hall 2</span><span>Date found: 24 Nov 2026</span><span>Category: Bottles &amp; containers</span></div>
    <div className="pv-row"><div className="pv-btn grow" style={{ background: p.glow }}>Contact poster</div><div className="pv-btn ghost">This is mine</div></div>
  </>);
}
function Market({ p }) {
  const item = (n, pr, c, d) => (<div className="pv-item"><div className="pv-photo small" style={{ '--c': p.color }}><svg width="46" height="46" viewBox="0 0 24 24" fill="none" stroke={p.color} strokeWidth="1.4" strokeLinecap="round" strokeLinejoin="round"><path d={d} /></svg></div><b>{n}</b><div className="pv-row left"><b style={{ color: p.color }}>{pr}</b><Chip>{c}</Chip></div></div>);
  return (<>
    <div className="pv-grid">{item('Desk lamp', 'RM 15', 'Good', 'M8 2h8l2 8H6z M12 10v10 M8 22h8')}{item('Textbook set', 'RM 40', 'Like new', 'M2 4h7a3 3 0 0 1 3 3v14a2 2 0 0 0-2-2H2z M22 4h-7a3 3 0 0 0-3 3v14a2 2 0 0 1 2-2h8z')}</div>
    <div className="pv-note">Pickup: KK12 lobby · weekdays after 6 pm</div>
    <div className="pv-btn" style={{ background: p.glow }}>Contact seller</div>
  </>);
}
function Spectrum({ p }) {
  const course = (code, name, pct, warn) => (<div className="pv-course"><div className="pv-row"><span><b>{code}</b> {name}</span><b style={{ color: warn ? '#f87171' : '#4ade80' }}>{pct}%</b></div><div className="bar"><i style={{ width: pct + '%', background: warn ? '#f87171' : p.color }} /></div>{warn && <span className="warn">Below 80% – attend the next classes</span>}</div>);
  return (<>
    <b className="pv-title">This semester</b>
    {course('WIX1002', 'Fundamentals of Programming', 92)}{course('WIA1002', 'Data Structures', 76, true)}{course('GIG1001', 'Islamic & Asian Civilisations', 88)}
    <div className="pv-note"><b style={{ color: p.color }}>Next deadlines</b><span>WIX1002 · Hackathon report – in 3 days</span><span>WIA1002 · Lab 6 – in 5 days</span></div>
  </>);
}
function Resume({ p }) {
  const sec = (t, items) => (<div className="pv-sec"><span style={{ color: p.color }}>{t}</span>{items.map(i => <div key={i}>• {i}</div>)}</div>);
  return (<>
    <div><b className="pv-title big">Ali Tan</b><div className="pv-muted">UI/UX Intern · ali@siswa.um.edu.my</div></div>
    <div className="rule" style={{ background: p.color }} />
    {sec('EDUCATION', ['BSc Computer Science, Universiti Malaya (2024 – now)'])}
    {sec('PROJECTS', ['Built Campusly, a student service hub in Java', 'Designed 60+ screens in Figma for the UM Hackathon'])}
    {sec('SKILLS', ['Java · Figma · Python · Teamwork'])}
    <div className="pv-row"><div className="pv-btn grow" style={{ background: p.glow }}>Save résumé</div><div className="pv-btn ghost">Professional ▾</div></div>
  </>);
}
function Assistant({ p }) {
  return (<>
    <div className="pv-row left"><span className="ai-dot" style={{ background: p.glow }}><Icon name="spark" size={16} color="#fff" /></span><div><b>Campus AI</b><div className="pv-muted">Answers from Campusly + UM data</div></div></div>
    <div className="msg me">When is UM Hackathon 2026? Any team still needs a designer?</div>
    <div className="msg ai">UM Hackathon 2026 is on 10 Dec. LoopLab is looking for UI/UX – you are an 86% fit. Want to send a request?</div>
    <div className="msg me">Yes please!</div>
    <div className="pv-input"><span>Ask about teams, items, deadlines or UM…</span><b style={{ background: p.glow }}>Send</b></div>
  </>);
}

const MAP = { teammate: Teammate, lost: Lost, market: Market, spectrum: Spectrum, resume: Resume, assistant: Assistant };
export default function Preview({ p }) {
  const C = MAP[p.key];
  return <div className="preview" style={{ '--c': p.color }} aria-label={`${p.name} preview`}><C p={p} /></div>;
}
