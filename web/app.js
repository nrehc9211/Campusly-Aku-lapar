/*
 * Campusly frontend (plain JavaScript, no libraries).
 * The page never decides rules or stores data itself: every action is sent to the
 * Java backend with fetch("/api/<group>/<action>") and the JSON answer is shown.
 * If Java throws one of our custom exceptions, the answer is {ok:false,type,error}
 * and the page shows the exception name and message in a red box.
 * Public pages (Welcome, Log in, Create account) are React pages from dist/campusly-react.js
 * (sources in web/react-src); everything after log in is this file + galaxy.js (galaxy hub theme).
 */
'use strict';

/* ================= helpers ================= */
const $ = (s, el = document) => el.querySelector(s);
const $$ = (s, el = document) => Array.from(el.querySelectorAll(s));
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const DAYS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
let ME = null;            // the logged-in user (from Java)
let AI_ON = false;        // can this user use the AI (own key or config.txt)?
let AI_LAST4 = '';        // last 4 characters of the user's own key (Java never sends the rest)
let pageSearch = null;    // function the top search box calls on the current page

async function api(path, data) {
  const opt = data ? { method: 'POST', headers: { 'Content-Type': 'application/x-www-form-urlencoded' }, body: new URLSearchParams(data) } : {};
  let res;
  try { res = await fetch('/api/' + path, opt); } catch (e) { throw Object.assign(new Error('Cannot reach the Java server. Is it still running?'), { type: 'ConnectionError' }); }
  const j = await res.json();
  if (!j.ok) {
    const err = new Error(j.error); err.type = j.type;
    if (j.type === 'UnauthorizedException' && j.error === 'Please log in first.') { ME = null; location.hash = '#/login'; }
    throw err;
  }
  return j;
}
function errorHtml(e) { return `<div class="error"><span class="etype">${esc(e.type || 'Error')}</span>${esc(e.message)}</div>`; }
function showError(e, box) { if (box) box.innerHTML = errorHtml(e); else toast(`${e.type ? e.type + ': ' : ''}${e.message}`, true); }
function toast(msg, bad) {
  let wrap = $('.toast-wrap');
  if (!wrap) { wrap = document.createElement('div'); wrap.className = 'toast-wrap'; $('#toast-root').appendChild(wrap); }
  const t = document.createElement('div'); t.className = 'toast' + (bad ? ' bad' : ''); t.textContent = msg; wrap.appendChild(t);
  setTimeout(() => t.remove(), bad ? 6000 : 3500);
}
function formObj(form) { const o = {}; new FormData(form).forEach((v, k) => { if (typeof v === 'string') o[k] = v; }); return o; }
function fmtDate(iso) { if (!iso) return ''; const d = new Date(iso + 'T00:00:00'); return d.toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' }); }
function addDays(iso, n) {   // date maths in UTC so GMT+8 does not shift the day
  const [y, m, d] = iso.split('-').map(Number);
  return new Date(Date.UTC(y, m - 1, d + n)).toISOString().slice(0, 10);
}
function todayIso() { const d = new Date(); return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10); }
function tags(list, cls = '') { return (list || []).map(s => `<span class="tag ${cls}">${esc(s)}</span>`).join(''); }
function badge(s, label) { return `<span class="badge ${esc(s)}">${esc(label || s)}</span>`; }
function money(n) { return 'RM ' + Number(n).toFixed(2).replace(/\.00$/, ''); }
function dueChip(a) {
  if (a.done) return badge('CLOSED', 'Done');
  if (a.daysLeft < 0) return `<span class="badge" style="background:var(--red-bg);color:var(--red)">Overdue by ${-a.daysLeft} day${a.daysLeft === -1 ? '' : 's'}</span>`;
  if (a.daysLeft === 0) return `<span class="badge LOST">Due today</span>`;
  return badge('OPEN', `${a.daysLeft} day${a.daysLeft === 1 ? '' : 's'} left`);
}
function photoBox(post, label) {
  return `<div class="photo">${post.photo ? `<img src="/uploads/${encodeURIComponent(post.photo)}" alt="${esc(post.title)}">` : esc(label || post.category || 'No photo')}</div>`;
}
function readPhoto(input) {   // turns the chosen file into a data URL; Java checks type and size
  return new Promise((resolve, reject) => {
    const f = input.files && input.files[0];
    if (!f) return resolve('');
    const r = new FileReader(); r.onload = () => resolve(r.result); r.onerror = () => reject(new Error('Could not read the photo.')); r.readAsDataURL(f);
  });
}

/* ================= icons (simple inline SVG) ================= */
const I = {
  dash: '<path d="M4 4h7v7H4zM13 4h7v7h-7zM4 13h7v7H4zM13 13h7v7h-7z"/>',
  team: '<circle cx="9" cy="8" r="3.5"/><path d="M2.5 20c.6-3.6 3.3-5.5 6.5-5.5s5.9 1.9 6.5 5.5"/><circle cx="17" cy="9" r="2.6"/><path d="M16.5 14.6c2.6.2 4.4 1.9 5 5"/>',
  lost: '<circle cx="11" cy="11" r="6.5"/><path d="m16 16 4.5 4.5"/>',
  market: '<path d="M5 8h14l-1.2 12H6.2z"/><path d="M9 8a3 3 0 0 1 6 0"/>',
  spectrum: '<path d="M6 3h9l4 4v14H6z"/><path d="M9 11h7M9 15h7"/>',
  cal: '<rect x="4" y="5" width="16" height="15" rx="2"/><path d="M4 10h16M9 3v4M15 3v4"/>',
  resume: '<path d="M6 3h9l4 4v14H6z"/><path d="M9 13h6M9 17h4"/>',
  spark: '<path d="M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8z"/>',
  bell: '<path d="M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9"/><path d="M10.3 21a1.94 1.94 0 0 0 3.4 0"/>',
  user: '<circle cx="12" cy="8" r="4"/><path d="M4 21c1-4 4-6 8-6s7 2 8 6"/>',
  search: '<circle cx="11" cy="11" r="6.5"/><path d="m16 16 4.5 4.5"/>',
  sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M2 12h2M20 12h2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/>',
  moon: '<path d="M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z"/>',
  shield: '<path d="M12 3l7 3v6c0 4-3 7.5-7 9-4-1.5-7-5-7-9V6z"/>',
  list: '<path d="M8 6h12M8 12h12M8 18h12M4 6h.01M4 12h.01M4 18h.01"/>',
  book: '<path d="M5 4h10a4 4 0 0 1 4 4v12H9a4 4 0 0 1-4-4z"/>',
  flag: '<path d="M5 21V4h11l-2 4 2 4H5"/>',
  doc: '<path d="M6 3h9l4 4v14H6z"/>',
  log: '<path d="M4 6h16M4 12h10M4 18h7"/>',
  compass: '<circle cx="12" cy="12" r="9"/><path d="m15.5 8.5-2 5-5 2 2-5z"/>',
  eye: '<path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/>',
  hand: '<path d="M8 13V5.5a1.5 1.5 0 0 1 3 0V11m0-1V4a1.5 1.5 0 0 1 3 0v7m0-5.5a1.5 1.5 0 0 1 3 0V13m0-4.5a1.5 1.5 0 0 1 3 0V15c0 4-3 7-7 7h-1.5c-2.5 0-4-1-5.5-3L4 15.5a1.6 1.6 0 0 1 2.5-2L8 15"/>',
  radio: '<circle cx="12" cy="12" r="2"/><path d="M16.2 7.8a6 6 0 0 1 0 8.4M7.8 16.2a6 6 0 0 1 0-8.4M19 5a10 10 0 0 1 0 14M5 19A10 10 0 0 1 5 5"/>',
  up: '<path d="M7 17 17 7M8 7h9v9"/>',
  x: '<path d="M18 6 6 18M6 6l12 12"/>'
};
const icon = k => `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">${I[k] || ''}</svg>`;

/* ================= sectors (accent colour + label for each page) ================= */
document.documentElement.setAttribute('data-theme', 'dark');   // the galaxy theme is dark only
const HUB = { navKey: 'dashboard', code: 'SECTOR-00 // THE GALAXY HUB', label: 'SECTOR-00: THE GALAXY HUB', accent: '#00F0FF' };
const destByKey = k => DESTINATIONS.find(d => d.navKey === k);
function sectorFor(navKey) {
  const d = destByKey(navKey);
  if (d) return { code: d.code, label: `${d.n === 'NAV' ? 'NAV' : 'SECTOR-' + d.n}: ${d.name.toUpperCase()}`, accent: d.accent };
  if (navKey === 'profile') return { code: 'PILOT LOG // PROFILE & SETTINGS', label: 'PILOT PROFILE', accent: '#00F0FF' };
  if (navKey && navKey.startsWith('admin')) return { code: 'COMMAND DECK // ADMIN', label: 'COMMAND DECK', accent: '#E0AAFF' };
  return HUB;
}
let SECTOR = HUB;
function setSector(navKey) {
  SECTOR = sectorFor(navKey);
  document.body.style.setProperty('--accent', SECTOR.accent);
  Galaxy.setAccent(SECTOR.accent);
}

/* ================= overlays ================= */
function modal(html, onMount) {
  const root = $('#overlay-root');
  const back = document.createElement('div'); back.className = 'backdrop';
  back.innerHTML = `<div class="modal" role="dialog">${html}</div>`;
  root.appendChild(back);
  const close = () => back.remove();
  back.addEventListener('mousedown', e => { if (e.target === back) close(); });
  $$('[data-close]', back).forEach(b => b.addEventListener('click', close));
  if (onMount) onMount(back.firstElementChild, close);
  return close;
}
function confirmBox(title, text, okLabel = 'Confirm', danger = false) {
  return new Promise(resolve => {
    modal(`<h2>${esc(title)}</h2><p class="muted">${esc(text)}</p>
      <div class="actions"><button class="btn" data-close>Cancel</button><button class="btn ${danger ? 'danger' : 'primary'}" id="ok">${esc(okLabel)}</button></div>`,
      (m, close) => { $('#ok', m).onclick = () => { close(); resolve(true); }; $$('[data-close]', m).forEach(b => b.addEventListener('click', () => resolve(false))); });
  });
}

/* ================= routing ================= */
const studentNav = [
  ['dashboard', 'Dashboard', 'dash'], ['teams', 'Teammate finder', 'team'], ['lost', 'Lost & found', 'lost'],
  ['market', 'Secondhand market', 'market'], ['spectrum', 'Spectrum courses', 'spectrum'], ['calendar', 'Calendar', 'cal'],
  ['resume', 'Résumé builder', 'resume'], ['assistant', 'Campus assistant', 'spark']
];
const adminNav = [
  ['admin/overview', 'Overview', 'dash'], ['admin/posts', 'Posts', 'list'], ['admin/users', 'Users', 'user'],
  ['admin/faq', 'Campus FAQ', 'book'], ['admin/tickets', 'Tickets', 'flag'], ['admin/competitions', 'Competitions', 'flag'], ['admin/report', 'Report', 'doc'], ['admin/ailog', 'AI log', 'log']
];

async function loadMe() {
  const j = await api('auth/me');
  ME = j.loggedIn ? j.user : null;
  AI_ON = !!j.aiConfigured; AI_LAST4 = j.aiKeyLast4 || '';
}

async function route() {
  const hash = location.hash.replace(/^#\/?/, '') || '';
  const parts = hash.split('/');
  $$('.panel, .panel-back, .backdrop, .user-menu').forEach(x => x.remove());   // close overlays when the page changes
  dropPlanets();
  Galaxy.detach(); Galaxy.setMode('ambient'); Galaxy.setPov('3rd'); setSector(null);
  if (ME === null) { try { await loadMe(); } catch (e) { /* server down: shown by api() */ } }
  const publicPages = { '': pageWelcome, welcome: pageWelcome, login: pageLogin, signup: pageSignup };
  if (!ME) {
    dropHubDisc(); dropFab();
    (publicPages[parts[0]] || pageLogin)(parts[1]);
    return;
  }
  unmountReact();   // leaving the public React pages
  ensureHubDisc(); // the galaxy on every logged-in page
  ensureAppBg();    // drifting space behind every logged-in page
  if (publicPages[parts[0]] !== undefined) { location.hash = ME.role === 'ADMIN' ? '#/admin/overview' : '#/dashboard'; return; }
  pageSearch = null;
  if (ME.role === 'ADMIN') {
    const page = { overview: adminOverview, posts: adminPosts, users: adminUsers, faq: adminFaq, tickets: adminTickets, competitions: adminCompetitions, report: adminReport, ailog: adminAiLog }[parts[1]];
    if (parts[0] !== 'admin' || !page) { location.hash = '#/admin/overview'; return; }
    setSector('admin'); shell('admin/' + parts[1]); await page();
    return;
  }
  const pages = {
    dashboard: pageDashboard, teams: parts[1] === 'host' ? pageHostTeam : pageTeams, team: () => pageTeam(parts[1]),
    lost: parts[1] === 'report' ? pageReportItem : parts[1] ? () => pageLostItem(parts[1]) : pageLost,
    market: parts[1] === 'sell' ? pageSell : parts[1] ? () => pageMarketItem(parts[1]) : pageMarket,
    spectrum: pageSpectrum, planner: pagePlanner, calendar: () => pageCalendar(parts[1]), resume: pageResume,
    assistant: pageAssistant, profile: pageProfile
  };
  if (parts[0] !== 'profile') HOST_NEXT = false;
  const fn = pages[parts[0]];
  if (!fn) { location.hash = '#/dashboard'; return; }
  const navKey = { team: 'teams', planner: 'spectrum', profile: 'profile' }[parts[0]] || parts[0];
  setSector(navKey); shell(navKey);
  try { await fn(); } catch (e) { $('#main').innerHTML = errorHtml(e); }
}
/* ---------- page changes: fade out, change the page, fade in ---------- */
let navSeq = 0, lastPart = null;
const REDUCED = matchMedia('(prefers-reduced-motion: reduce)').matches;
/** Plays one fade and always ends (a hidden tab must never leave the page invisible). */
function fade(els, frames, ms) {
  if (REDUCED || $('.bh-cover')) return Promise.resolve();   // behind the black hole nobody sees a fade
  const anims = els.filter(Boolean).map(el => el.animate(frames, { duration: ms, easing: 'cubic-bezier(.3,.7,.2,1)', fill: 'both' }));
  return new Promise(done => setTimeout(() => done(() => anims.forEach(a => a.cancel())), ms));
}
async function navigate() {
  const part = location.hash.replace(/^#\/?/, '').split('/')[0] || 'welcome', from = lastPart, seq = ++navSeq;
  lastPart = part;
  if (part === 'welcome' && from === 'welcome') { route(); return; }   // sections of the Welcome page scroll instead
  const pub = !$('#main'), hub = from === 'dashboard' && !pub;
  const undo = await fade(pub ? [$('#app')] : [$('#main'), hub ? $('#sky') : null],
    pub ? [{ opacity: 1 }, { opacity: 0 }] : hub ? [{ opacity: 1, transform: 'scale(1)' }, { opacity: 0, transform: 'scale(1.14)' }] : [{ opacity: 1, transform: 'none' }, { opacity: 0, transform: 'translateY(-14px)' }], hub ? 380 : 240);
  if (seq !== navSeq) { if (undo) undo(); return; }
  scrollTo(0, 0);
  const work = route();                                   // builds the new page
  await Promise.race([work, new Promise(r => setTimeout(r, 900))]);   // slow data: show the page anyway
  if (undo) undo();
  if (seq !== navSeq) return;
  const m = $('#main');
  const undo2 = await fade(m ? [m, part === 'dashboard' ? $('#sky') : null] : [$('#app')],
    m ? [{ opacity: 0, transform: part === 'dashboard' ? 'scale(.95)' : 'translateY(22px)' }, { opacity: 1, transform: 'none' }] : [{ opacity: 0 }, { opacity: 1 }], 420);
  if (undo2) undo2();
}
window.addEventListener('hashchange', navigate);

/* ================= shell (top bar + tether rail) ================= */
let POV = '3rd';   // hub camera: '3rd' overview or '1st' person hand
function dockHtml(active, admin) {
  if (admin) {
    return `<a class="lbl on" href="#/admin/overview">${icon('compass')}<span>COMMAND DECK</span></a>` +
      adminNav.map(([k, label]) => `<a class="item ${active === k ? 'on' : ''}" href="#/${k}" style="--c:#E0AAFF"><i></i>${label}</a>`).join('');
  }
  return `<a class="lbl ${active === 'dashboard' ? 'on' : ''}" href="#/dashboard" title="Back to the galaxy hub">${icon('compass')}<span>${active === 'dashboard' ? 'TETHER RAIL' : 'GALAXY HUB'}</span></a>` +
    DESTINATIONS.map(d => `<a class="item ${active === d.navKey ? 'on' : ''}" href="${d.route}" data-id="${d.id}" style="--c:${d.accent}"><i></i>${d.name}</a>`).join('');
}
function shell(active) {
  const admin = ME.role === 'ADMIN';
  const hub = active === 'dashboard';
  $('#app').innerHTML = `
  <header class="topbar">
    <a class="brand" href="${admin ? '#/admin/overview' : '#/dashboard'}"><span class="dot"></span><b>campusly</b><span class="sector">// ${esc(SECTOR.label)}</span></a>
    <div class="grow"></div>
    <button class="key-btn" id="key-btn"></button>
    ${hub ? `<div class="pov" role="group" aria-label="Camera">
        <button data-pov="3rd" class="${POV === '3rd' ? 'on' : ''}">${icon('eye')}<span>3rd-person overview</span></button>
        <button data-pov="1st" class="${POV === '1st' ? 'on first' : ''}">${icon('hand')}<span>1st-person POV hand</span></button></div>`
      : `<label class="search">${icon('search')}<input id="top-search" placeholder="SEARCH THIS PAGE…" aria-label="Search this page"></label>`}
    ${!admin && !ME.profileComplete ? `<a class="profile-pill" href="#/profile" title="Complete your profile to host or join a team"><i></i>Complete profile ${ME.profilePercent}%</a>` : ''}
    <button class="user-btn" id="user-btn">${icon('user')}<span class="nm"><b>${esc(ME.displayName)}</b>${admin ? ' · Admin' : ''}</span> ⌄</button>
  </header>
  <main class="main ${hub ? 'hub-main' : ''}" id="main"><div class="empty">LOADING…</div></main>
  <nav class="dock hub-ui-dock" id="dock" aria-label="Portals">${dockHtml(active, admin)}</nav>
`;
  drawKeyBtn(); $('#key-btn').onclick = keyForm;
  if (admin || active === 'assistant') dropFab(); else ensureFab();
  $('#user-btn').onclick = userMenu;
  const s = $('#top-search');
  if (s) s.addEventListener('keydown', e => { if (e.key === 'Enter') { if (pageSearch) pageSearch(s.value); else toast('This page has no search.'); } });
  $$('.pov button').forEach(b => b.onclick = () => { POV = b.dataset.pov; Galaxy.setPov(POV); $$('.pov button').forEach(x => x.classList.toggle('on', x === b)); $$('.pov button').forEach(x => x.classList.toggle('first', x === b && POV === '1st')); renderHud(); });
}
/* ---------- AI key (each user enters their own; Java saves and uses it) ---------- */
function drawKeyBtn() {
  const b = $('#key-btn'); if (!b) return;
  b.classList.toggle('on', AI_ON);
  b.innerHTML = `<i></i><span>${AI_LAST4 ? 'AI key ••••' + esc(AI_LAST4) : AI_ON ? 'AI connected' : 'Enter API key'}</span>`;
  b.title = AI_LAST4 ? 'Change or remove your ILMU API key' : 'Enter your ILMU API key to use the AI';
}
function keyForm() {
  modal(`<h2>Connect your AI</h2><p class="muted">Paste your own ILMU API key to use every AI feature. You can create one at <a href="https://console.ilmu.ai" target="_blank" rel="noopener">console.ilmu.ai</a>.</p>
    <dl class="key-info"><dt>Base URL</dt><dd>https://api.ilmu.ai/v1</dd><dt>Model</dt><dd>GLM 5.3 (ilmu-glm-5.3-flash)</dd>${AI_LAST4 ? `<dt>Saved key</dt><dd>••••${esc(AI_LAST4)}</dd>` : ''}</dl>
    <form id="keyf"><div class="field"><label for="keyi">API key</label><input id="keyi" name="key" type="password" autocomplete="off" spellcheck="false" placeholder="sk-…"></div><div id="merr"></div>
    <p class="small muted">The key is sent only to the Java server on this computer, saved in config.txt and used to contact ILMU. It is never shown again.</p>
    <div class="actions">${AI_LAST4 ? '<button type="button" class="btn danger" id="keyrm">Remove key</button>' : ''}<button type="button" class="btn" data-close>Cancel</button><button class="btn primary" id="keyok">Test and save</button></div></form>`, (m, close) => {
    $('#keyi', m).focus();
    const done = msg => { close(); drawKeyBtn(); toast(msg); if (/^#\/(assistant|dashboard)/.test(location.hash)) route(); };
    $('#keyf', m).onsubmit = async e => {
      e.preventDefault(); const ok = $('#keyok', m); ok.disabled = true; ok.textContent = 'Testing…';
      try { const r = await api('auth/savekey', formObj(e.target)); AI_ON = true; AI_LAST4 = r.last4; done(r.warning ? 'Key saved, but it could not be tested: ' + r.warning : 'AI connected.'); }
      catch (err) { showError(err, $('#merr', m)); ok.disabled = false; ok.textContent = 'Test and save'; }
    };
    if ($('#keyrm', m)) $('#keyrm', m).onclick = async () => { try { const r = await api('auth/removekey', {}); AI_ON = r.aiConfigured; AI_LAST4 = ''; done('API key removed.'); } catch (err) { showError(err, $('#merr', m)); } };
  });
}

/* ---------- the little planet at the bottom right (opens the AI chat; kept while pages change) ---------- */
let FAB = null;
let PAGE_SPRITES = [];   // planets of the page on screen
/** Draws living planets into the elements (data-color = colour). They are removed when the page changes. */
async function addPlanets(els) {
  let mod; try { mod = await import('./dist/hub-disc.js?t=' + RX_TS); } catch (e) { return; }   // the CSS planet stays
  els.forEach(el => { if (el.isConnected) PAGE_SPRITES.push(mod.mountPlanet(el, el.dataset.color)); });
}
function dropPlanets() { PAGE_SPRITES.forEach(s => s.unmount()); PAGE_SPRITES = []; }
async function ensureFab() {
  if (FAB) return;
  const b = document.createElement('button'); b.className = 'fab'; b.id = 'fab'; b.title = 'Ask Campus AI'; b.setAttribute('aria-label', 'Ask Campus AI');
  b.innerHTML = '<span class="fab-body"><span class="fab-planet"></span><span class="fab-stars"><i>✦</i><i>✦</i><i>✦</i></span><span class="fab-say">Whoa… so dizzy!</span></span>';
  b.onclick = () => { if (b.dataset.dragged) { delete b.dataset.dragged; return; } toggleChatPopup(); };   // the end of a drag is not a click
  $('#fab-root').appendChild(b);
  const me = FAB = { el: b, sprite: null, fx: { dizzy: 0 } };
  fabPlay(b, me.fx);
  try { const mod = await import('./dist/hub-disc.js?t=' + RX_TS); if (FAB === me) me.sprite = mod.mountPlanet($('.fab-planet', b), null, me.fx); } catch (e) { /* the CSS planet stays */ }
}
/**
 * Play with the little planet: drag it and it springs back to its corner when let go;
 * rub it fast (or shake it while dragging) and it gets dizzy for a few seconds.
 * fx.dizzy is read by the planet's eyes (dist/hub-disc.js), which then roll round.
 */
function fabPlay(b, fx) {
  const body = $('.fab-body', b), pos = { x: 0, y: 0, vx: 0, vy: 0 };
  let drag = null, rub = 0, lastT = 0, lx = 0, ly = 0, raf = 0;
  const show = () => { body.style.transform = `translate(${pos.x}px, ${pos.y}px) rotate(${Math.max(-25, Math.min(25, pos.vx * 1.2))}deg)`; };
  const dizzy = () => {
    if (b.classList.contains('dizzy')) return;
    b.classList.add('dizzy'); fx.dizzy = 1;
    setTimeout(() => { b.classList.remove('dizzy'); fx.dizzy = 0; }, 3000);
  };
  const rubbed = e => {   // fast back-and-forth movement fills up "rub"; it drains away in about a second
    const now = performance.now();
    if (lastT) rub = rub * Math.exp(-(now - lastT) / 800) + Math.hypot(e.clientX - lx, e.clientY - ly);
    lastT = now; lx = e.clientX; ly = e.clientY;
    if (rub > 750) { rub = 0; dizzy(); }
  };
  const springBack = () => {   // a bouncy spring pulls it home
    cancelAnimationFrame(raf);
    const step = () => {
      if (drag) return;
      pos.vx = (pos.vx - pos.x * 0.12) * 0.8; pos.vy = (pos.vy - pos.y * 0.12) * 0.8;
      pos.x += pos.vx; pos.y += pos.vy; show();
      if (Math.abs(pos.x) + Math.abs(pos.y) + Math.abs(pos.vx) + Math.abs(pos.vy) > 0.3) raf = requestAnimationFrame(step);
      else { pos.x = pos.y = pos.vx = pos.vy = 0; body.style.transform = ''; }
    };
    raf = requestAnimationFrame(step);
  };
  b.addEventListener('pointerenter', () => { lastT = 0; });
  b.addEventListener('pointerdown', e => {
    if (e.button !== 0) return;
    drag = { sx: e.clientX, sy: e.clientY, ox: pos.x, oy: pos.y, moved: false };
    cancelAnimationFrame(raf); try { b.setPointerCapture(e.pointerId); } catch (err) { /* pointer already gone */ }
  });
  b.addEventListener('pointermove', e => {
    rubbed(e);
    if (!drag) return;
    const dx = e.clientX - drag.sx, dy = e.clientY - drag.sy;
    if (!drag.moved && Math.hypot(dx, dy) < 6) return;   // a small wobble is still a click
    drag.moved = true; b.classList.add('dragging');
    const nx = drag.ox + dx, ny = drag.oy + dy;
    pos.vx = nx - pos.x; pos.vy = ny - pos.y; pos.x = nx; pos.y = ny; show();
  });
  const release = () => {
    if (!drag) return;
    if (drag.moved) b.dataset.dragged = '1';
    drag = null; b.classList.remove('dragging'); springBack();
  };
  b.addEventListener('pointerup', release);
  b.addEventListener('pointercancel', release);
}
function dropFab() { if (!FAB) return; if (FAB.sprite) FAB.sprite.unmount(); FAB.el.remove(); FAB = null; }

function userMenu() {
  const old = $('.user-menu'); if (old) { old.remove(); return; }
  const m = document.createElement('div'); m.className = 'user-menu';
  m.innerHTML = `<div class="who"><b>${esc(ME.displayName)}</b><div class="small muted">${ME.role === 'ADMIN' ? 'Admin' : 'Student'} · ${esc(ME.email)}</div></div>
    ${ME.role === 'ADMIN' ? '' : `<a href="#/profile">${ME.profileComplete ? 'Profile &amp; settings' : `Complete your profile (${ME.profilePercent}%)`}</a>`}<button id="logout-btn">Log out</button>`;
  document.body.appendChild(m);
  $('#logout-btn', m).onclick = logout;
  setTimeout(() => document.addEventListener('click', function off(e) { if (!m.contains(e.target)) { m.remove(); document.removeEventListener('click', off); } }), 0);
}
async function logout() { await api('auth/logout', {}); ME = null; $$('.user-menu, .chatpop').forEach(x => x.remove()); location.hash = '#/login'; route(); }
function main() { return $('#main'); }
function head(eyebrow, title, sub, right = '') {
  return `<div class="page-head"><div><div class="eyebrow">${icon('compass')}${esc(eyebrow || SECTOR.code)}</div><h1>${esc(title)}</h1>${sub ? `<p class="muted">${esc(sub)}</p>` : ''}</div><div class="row">${right}</div></div>`;
}

/* ================= public pages (v3 galaxy, React) =================
 * Welcome, Log in and Create account are React pages bundled in dist/campusly-react.js
 * (sources in web/react-src). They still send everything to Java through api().
 */
let RX = null;          // the mounted React page { kind, render, unmount }
let RX_MOD = null;      // the loaded bundle
const RX_TS = Date.now();   // cache-buster, so a rebuilt bundle is always picked up
async function reactPage(kind, props) {
  dropAppBg();   // the public pages have their own galaxy
  document.body.classList.add('space');
  if ($('#app-css')) $('#app-css').media = 'not all';
  if (RX && RX.kind === kind) { RX.render(props); return; }   // same page type: update in place (keeps the card / galaxy)
  unmountReact();
  document.body.classList.add('space');
  const appCss = $('#app-css'); if (appCss) appCss.media = 'not all';   // the app's galaxy CSS is not used on the React pages
  $('#app').innerHTML = '<div id="react-root"></div>';
  if (!$('#rx-css')) { const l = document.createElement('link'); l.id = 'rx-css'; l.rel = 'stylesheet'; l.href = 'dist/campusly-react.css?t=' + RX_TS; document.head.appendChild(l); }
  try { RX_MOD = RX_MOD || await import('./dist/campusly-react.js?t=' + RX_TS); }
  catch (e) { $('#app').innerHTML = errorHtml({ type: 'LoadError', message: 'Could not load the page bundle (dist/campusly-react.js).' }); return; }
  RX = RX_MOD.mount($('#react-root'), kind, props);
}
let APP_BG = null;   // the starfield background of the logged-in pages
async function ensureAppBg() {
  if (APP_BG) return;
  APP_BG = 'loading';
  try { RX_MOD = RX_MOD || await import('./dist/campusly-react.js?t=' + RX_TS); }
  catch (e) { APP_BG = null; return; }   // no bundle: galaxy.js alone still draws stars
  if (APP_BG !== 'loading' || !$('#app-bg')) return;   // left the app while loading
  APP_BG = RX_MOD.mountBackground($('#app-bg'));
}
function dropAppBg() { if (APP_BG && APP_BG !== 'loading') APP_BG.unmount(); APP_BG = null; }
/* The Welcome page's galaxy behind the hub portals (dist/hub-disc.js). Without WebGL, galaxy.js draws its own spiral. */
let DISC = null;
async function ensureHubDisc() {
  if (DISC || !document.createElement('canvas').getContext('webgl')) return;
  DISC = 'loading';
  let mod;
  try { mod = await import('./dist/hub-disc.js?t=' + RX_TS); } catch (e) { DISC = null; return; }
  if (DISC !== 'loading') return;   // left the hub while loading
  DISC = mod.mountDisc($('#hub-disc'), Galaxy.view); document.body.classList.add('hub-disc-on');   // the disc turns with the hub camera
}
function dropHubDisc() { if (DISC && DISC !== 'loading') DISC.unmount(); DISC = null; document.body.classList.remove('hub-disc-on'); }
function unmountReact() {
  if (RX) { RX.unmount(); RX = null; }
  document.body.classList.remove('space');
  const rx = $('#rx-css'); if (rx) rx.remove();                      // React page CSS only while those pages are open
  const appCss = $('#app-css'); if (appCss) appCss.media = 'all';
}
const goHash = h => { location.hash = h; };
function pageWelcome(section) {
  reactPage('welcome', { section: section || '', go: goHash, toast, api });
}
async function afterLogin() { await loadMe(); location.hash = ME.role === 'ADMIN' ? '#/admin/overview' : '#/dashboard'; }
async function afterSignup() { await loadMe(); toast('Account created! Complete your profile any time from the top right.'); location.hash = '#/dashboard'; }
function pageLogin() { reactPage('auth', { mode: 'login', api, onLoggedIn: afterLogin, onSignedUp: afterSignup, go: goHash }); }
function pageSignup() { reactPage('auth', { mode: 'signup', api, onLoggedIn: afterLogin, onSignedUp: afterSignup, go: goHash }); }

/* ================= galaxy hub (the dashboard) ================= */
function renderHud() {
  const box = $('#hud'); if (!box) return;
  const a = Galaxy.byId(Galaxy.activeId());
  if (!a) { box.innerHTML = ''; return; }
  box.innerHTML = `<div class="hud" style="--c:${a.accent}">
    <div class="code"><span>${esc(a.code)}</span></div>
    <h2>${esc(a.name)}</h2><div class="feat">${esc(a.feature)}</div>
    <p>${esc(a.summary)}</p>
    <div class="tele">${icon('radio')}${esc(a.telemetry)}</div></div>`;
}
Galaxy.onChange(renderHud);
Galaxy.onEnter(d => { location.hash = d.route; });

function setTelemetry(id, text) { const d = Galaxy.byId(id); if (d) d.telemetry = text; }
async function pageDashboard() {
  const m = main();
  m.innerHTML = `<div class="hub-hero"></div>
    <div id="hud"></div><div class="brief hub-ui" id="brief"><h4>Reminders</h4><div class="ln">SCANNING CAMPUS…</div></div>`;
  Galaxy.attach(m); Galaxy.setMode('hub'); Galaxy.setPov(POV); pageDashboardHero(); ensureHubDisc();
  // the dock doubles as a remote control: hover = aim the tether, click = open the page
  $$('#dock a.item').forEach(a => {
    a.onmouseenter = () => Galaxy.hover(a.dataset.id); a.onmouseleave = () => Galaxy.hover(null);
  });
  // POV buttons re-draw the hero text
  $$('.pov button').forEach(b => b.addEventListener('click', pageDashboardHero));
  setTelemetry('ai', AI_ON ? 'CORE INTELLIGENCE • ONLINE' : 'CORE INTELLIGENCE • OFFLINE MODE (CAMPUS DATA ONLY)');
  setTelemetry('resume', `PROFILE ${ME.profilePercent}% ILLUMINATED`);
  const [dash, lost, spec] = await Promise.allSettled([
    api('home/dashboard'), api('lost/list?q=&location=&status=OPEN&kind=ALL&mine=false'), api('spectrum/all')]);
  if (!$('#brief')) return;   // user already left the hub
  const lines = [];
  if (dash.status === 'fulfilled') {
    const d = dash.value;
    setTelemetry('teammates', `${d.openTeams} OPEN TEAMS • ${d.pendingRequests} PENDING REQUESTS`);
    setTelemetry('marketplace', `${d.itemsForSale} ORBITING LISTINGS • ${d.myPosts} POSTS BY YOU`);
    const next = d.deadlines.filter(a => !a.done)[0];
    setTelemetry('calendar', next ? `NEXT DUE: ${next.courseCode} • ${next.daysLeft < 0 ? 'OVERDUE' : next.daysLeft === 0 ? 'TODAY' : 'IN ' + next.daysLeft + 'D'}` : 'NO DEADLINES IN 7 DAYS');
    if (!ME.profileComplete) lines.push(`<div class="ln alert"><b>!</b><span>PROFILE ${ME.profilePercent}% – <a href="#/profile">COMPLETE IT</a> TO HOST OR JOIN A TEAM</span></div>`);
    d.lowAttendance.forEach(c => lines.push(`<div class="ln low"><b>ATT</b><span><a href="#/spectrum">${esc(c.code)} attendance ${c.percent}%</a> · below 80%</span></div>`));
    Galaxy.setAlert('semester', d.lowAttendance.length);   // one red meteor per course below 80%
    d.deadlines.slice(0, 3).forEach(a => lines.push(`<div class="ln" style="--k:#6366F1"><b>DUE</b><span><a href="#/spectrum">${esc(a.courseCode)} ${esc(a.title)}</a> · ${a.daysLeft < 0 ? 'overdue' : a.daysLeft === 0 ? 'today' : a.daysLeft + 'd left'}</span></div>`));
    if (d.reminder) lines.push(`<div class="ln alert"><b>CLS</b><span><a href="#/spectrum">${esc(classReminderText(d.reminder))}</a></span></div>`);
    if (d.pendingRequests) lines.push(`<div class="ln" style="--k:#00F0FF"><b>REQ</b><span><a href="#/teams">${d.pendingRequests} join request${d.pendingRequests === 1 ? '' : 's'} waiting</a></span></div>`);
    d.events.slice(0, 2).forEach(ev => lines.push(`<div class="ln" style="--k:#FFB800"><b>EVT</b><span>${esc(ev.name)} · ${fmtDate(ev.date)}</span></div>`));
    d.latest.slice(0, 2).forEach(p => lines.push(`<div class="ln" style="--k:#E0AAFF"><b>NEW</b><span>${esc(p.title)}</span></div>`));
  } else { setTelemetry('teammates', 'SIGNAL LOST'); lines.push(`<div class="ln alert"><b>!</b><span>${esc(dash.reason.message)}</span></div>`); }
  if (lost.status === 'fulfilled') {
    const f = lost.value.posts.filter(p => p.type === 'FOUND').length, l = lost.value.posts.filter(p => p.type === 'LOST').length;
    setTelemetry('lostfound', `${f} FOUND BEACONS • ${l} DRIFTING SIGNALS`);
  } else setTelemetry('lostfound', 'SIGNAL LOST');
  if (spec.status === 'fulfilled') {
    const cs = spec.value.courses, ks = spec.value.classes;
    setTelemetry('semester', `${cs.length} COURSES IN ORBIT • ${ks.length ? ks.length + ' WEEKLY CLASSES' : 'ADD YOUR TIMETABLE'}`);
  } else setTelemetry('semester', 'SIGNAL LOST');
  $('#brief').innerHTML = `<h4>Reminders <em>${lines.length}</em></h4>${lines.join('') || '<div class="ln">ALL SYSTEMS NOMINAL. NOTHING DUE.</div>'}`;
  $('#brief h4').onclick = () => $('#brief').classList.toggle('open');   // small screens: tap to open
  renderHud();
}
function pageDashboardHero() {
  const h = $('.hub-hero'); if (!h) return;
  h.innerHTML = `<div class="eyebrow">${icon('compass')}${POV === '3rd' ? 'Galactic hub // hover or select any celestial portal' : '1st-person neural link // aim fingertip at a universe'}</div>
    ${POV === '3rd' ? '<h1>Big campus.<br><span>Closer connections.</span></h1>' : '<h1 class="tac">Reach out &amp; touch a portal.</h1>'}
    <div class="hello">Welcome back, ${esc(ME.displayName)} · hover to preview · click to enter</div>
    <div class="hello drag-hint">Drag to turn the galaxy in 3D · double-click to reset</div>`;
}

/* ================= teammate finder ================= */
let ASK_PROFILE = false, HOST_NEXT = false;   // show the profile popup / open "Host a team" after the profile is saved
/** What is still empty. Java decides if the profile is complete; this only names the fields for the student. */
const missingProfile = () => [['name', 'Full name'], ['studentId', 'Student ID'], ['skills', 'Skills'], ['availability', 'Availability']].filter(([k]) => !String(ME[k] || '').trim()).map(([, label]) => label);
function askProfile() {
  modal(`<h2>Complete your profile first</h2><p class="muted">Teammates need to see who you are before you can host a team. Still missing:</p>
    <div class="chips" style="margin:14px 0">${missingProfile().map(f => `<span class="badge">${f}</span>`).join('')}</div>
    <div class="actions"><button class="btn" data-close>Later</button><button class="btn primary" id="go-profile">Complete profile →</button></div>`,
    (m, close) => { $('#go-profile', m).onclick = () => { HOST_NEXT = true; close(); location.hash = '#/profile'; }; });
}
async function pageTeams() {
  main().innerHTML = `${head('', 'Find the people. Build the possibility.', 'Join a competition team or bring your own idea to life.', `<a class="btn primary" id="host-btn" href="#/teams/host">+ Host a team</a>`)}
  <div class="card soft row between"><div><h3>Your skills could be someone’s missing piece.</h3><p class="muted">Java ranks the open teams for you; the AI explains why.</p></div><button class="btn primary" id="fit-btn">Find my fit →</button></div>
  <div id="fit-out"></div>
  <div class="team-bar"><div class="field"><input id="q" placeholder="Search competitions or skills…" aria-label="Search teams"></div><div class="field"><select id="cat" aria-label="Category"><option>All</option></select></div><button class="btn" id="go">Search</button><div id="reqs" class="team-reqs"></div></div>
  <div id="list" class="team-sky"></div>`;
  main().classList.add('wide');
  $('#host-btn').onclick = e => { if (!ME.profileComplete) { e.preventDefault(); askProfile(); } };
  if (ASK_PROFILE) { ASK_PROFILE = false; askProfile(); }
  const cats = await api('teams/categories');
  $('#cat').innerHTML = '<option>All</option>' + cats.categories.map(c => `<option>${esc(c)}</option>`).join('');
  const load = async () => {
    try {
      const j = await api(`teams/list?q=${encodeURIComponent($('#q').value)}&category=${encodeURIComponent($('#cat').value)}`);
      drawTeams(j.teams);
      $('#reqs').innerHTML = j.myRequests.length ? '<span class="muted small">My requests</span>' + j.myRequests.map(r => `<a class="team-req" href="#/team/${r.teamId}">${esc(r.teamTitle)} ${badge(r.status)}</a>`).join('') : '';
    } catch (e) { showError(e, $('#list')); }
  };
  $('#go').onclick = load; $('#q').onkeydown = e => { if (e.key === 'Enter') load(); };
  pageSearch = q => { $('#q').value = q; load(); };
  $('#fit-btn').onclick = async () => {
    $('#fit-out').innerHTML = '<div class="info">Ranking teams…</div>';
    try {
      const j = await api('teams/recommend');
      $('#fit-out').innerHTML = `<div class="card" style="margin-top:20px"><h2>Find my fit</h2><p class="muted small">Top ${j.teams.length} teams for ${esc(ME.displayName)} · based on your skills and availability</p>
        ${j.ai.note ? `<div class="warn">${esc(j.ai.note)}</div>` : ''}
        ${j.teams.map((f, i) => `<div class="row between" style="margin-top:14px;align-items:flex-start"><div><b>${i + 1}. ${esc(f.teamTitle)}</b> <span class="badge OPEN">Fit ${f.score}/100</span><br>
          <span class="small">Matched: ${tags(f.matched, 'green') || '<span class="muted">none</span>'} Missing: ${tags(f.missing, 'grey') || '<span class="muted">nothing</span>'}</span></div><a class="btn small" href="#/team/${f.teamId}">View team →</a></div>`).join('')}
        ${j.ai.fromAI ? `<pre class="out" style="margin-top:14px">${esc(j.ai.text)}</pre>` : ''}<p class="small muted" style="margin-top:10px">Recommendations are guidance, not decisions.</p></div>`;
    } catch (e) { showError(e, $('#fit-out')); }
  };
  load();
}
const TEAM_COLORS = { Hackathon: '#FF5A1F', Business: '#F59E0B', Design: '#EC4899', Engineering: '#14B8A6', Other: '#6D5EF5' };
/** Every team is a planet that drifts in the galaxy: its name floats below, hover shows a summary, click opens the team. */
function drawTeams(teams) {
  const box = $('#list'), rows = teams.length <= 4 ? 1 : teams.length <= 10 ? 2 : Math.ceil(teams.length / 5), cols = Math.ceil(teams.length / rows);
  dropPlanets();
  if (!teams.length) { box.style.height = ''; box.innerHTML = '<div class="empty card">No teams match your search.</div>'; return; }
  box.style.setProperty('--h', rows === 1 ? '470px' : rows * 285 + 'px');
  box.innerHTML = teams.map((t, i) => {
    const r = Math.floor(i / cols), inRow = Math.min(cols, teams.length - r * cols), c = i % cols, seed = (t.id.charCodeAt(t.id.length - 1) * 37 + i * 53) % 100 / 100;
    const x = (c + .5) / inRow * 100 + (inRow > 1 ? (r % 2 ? 1 : -1) * 18 / inRow : 0) + (seed - .5) * 14 / inRow, y = (r + .5) / rows * 100 + ((i % 2 ? 1 : -1) * 4 + (seed - .5) * 4) / (rows === 1 ? .6 : 1);
    const color = TEAM_COLORS[t.category] || TEAM_COLORS.Other, desc = t.description.length > 110 ? t.description.slice(0, 110) + '…' : t.description;
    return `<a class="team-planet ${y < 34 ? 'below' : ''} ${x < 22 ? 'right' : x > 78 ? 'left' : ''}" href="#/team/${t.id}" style="--x:${x.toFixed(1)}%;--y:${y.toFixed(1)}%;--c:${color};--s:${Math.round(112 + seed * 34)}px;--d:${(7 + seed * 5).toFixed(1)}s;--o:-${(seed * 9).toFixed(1)}s">
      <span class="tp-float"><span class="tp-orb planet" data-color="${color}"></span><span class="tp-title"><b>${esc(t.title)}</b><small>${esc(t.category)} · ${t.openSpots} spot${t.openSpots === 1 ? '' : 's'}</small></span></span>
      <span class="tp-card"><span class="row between"><em>${esc(t.category)}</em>${badge(t.status)}</span><strong>${esc(t.title)}</strong>${t.event ? `<i>${esc(t.event.name)} · ${fmtDate(t.event.date)}</i>` : ''}<span class="muted">${esc(desc)}</span><span>${tags(t.skills)}</span><span class="muted">${t.openSpots} spot${t.openSpots === 1 ? '' : 's'} left · ${esc(t.availability)}</span><u>Click for full details →</u></span></a>`;
  }).join('');
  addPlanets($$('.tp-orb', box));
}

async function pageHostTeam() {
  if (!ME.profileComplete) {
    ASK_PROFILE = true;             // changing the page closes popups, so the Teams page opens it
    location.replace('#/teams'); return;
  }
  const [cats, evs] = await Promise.all([api('teams/categories'), api('events/upcoming')]);
  main().innerHTML = `${head('', 'Make room for your next teammate.', 'Share the competition, the idea, and who you’re looking for.', '<a class="btn" href="#/teams">← Back to teams</a>')}
  <div class="grid main-side"><form class="card" id="f"><div class="form-grid">
    <div class="field"><label>Team name</label><input name="name" required></div>
    <div class="field"><label>Team size (2–10, including you)</label><input name="size" type="number" min="2" max="10" value="4"></div>
    <div class="field"><label>Category</label><select name="category">${cats.categories.map(c => `<option>${esc(c)}</option>`).join('')}</select></div>
    <div class="field"><label>Competition</label><select name="eventId" id="ev"></select></div>
    <div class="field full"><label>About the idea</label><textarea name="description"></textarea></div>
    <div class="field"><label>Skills needed (comma separated)</label><input name="skills" placeholder="UI/UX design, React, User research"></div>
    <div class="field"><label>Availability</label><input name="availability" placeholder="Weekday evenings" value="${esc(ME.availability)}"></div></div>
    <div id="err"></div><div class="row"><button class="btn primary">Publish team →</button><a class="btn" href="#/teams">Cancel</a></div></form>
    <div class="card soft"><h3>A great invitation is specific.</h3><p class="muted small">01 Describe your goal · 02 Be clear about commitment · 03 List the skills you still need.<br><br>Requests use your profile skills and availability. Your account email is used for contact.</p></div></div>`;
  const fill = (list, selectId) => {
    $('#ev').innerHTML = list.map(e => `<option value="${e.id}">${esc(e.name)} · ${fmtDate(e.date)} — ${e.verified ? 'Verified' : 'Unverified (added by a student)'}</option>`).join('') + '<option value="__new">+ Add new competition</option>';
    if (selectId) $('#ev').value = selectId;
  };
  fill(evs.events);
  $('#ev').onchange = () => {
    if ($('#ev').value !== '__new') return;
    modal(`<h2>Add new competition</h2><form id="ef"><div class="field"><label>Competition name</label><input name="name" required></div>
      <div class="form-grid"><div class="field"><label>Date</label><input name="date" type="date" required></div><div class="field"><label>Organiser</label><input name="organiser" required></div></div>
      <div class="field"><label>Link (optional)</label><input name="link"></div><div class="field"><label>Details (optional)</label><textarea name="details"></textarea></div>
      <div id="eerr"></div><div class="actions"><button type="button" class="btn" data-close>Cancel</button><button class="btn primary">Add competition</button></div></form>`,
      (m, close) => {
        $('#ef', m).onsubmit = async e => {
          e.preventDefault();
          try {
            const j = await api('events/add', formObj(e.target));
            const again = await api('events/upcoming'); fill(again.events, j.event.id); close();
            toast(j.duplicate ? 'This competition already exists – we selected it for you.' : 'Competition added (waiting for Admin verification).');
          } catch (err) { showError(err, $('#eerr', m)); }
        };
        $$('[data-close]', m).forEach(b => b.addEventListener('click', () => fill(evs.events)));
      });
  };
  $('#f').onsubmit = async e => {
    e.preventDefault();
    try { const j = await api('teams/create', formObj(e.target)); toast('Your team is live!'); location.hash = '#/team/' + j.id; }
    catch (err) { showError(err, $('#err')); }
  };
}

function segments(row) { // [0,1,1,0...] (30 half-hour slots) -> [[start,end],...] busy runs
  const out = []; let s = -1;
  for (let i = 0; i <= row.length; i++) { const b = i < row.length && row[i]; if (b && s < 0) s = i; if (!b && s >= 0) { out.push([s, i]); s = -1; } }
  return out;
}
function freeSegments(row) { return segments(row.map(v => !v)); }
function slotTime(s) { const m = 480 + s * 30; return `${String(Math.floor(m / 60)).padStart(2, '0')}:${String(m % 60).padStart(2, '0')}`; }
function availabilityHtml(rows, everyone, weekStart, note) {
  const days = DAYS.map((d, i) => `${d} ${new Date(addDays(weekStart, i) + 'T00:00:00').getDate()}`);
  // each cell: the 08:00–23:00 bar + the exact times written underneath (no hover needed)
  const cell = (row, free) => {
    const runs = free ? freeSegments(row) : segments(row);
    const bar = `<div class="day">${runs.map(([a, b]) => `<i style="left:${a / 30 * 100}%;width:${(b - a) / 30 * 100}%"></i>`).join('')}</div>`;
    const list = runs.length ? runs.map(([a, b]) => `<span>${slotTime(a)}–${slotTime(b)}</span>`).join('')
      : `<span class="none">${free ? 'No common free time' : 'Free all day'}</span>`;
    return bar + `<div class="times${free ? ' free' : ''}">${list}</div>`;
  };
  const axis = `<div class="axis">${[8, 11, 14, 17, 20, 23].map(h => `<b style="left:${(h - 8) / 15 * 100}%">${String(h).padStart(2, '0')}</b>`).join('')}</div>`;
  return `<div class="legend"><span>Busy</span><span class="free">Free</span><span class="evf">Everyone free</span>Each bar is 08:00–23:00; the times are written under it</div>
    <div class="avail"><table><tr><th style="text-align:left">Member</th>${days.map(d => `<th>${d}${axis}</th>`).join('')}</tr>
    ${rows.map(r => `<tr><td class="who"><b>${esc(r.name)}</b><span class="small muted">${esc(r.role)}</span></td>${r.busy.map(day => `<td>${cell(day, false)}</td>`).join('')}</tr>`).join('')}
    <tr class="everyone"><td class="who"><b style="color:var(--green)">Everyone free</b><span class="small muted">${rows.length > 1 ? 'All members' : 'Only one member so far'}</span></td>${everyone.busy.map(day => `<td>${cell(day, true)}</td>`).join('')}</tr></table></div>
    <div class="summary-green" style="margin-top:12px">Everyone free this week (${everyone.freeHours} h): ${everyone.longest.map(esc).join('  ·  ') || 'no common free time'}</div>
    ${note ? `<p class="small muted" style="margin-top:8px">${esc(note)}</p>` : ''}`;
}

async function pageTeam(id, weekStart) {
  const j = await api(`teams/detail?id=${encodeURIComponent(id)}${weekStart ? '&week=' + weekStart : ''}`);
  const t = j.team, ev = t.event;
  const myReq = t.myRequest;
  let side;
  if (j.isHost) {
    side = `<div class="card"><span class="badge OPEN">You host this team</span><h3 style="margin-top:12px">Members · ${t.currentMembers}/${t.maxMembers}</h3>
      <p class="muted small">Rule: request → you accept → you confirm the team.</p>
      ${t.status === 'OPEN' ? `<button class="btn primary block" id="confirm" ${t.currentMembers < 2 ? 'disabled' : ''}>Confirm team</button>${t.currentMembers < 2 ? '<p class="small muted">Accept at least 1 member first.</p>' : ''}
      <div class="row" style="margin-top:10px"><button class="btn small" id="close">Close team</button><button class="btn small danger" id="del">Delete team</button></div>`
      : `<p>${badge(t.status)}</p><button class="btn small danger" id="del">Delete team</button>`}<div id="herr"></div></div>`;
  } else {
    side = `<div class="card"><span class="badge FORMED">${t.openSpots} OPEN SPOT${t.openSpots === 1 ? '' : 'S'}</span><h3 style="margin-top:12px">Bring your strengths.</h3>
      <p class="muted small">Tell the team why you’d like to join. Your public profile goes with your request.</p>
      ${j.isMember ? '<div class="success">You are in this team.</div>' : myReq ? `<div class="info">Your request: ${badge(myReq)}</div>` : t.status === 'OPEN' ? '<button class="btn primary block" id="join">Request to join →</button>' : `<p>${badge(t.status)}</p>`}
      <button class="btn block" style="margin-top:10px" id="fit">Ask AI about my fit</button><p class="small muted" style="margin-top:8px">No commitment until you both agree.</p><div id="herr"></div></div>`;
  }
  main().innerHTML = `<a class="btn small" href="#/teams">← All teams</a>
  <div class="grid main-side" style="margin-top:20px"><div class="card">
    <div class="row"><span class="tag">${esc(t.category)} · ${esc(t.status)}</span></div><h1 style="margin-top:10px">${esc(t.title)}</h1>
    <h3 style="color:var(--purple)">${ev ? esc(ev.name) + ' · ' + fmtDate(ev.date) : ''} ${ev && !ev.verified ? '<span class="badge UNVERIFIED">Unverified</span>' : ''}</h3>
    <p class="muted" style="margin-top:14px">${esc(t.description)}</p><h3 style="margin-top:18px">Who we’re looking for</h3><div>${tags(t.skills)}</div>
    <p class="small muted" style="margin-top:14px">Availability: ${esc(t.availability)} · Hosted by ${esc(t.ownerName)}</p></div>${side}</div>
  ${j.isHost ? `<div class="card" style="margin-top:20px"><h2>Join requests</h2><div id="reqs">${(j.requests || []).length ? j.requests.map(r => `
    <div class="row between" style="margin-top:14px;border-top:1px solid var(--border);padding-top:14px"><div><b>${esc(r.applicant.name)}</b> ${r.fit ? `<span class="badge OPEN">Fit ${r.fit.score}/100</span>` : ''}<br>
    <span class="small muted">${(r.applicant.skills || []).map(esc).join(' · ')} · ${esc(r.applicant.availability)}</span><p class="small" style="margin-top:6px">“${esc(r.message)}”</p></div>
    <div class="row"><button class="btn small primary" data-acc="${r.id}">Accept</button><button class="btn small" data-rej="${r.id}">Reject</button><button class="btn small" data-app="${r.applicant.id}" data-req="${r.id}">View profile</button></div></div>`).join('') : '<p class="muted">No pending requests.</p>'}</div></div>` : ''}
  <div class="card" style="margin-top:20px"><h2>Team members</h2><p class="muted small">${t.currentMembers} of ${t.maxMembers} spots filled · the team leader is listed first</p>
    <div class="grid three" style="margin-top:14px">${j.members.map(m => `<div class="card" style="padding:20px"><div class="row"><div class="avatar">${esc(m.initials)}</div><div><b>${esc(m.name)}</b><br>${m.leader ? badge('OPEN', 'Team leader') : badge('CLOSED', 'Member')}</div></div>
      <p class="small muted" style="margin-top:10px">${esc(m.courseYear || m.faculty || '')}</p><div>${tags(m.skills.slice(0, 3))}</div><p class="small">Available: ${esc(m.availability)}</p>
      <button class="link-btn" data-prof="${m.id}">View profile →</button></div>`).join('')}</div></div>
  <div class="card" style="margin-top:20px"><div class="row between"><div><h2>Team availability</h2><p class="muted small">Only free and busy times are shown – never what someone is doing.</p></div>
    <div class="row"><button class="btn small" id="prev">‹</button><b>${fmtDate(j.weekStart)} – ${fmtDate(addDays(j.weekStart, 6))}</b><button class="btn small" id="next">›</button></div></div>
    ${availabilityHtml(j.availability, j.everyone, j.weekStart, j.isHost ? 'Open an applicant’s profile to see free time if they join.' : '')}</div>`;
  const reload = () => pageTeam(id, j.weekStart);
  $('#prev').onclick = () => pageTeam(id, addDays(j.weekStart, -7));
  $('#next').onclick = () => pageTeam(id, addDays(j.weekStart, 7));
  $$('[data-prof]').forEach(b => b.onclick = () => openProfile(b.dataset.prof, { role: b.dataset.prof === t.ownerId ? 'Team leader' : 'Member' }));
  if ($('#join')) $('#join').onclick = () => modal(`<h2>Request to join ${esc(t.title)}</h2><form id="jf"><div class="field"><label>Message to the host</label><textarea name="message" placeholder="Why would you like to join?"></textarea></div><div id="jerr"></div>
      <div class="actions"><button type="button" class="btn" data-close>Cancel</button><button class="btn primary">Send request</button></div></form>`, (m, close) => {
    $('#jf', m).onsubmit = async e => {
      e.preventDefault();
      try { await api('teams/join', { id: t.id, message: e.target.message.value }); close(); toast('Request sent! Your private student ID was not shared.'); reload(); }
      catch (err) { showError(err, $('#jerr', m)); }
    };
  });
  if ($('#fit')) $('#fit').onclick = async () => {
    try {
      const r = await api('teams/fit?id=' + t.id);
      modal(`<h2>You × ${esc(t.title)}</h2><div class="fitbox"><div class="row between"><b>Fit with this team</b><span class="price" style="color:var(--purple)">${r.fit.score}/100</span></div>
        <p class="small">Matched: ${tags(r.fit.matched, 'green') || 'none'}<br>Missing: ${tags(r.fit.missing, 'grey') || 'nothing'}<br>Availability ${r.fit.availabilityMatch ? 'matches' : 'does not clearly match'}.</p></div>
        ${r.ai.note ? `<div class="warn">${esc(r.ai.note)}</div>` : ''}<pre class="out" style="margin-top:12px">${esc(r.ai.text)}</pre><div class="actions"><button class="btn" data-close>Close</button></div>`);
    } catch (e) { showError(e, $('#herr')); }
  };
  if ($('#confirm')) $('#confirm').onclick = async () => {
    if (!await confirmBox('Confirm team?', `Pending requests will be declined, and ${ev ? ev.name + ' (' + fmtDate(ev.date) + ')' : 'the competition'} will be added to every member's calendar.`, 'Confirm team')) return;
    try { const r = await api('teams/confirm', { id: t.id }); toast(`Team confirmed. The competition was added to ${r.calendars} members' calendars.`); reload(); } catch (e) { showError(e, $('#herr')); }
  };
  if ($('#close')) $('#close').onclick = async () => {
    if (!await confirmBox('Close team?', 'Nobody new can ask to join.', 'Close team')) return;
    try { await api('teams/close', { id: t.id }); toast('Team closed.'); reload(); } catch (e) { showError(e, $('#herr')); }
  };
  if ($('#del')) $('#del').onclick = async () => {
    if (!await confirmBox('Delete team?', 'The team and its join requests will be deleted. This cannot be undone.', 'Delete', true)) return;
    try { await api('teams/delete', { id: t.id }); toast('Team deleted.'); location.hash = '#/teams'; } catch (e) { showError(e, $('#herr')); }
  };
  $$('[data-acc]').forEach(b => b.onclick = async () => { try { await api('teams/respond', { requestId: b.dataset.acc, accept: 'true' }); toast('Accepted.'); reload(); } catch (e) { showError(e); } });
  $$('[data-rej]').forEach(b => b.onclick = async () => { try { await api('teams/respond', { requestId: b.dataset.rej, accept: 'false' }); toast('Rejected.'); reload(); } catch (e) { showError(e); } });
  $$('[data-app]').forEach(b => b.onclick = () => {
    const req = j.requests.find(r => r.id === b.dataset.req);
    openProfile(b.dataset.app, { role: 'Applicant', fit: req.fit, teamId: t.id, requestId: req.id, week: j.weekStart, onDone: reload });
  });
}

/* ---------- profile side panel ---------- */
async function openProfile(userId, opt = {}) {
  let j;
  try { j = await api(`profile/view?id=${encodeURIComponent(userId)}${opt.week ? '&week=' + opt.week : ''}`); } catch (e) { showError(e); return; }
  const p = j.profile;
  const back = document.createElement('div'); back.className = 'panel-back';
  const panel = document.createElement('aside'); panel.className = 'panel';
  const close = () => { back.remove(); panel.remove(); };
  back.onclick = close;
  const roleBadge = opt.role === 'Applicant' ? '<span class="badge applicant">Applicant</span>' : opt.role === 'Team leader' ? badge('OPEN', 'Team leader') : opt.role ? badge('CLOSED', opt.role) : '';
  const emailRow = p.email ? `<b>${esc(p.email)}</b><div class="small muted">${j.self ? 'This is your profile.' : opt.role === 'Applicant' ? 'Shown because they asked to join your team.' : 'Shown because you are in the same team.'}</div>`
    : '<span class="muted">Hidden</span><div class="small muted">Email is visible to team members only.</div>';
  panel.innerHTML = `<div class="row between"><span class="muted small">Profile</span><button class="link-btn" id="x" aria-label="Close">✕</button></div>
    <div class="row" style="margin-top:12px"><div class="avatar big">${esc(p.initials)}</div><div><h2>${esc(p.name)}</h2>${roleBadge}</div></div>
    <div class="sec"><div class="lbl">University</div>${esc(p.university || '—')}<div class="lbl" style="margin-top:8px">Faculty</div>${esc(p.faculty || '—')}
      <div class="lbl" style="margin-top:8px">Course / year</div>${esc(p.courseYear || '—')}<div class="lbl" style="margin-top:8px">Email</div>${emailRow}</div>
    <div id="extra"></div>
    <div class="sec"><h3>Skills</h3>${tags(p.skills) || '<span class="muted">—</span>'}</div>
    <div class="sec"><h3>Availability</h3>${esc(p.availability || '—')}</div>
    <div class="sec"><h3>Experience</h3>${esc(p.experience || '—')}</div>
    <div class="sec"><h3>Honours &amp; awards</h3>${esc(p.honours || '—')}</div>
    <div class="sec"><h3>Teams</h3>${j.teams.map(t => `<a href="#/team/${t.id}">${esc(t.title)}</a> · ${esc(t.role)}`).join('<br>') || '<span class="muted">No teams yet</span>'}</div>
    <div class="sec"><h3>This week · ${fmtDate(j.weekStart)}</h3><div class="bars"><div class="b"><span></span><span class="small muted row between"><span>08:00</span><span>13:00</span><span>18:00</span><span>23:00</span></span></div>
      ${JSON.parse(JSON.stringify(j.busy)).map((row, i) => `<div class="b"><span>${DAYS[i]}</span><div class="bar">${segments(row).map(([a, b]) => `<i style="left:${a / 30 * 100}%;width:${(b - a) / 30 * 100}%"></i>`).join('')}</div></div>`).join('')}</div>
      <p class="small muted">Grey = busy. Activity names are never shown.</p>
      <a class="small" href="#/calendar/${encodeURIComponent(p.id)}" id="fullcal">${j.self ? 'Open my calendar →' : 'Open full availability →'}</a></div>
    <div id="acts"></div>`;
  document.body.appendChild(back); document.body.appendChild(panel);
  $('#x', panel).onclick = close; $('#fullcal', panel).onclick = close;
  if (opt.role === 'Applicant') {
    const f = opt.fit;
    $('#extra', panel).innerHTML = `${f ? `<div class="fitbox"><div class="row between"><b>Fit with this team</b><span class="price" style="color:var(--purple)">${f.score}/100</span></div>
      <div class="small">Matched ${tags(f.matched, 'green') || '—'}<br>Missing ${tags(f.missing, 'grey') || '—'}<br>Availability ${f.availabilityMatch ? 'matches' : 'does not clearly match'}</div></div>` : ''}<div class="freebox" id="free">Calculating free time…</div>`;
    $('#acts', panel).innerHTML = `<div class="row" style="margin-top:20px"><button class="btn primary" style="flex:1" id="pa">Accept</button><button class="btn" style="flex:1" id="pr">Reject</button></div><div id="perr"></div>`;
    try {
      const fr = await api(`teams/applicantfree?id=${opt.teamId}&user=${encodeURIComponent(userId)}&week=${j.weekStart}`);
      $('#free', panel).innerHTML = `<b>Free time if ${esc(p.name.split(' ')[0])} joins</b><div class="small" style="margin-top:6px">Now (${fr.members} members): ${fr.now.freeHours} h free together · ${fr.now.longest.map(esc).join(' · ')}<br>
        With ${esc(p.name.split(' ')[0])} (${fr.members + 1} members): ${fr.withApplicant.freeHours} h free together · ${fr.withApplicant.longest.map(esc).join(' · ')}</div>`;
    } catch (e) { $('#free', panel).innerHTML = errorHtml(e); }
    const respond = async accept => {
      try { await api('teams/respond', { requestId: opt.requestId, accept: String(accept) }); close(); toast(accept ? 'Accepted.' : 'Rejected.'); if (opt.onDone) opt.onDone(); }
      catch (e) { showError(e, $('#perr', panel)); }
    };
    $('#pa', panel).onclick = () => respond(true); $('#pr', panel).onclick = () => respond(false);
  }
}

/* ================= lost & found ================= */
async function pageLost() {
  main().innerHTML = `${head('', 'Lost something? Let’s reconnect.', 'Small acts of kindness bring important things back home.', '<a class="btn primary" href="#/lost/report">+ Report an item</a>')}
  <div class="card"><div class="form-grid" style="grid-template-columns:2fr 1fr 1fr auto;align-items:end">
    <div class="field"><label>Search lost &amp; found</label><input id="q" placeholder="Search an item, colour, or description…"></div>
    <div class="field"><label>Location</label><input id="loc" placeholder="All campus locations"></div>
    <div class="field"><label>Status</label><select id="st"><option value="">Any</option><option value="OPEN">Open</option><option value="RETURNED">Returned</option></select></div>
    <div class="field"><button class="btn primary" id="go">Search</button></div></div>
    <div class="chips" id="kinds"><button class="chip active" data-k="ALL">All items</button><button class="chip" data-k="FOUND">Found</button><button class="chip" data-k="LOST">Lost</button><button class="chip" data-k="MINE">My posts</button></div></div>
  <div class="section-title"><h2>Recently reported</h2></div><div id="list" class="grid three"></div>`;
  let kind = 'ALL';
  const load = async () => {
    try {
      const mine = kind === 'MINE';
      const j = await api(`lost/list?q=${encodeURIComponent($('#q').value)}&location=${encodeURIComponent($('#loc').value)}&status=${$('#st').value}&kind=${mine ? 'ALL' : kind}&mine=${mine}`);
      $('#list').innerHTML = j.posts.map(p => `<div class="card item-card">${photoBox(p)}<div class="row between">${badge(p.type)}${badge(p.status)}</div>
        <h3>${esc(p.title)}</h3><span class="small muted">${p.type === 'FOUND' ? 'Found' : 'Lost'} · ${esc(p.location)} · ${fmtDate(p.dateFound)}</span><a href="#/lost/${p.id}">View details →</a></div>`).join('') || '<div class="empty card">No items match your search.</div>';
    } catch (e) { showError(e, $('#list')); }
  };
  $$('#kinds .chip').forEach(c => c.onclick = () => { $$('#kinds .chip').forEach(x => x.classList.remove('active')); c.classList.add('active'); kind = c.dataset.k; load(); });
  $('#go').onclick = load; pageSearch = q => { $('#q').value = q; load(); };
  load();
}
async function pageLostItem(id) {
  const p = (await api('lost/detail?id=' + encodeURIComponent(id))).post;
  main().innerHTML = `<a class="btn small" href="#/lost">← All lost &amp; found</a>
  <div class="grid two" style="margin-top:20px">${photoBox(p)}<div class="card"><div class="eyebrow">${p.type} · ${p.status === 'OPEN' ? (p.type === 'FOUND' ? 'Awaiting owner' : 'Still missing') : 'Returned'}</div>
    <h1>${esc(p.title)}</h1><div class="lbl small muted" style="margin-top:14px">WHERE</div>${esc(p.location)}<div class="small muted" style="margin-top:10px">WHEN</div>${fmtDate(p.dateFound)}
    <div class="small muted" style="margin-top:10px">CATEGORY</div>${esc(p.category)}<div class="small muted" style="margin-top:10px">DESCRIPTION</div><p>${esc(p.description || '—')}</p>
    <p class="small muted">Reported by ${esc(p.ownerName)} on ${fmtDate(p.createdDate)}</p><div id="err"></div>
    <div class="row" style="margin-top:12px">${p.mine ? `<button class="btn" id="edit">Edit</button>${p.open ? '<button class="btn primary" id="close">Mark as returned</button>' : ''}<button class="btn danger" id="del">Delete</button>`
      : `<button class="btn primary" id="contact">${p.type === 'FOUND' ? 'This might be mine →' : 'I found it →'}</button>`}</div>
    <p class="small muted" style="margin-top:12px">A safe handover starts with proof. Meet in a public place on campus.</p></div></div>`;
  postOwnerActions(p, 'lost', 'Mark as returned', 'Item marked as returned.');
}
function postOwnerActions(p, group, closeLabel, closedMsg) {
  const reload = () => route();
  if ($('#contact')) $('#contact').onclick = async () => {
    try {
      const c = await api(`${group}/contact?id=${p.id}`);
      modal(`<h2>${group === 'lost' ? 'Contact the poster' : 'Contact the seller'}</h2><p>Contact <b>${esc(c.name)}</b> at <a href="mailto:${esc(c.email)}">${esc(c.email)}</a>.</p>
        <p class="small muted">${group === 'lost' ? 'Describe the item to prove it is yours.' : 'No payment is taken through Campusly. Meet locally and pay safely.'}</p><div class="actions"><button class="btn primary" data-close>Done</button></div>`);
    } catch (e) { showError(e, $('#err')); }
  };
  if ($('#close')) $('#close').onclick = async () => {
    if (!await confirmBox(closeLabel + '?', 'Other students will see the new status.', closeLabel)) return;
    try { await api(group + '/close', { id: p.id }); toast(closedMsg); reload(); } catch (e) { showError(e, $('#err')); }
  };
  if ($('#del')) $('#del').onclick = async () => {
    if (!await confirmBox('Delete this post?', 'This cannot be undone.', 'Delete', true)) return;
    try { await api(group + '/delete', { id: p.id }); toast('Post deleted.'); location.hash = '#/' + group; } catch (e) { showError(e, $('#err')); }
  };
  if ($('#edit')) $('#edit').onclick = () => modal(`<h2>Edit post</h2><form id="ef"><div class="field"><label>Title</label><input name="title" value="${esc(p.title)}"></div>
      <div class="field"><label>Description</label><textarea name="description">${esc(p.description)}</textarea></div>
      ${group === 'market' ? `<div class="field"><label>Price (RM)</label><input name="price" value="${p.price}"></div>` : ''}<div id="eerr"></div>
      <div class="actions"><button type="button" class="btn" data-close>Cancel</button><button class="btn primary">Save</button></div></form>`, (m, close) => {
    $('#ef', m).onsubmit = async e => {
      e.preventDefault();
      try { await api(group + '/edit', { id: p.id, ...formObj(e.target) }); close(); toast('Saved.'); reload(); } catch (err) { showError(err, $('#eerr', m)); }
    };
  });
}
function photoField() {
  return `<div class="field full"><label>Photo (optional)</label><input type="file" name="photoFile" accept="image/png,image/jpeg" id="photo"><span class="hint">JPG or PNG · up to 5 MB</span><img id="prev" class="hidden" style="max-width:220px;border-radius:10px;margin-top:8px"></div>`;
}
function hookPhotoPreview() { $('#photo').onchange = async () => { const url = await readPhoto($('#photo')); $('#prev').src = url; $('#prev').classList.toggle('hidden', !url); }; }
async function pageReportItem() {
  main().innerHTML = `${head('', 'Help something find its way home.', '', '<a class="btn" href="#/lost">← Back to lost &amp; found</a>')}
  <form class="card" id="f"><div class="form-grid">
    <div class="field"><label>Item title</label><input name="title" required></div>
    <div class="field"><label>Report type</label><select name="kind"><option value="FOUND">I found an item</option><option value="LOST">I lost an item</option></select></div>
    <div class="field"><label>Category</label><select name="category">${['Electronics', 'Card', 'Bottle', 'Book', 'Clothing', 'Keys', 'Other'].map(c => `<option>${c}</option>`).join('')}</select></div>
    <div class="field"><label>Date lost / found</label><input type="date" name="dateFound" value="${todayIso()}"></div>
    <div class="field full"><label>Location</label><input name="location" placeholder="Main library · Level 2" required></div>
    <div class="field full"><label>Description</label><textarea name="description"></textarea></div>${photoField()}</div>
    <p class="small muted">Your account email is used for contact.</p><div id="err"></div><div class="row"><button class="btn primary">Post report →</button><a class="btn" href="#/lost">Cancel</a></div></form>`;
  hookPhotoPreview();
  $('#f').onsubmit = async e => {
    e.preventDefault();
    try { const d = formObj(e.target); d.photo = await readPhoto($('#photo')); const j = await api('lost/create', d); toast('Report published.'); location.hash = '#/lost/' + j.id; }
    catch (err) { showError(err, $('#err')); }
  };
}

/* ================= secondhand market ================= */
const MARKET_CATS = ['Books', 'Electronics', 'Room essentials', 'Clothing', 'Other'];
async function pageMarket() {
  main().innerHTML = `${head('', 'Good finds. New beginnings.', 'Give useful things a second life, right here on campus.', '<a class="btn primary" href="#/market/sell">+ Sell an item</a>')}
  <div class="card"><div class="form-grid" style="grid-template-columns:2fr 1fr 1fr auto;align-items:end">
    <div class="field"><label>Search the market</label><input id="q" placeholder="Search books, electronics, and more…"></div>
    <div class="field"><label>Category</label><select id="cat"><option>All</option>${MARKET_CATS.map(c => `<option>${c}</option>`).join('')}</select></div>
    <div class="field"><label>Max price (RM)</label><input id="max" type="number" min="0" placeholder="Any price"></div>
    <div class="field"><button class="btn primary" id="go">Search</button></div></div>
    <div class="chips"><button class="chip active" data-m="false">All items</button><button class="chip" data-m="true">My listings</button></div></div>
  <div class="section-title"><h2>Fresh on the market</h2><span class="muted small">Cheapest first · Meet locally · Pay safely</span></div><div id="list" class="grid three"></div>`;
  let mine = 'false';
  const load = async () => {
    try {
      const j = await api(`market/list?q=${encodeURIComponent($('#q').value)}&category=${encodeURIComponent($('#cat').value)}&maxPrice=${$('#max').value}&mine=${mine}`);
      $('#list').innerHTML = j.posts.map(p => `<div class="card item-card">${photoBox(p)}<div class="row between"><span class="eyebrow" style="margin:0">${esc(p.category)}</span>${badge(p.status)}</div>
        <h3>${esc(p.title)}</h3><div class="price">${money(p.price)}</div><span class="small muted">${esc(p.condition)} · ${esc(p.pickupLocation)}</span><a href="#/market/${p.id}">View item →</a></div>`).join('') || '<div class="empty card">No items match your search.</div>';
    } catch (e) { showError(e, $('#list')); }
  };
  $$('.chips .chip').forEach(c => c.onclick = () => { $$('.chips .chip').forEach(x => x.classList.remove('active')); c.classList.add('active'); mine = c.dataset.m; load(); });
  $('#go').onclick = load; pageSearch = q => { $('#q').value = q; load(); };
  load();
}
async function pageMarketItem(id) {
  const p = (await api('market/detail?id=' + encodeURIComponent(id))).post;
  main().innerHTML = `<a class="btn small" href="#/market">← Back to market</a>
  <div class="grid two" style="margin-top:20px">${photoBox(p)}<div class="card"><div class="eyebrow">${p.status} · ${esc(p.category)}</div><h1>${esc(p.title)}</h1>
    <div class="price">${money(p.price)}</div><p class="muted">${esc(p.condition)} · Posted ${fmtDate(p.createdDate)}</p>
    <div class="small muted" style="margin-top:10px">ABOUT THIS ITEM</div><p>${esc(p.description || '—')}</p><div class="small muted">PICKUP</div><p>${esc(p.pickupLocation)} · Meet in person</p>
    <p class="small muted">Sold by ${esc(p.ownerName)}</p><div id="err"></div>
    <div class="row">${p.mine ? `<button class="btn" id="edit">Edit</button>${p.open ? '<button class="btn primary" id="close">Mark as sold</button>' : ''}<button class="btn danger" id="del">Delete</button>` : '<button class="btn primary" id="contact">Contact seller →</button>'}</div>
    <p class="small muted" style="margin-top:12px">No payment is taken through Campusly. Good deals should feel safe.</p></div></div>`;
  postOwnerActions(p, 'market', 'Mark as sold', 'Item marked as sold.');
}
async function pageSell() {
  main().innerHTML = `${head('', 'Make space. Pass it on.', '', '<a class="btn" href="#/market">← Back to market</a>')}
  <form class="card" id="f"><div class="form-grid">
    <div class="field"><label>Item name</label><input name="title" required></div>
    <div class="field"><label>Category</label><select name="category">${MARKET_CATS.map(c => `<option>${c}</option>`).join('')}</select></div>
    <div class="field"><label>Price (RM)</label><input name="price" type="number" step="0.01" min="0" required></div>
    <div class="field"><label>Condition</label><select name="condition"><option>New</option><option>Like new</option><option>Good</option><option>Fair</option></select></div>
    <div class="field full"><label>Description</label><textarea name="description"></textarea></div>
    <div class="field full"><label>Pickup location</label><input name="pickupLocation" placeholder="Student centre · Meet in person" required></div>${photoField()}</div>
    <div id="err"></div><div class="row"><button class="btn primary">Publish listing →</button><a class="btn" href="#/market">Cancel</a></div></form>`;
  hookPhotoPreview();
  $('#f').onsubmit = async e => {
    e.preventDefault();
    try { const d = formObj(e.target); d.photo = await readPhoto($('#photo')); const j = await api('market/create', d); toast('Listing published.'); location.hash = '#/market/' + j.id; }
    catch (err) { showError(err, $('#err')); }
  };
}

/* ================= Spectrum + planner ================= */
/* ---------- Spectrum: weekly class timetable + deadlines ---------- */
const DAY_KEYS = ['MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT', 'SUN'];
/** "WIX1002 Lecture @ DK1 starts at 10:00 – go to class and sign attendance." */
function classReminderText(c) {
  const where = c.mode === 'ONLINE' ? ' (online)' : c.location ? ' @ ' + c.location : '';
  const now = new Date(), min = now.getHours() * 60 + now.getMinutes();
  const started = min >= toMin(c.start);
  return `${c.code} ${c.typeLabel}${where} ${started ? `is on now (until ${c.end})` : `starts at ${c.start}`} – remember to sign your attendance.`;
}
async function pageSpectrum() {
  const j = await api('spectrum/all');
  const byCourse = code => j.classes.filter(c => c.code === code);
  main().innerHTML = `${head('Your semester, in sync', 'Spectrum courses & deadlines', 'Your courses, attendance and deadlines in one place. Class times go into your Calendar automatically.', '<button class="btn" id="imp">Import from Spectrum</button><button class="btn primary" id="addk">Add class</button>')}
  ${j.reminder ? `<div class="class-reminder">${icon('bell')}<span>${esc(classReminderText(j.reminder))}</span></div>` : ''}
  <div id="err"></div>
  <div class="section-title"><h2>My courses</h2><span class="muted small">${j.courses.length} course${j.courses.length === 1 ? '' : 's'} this semester</span></div>
  ${j.courses.length ? `<div class="grid three">${j.courses.map(c => `<div class="card course-card ${c.lowAttendance ? 'low-att' : ''}"><div class="eyebrow" style="margin:0">${esc(c.code)}</div><h3>${esc(c.name)}</h3>
    <div class="sessions">${byCourse(c.code).map(k => `<div class="session"><span class="tag grey">${esc(k.typeLabel)}</span><span class="when">${k.day} ${k.start}–${k.end}</span>
      <span class="badge ${k.mode === 'ONLINE' ? 'OPEN' : 'FORMED'}">${k.mode === 'ONLINE' ? 'Online' : 'Offline'}</span>${k.mode === 'OFFLINE' ? `<span class="where small muted">${esc(k.location)}</span>` : ''}
      <button class="x" title="Delete this class" data-delk="${k.id}">×</button></div>`).join('') || '<p class="small muted">No class times yet.</p>'}</div>
    <div class="att ${c.lowAttendance ? 'low' : ''}"><span>Attendance ${c.total ? `${c.attended}/${c.total} · ${c.percent}%${c.lowAttendance ? ' – below 80%' : ''}` : 'not entered (out of 13)'}</span><button class="link-btn" data-att="${esc(c.code)}">Update</button></div>
    <div class="row between" style="margin-top:12px"><button class="link-btn" data-addk="${esc(c.code)}">+ Add class time</button><button class="link-btn" style="color:var(--red)" data-delc="${esc(c.code)}">Delete course</button></div></div>`).join('')}</div>`
    : '<div class="card empty">No courses yet – add a class or import from Spectrum.</div>'}
  <div class="section-title"><h2>Deadlines</h2><div class="row"><a class="btn" href="#/planner">${icon('spark').replace('<svg', '<svg width="16" height="16"')}Plan my week (AI)</a><button class="btn primary" id="adda">Add assignment</button></div></div>
  <div class="card" style="padding:8px 12px">${j.assignments.length ? `<table class="table"><tr><th>Assignment title</th><th>Course code</th><th>Due date</th><th>Status</th><th>Actions</th></tr>
    ${j.assignments.map(a => `<tr><td>${esc(a.title)}</td><td>${esc(a.courseCode)}</td><td>${a.dueDate}</td><td>${dueChip(a)}</td>
      <td>${a.done ? '<span class="muted small">Completed</span>' : `<button class="link-btn" data-done="${a.id}">Mark done</button>`} &nbsp; <button class="link-btn" style="color:var(--red)" data-dela="${a.id}">Delete</button></td></tr>`).join('')}</table>`
    : '<div class="empty">No deadlines yet.</div>'}</div>`;
  const act = async (path, data, msg) => { try { await api(path, data); if (msg) toast(msg); route(); } catch (e) { showError(e, $('#err')); } };
  const classForm = preset => modal(`<h2>Add class</h2><p class="small muted">One row of your weekly timetable, e.g. the Monday lecture. Add the tutorial as another class.</p><form id="kf">
      <div class="form-grid"><div class="field"><label>Course code</label><input name="code" list="codes" placeholder="WIX1002" value="${esc(preset || '')}"><datalist id="codes">${j.courses.map(c => `<option value="${esc(c.code)}">${esc(c.name)}</option>`).join('')}</datalist></div>
      <div class="field"><label>Course name <span class="muted">(new course only)</span></label><input name="name" placeholder="Fundamentals of Programming"></div>
      <div class="field"><label>Type</label><select name="type"><option value="LECTURE">Lecture</option><option value="TUTORIAL">Tutorial</option><option value="LAB">Lab</option><option value="OTHER">Other</option></select></div>
      <div class="field"><label>Day</label><select name="day">${DAY_KEYS.map((d, i) => `<option value="${d}">${DAYS[i]}</option>`).join('')}</select></div>
      <div class="field"><label>Start time</label><input type="time" name="start" value="10:00"></div><div class="field"><label>End time</label><input type="time" name="end" value="12:00"></div>
      <div class="field"><label>Mode</label><select name="mode" id="kmode"><option value="OFFLINE">Offline (on campus)</option><option value="ONLINE">Online</option></select></div>
      <div class="field" id="klocf"><label>Location</label><input name="location" placeholder="DK1, FSKTM"></div></div><div id="merr"></div>
      <div class="actions"><button type="button" class="btn" data-close>Cancel</button><button class="btn primary">Add class</button></div></form>`, (m, close) => {
    $('#kmode', m).onchange = e => { $('#klocf', m).querySelector('label').textContent = e.target.value === 'ONLINE' ? 'Link or platform (optional)' : 'Location'; };
    $('#kf', m).onsubmit = async e => { e.preventDefault(); try { await api('spectrum/addclass', formObj(e.target)); close(); toast('Class added – it is in your Calendar too.'); route(); } catch (err) { showError(err, $('#merr', m)); } };
  });
  $$('[data-att]').forEach(b => b.onclick = () => { const c = j.courses.find(x => x.code === b.dataset.att); modal(`<h2>${esc(c.code)} attendance</h2><form id="atf" novalidate><input type="hidden" name="code" value="${esc(c.code)}">
      <div class="field"><label for="att-n">Classes attended (out of 13)</label><input id="att-n" name="attended" type="number" min="0" step="1" value="${c.attended}"></div><div id="merr"></div>
      <div class="actions"><button type="button" class="btn" data-close>Cancel</button><button class="btn primary">Save</button></div></form>`, (m, close) => {
    $('#atf', m).onsubmit = async e => { e.preventDefault(); try { await api('spectrum/attendance', formObj(e.target)); close(); toast('Attendance saved.'); route(); } catch (err) { showError(err, $('#merr', m)); } };
  }); });
  $('#addk').onclick = () => classForm('');
  $$('[data-addk]').forEach(b => b.onclick = () => classForm(b.dataset.addk));
  $$('[data-delk]').forEach(b => b.onclick = async () => { if (await confirmBox('Delete this class?', 'It disappears from your timetable and Calendar.', 'Delete', true)) act('spectrum/deleteclass', { id: b.dataset.delk }, 'Class deleted.'); });
  $('#adda').onclick = () => modal(`<h2>Add assignment</h2><form id="af"><div class="field"><label>Course</label><select name="code">${j.courses.map(c => `<option value="${esc(c.code)}">${esc(c.code)} ${esc(c.name)}</option>`).join('') || '<option value="">(add a course first)</option>'}</select></div>
      <div class="field"><label>Assignment title</label><input name="title"></div><div class="field"><label>Due date</label><input name="due" type="date"></div><div id="merr"></div>
      <div class="actions"><button type="button" class="btn" data-close>Cancel</button><button class="btn primary">Add assignment</button></div></form>`, (m, close) => {
    $('#af', m).onsubmit = async e => { e.preventDefault(); try { await api('spectrum/addassignment', formObj(e.target)); close(); toast('Assignment added.'); route(); } catch (err) { showError(err, $('#merr', m)); } };
  });
  $('#imp').onclick = () => modal(`<h2>Import from Spectrum</h2><p class="small muted">Deadlines: in Spectrum open <b>Calendar → Import or export calendars → Export calendar</b>, choose “All courses”, download the .ics file, open it in Notepad and paste everything here.<br>
      Timetable: paste lines like <code>WIX1002|Fundamentals of Programming|Lecture|MON|10:00|12:00|DK1|OFFLINE</code>. Assignments: <code>WIX1002|Fundamentals of Programming|Lab test 2|2026-12-05</code>.</p>
      <form id="imf"><div class="field"><textarea name="text" style="min-height:200px" placeholder="BEGIN:VCALENDAR …"></textarea></div><div id="merr"></div>
      <div class="actions"><button type="button" class="btn" data-close>Cancel</button><button class="btn primary">Import</button></div></form>`, (m, close) => {
    $('#imf', m).onsubmit = async e => { e.preventDefault(); try { const r = await api('spectrum/import', formObj(e.target)); close(); toast(r.message); route(); } catch (err) { showError(err, $('#merr', m)); } };
  });
  $$('[data-delc]').forEach(b => b.onclick = async () => { if (await confirmBox('Delete course?', 'Its class times and assignments are deleted too.', 'Delete', true)) act('spectrum/deletecourse', { code: b.dataset.delc }, 'Course deleted.'); });
  $$('[data-done]').forEach(b => b.onclick = () => act('spectrum/done', { id: b.dataset.done }, 'Marked as done.'));
  $$('[data-dela]').forEach(b => b.onclick = async () => { if (await confirmBox('Delete assignment?', 'This cannot be undone.', 'Delete', true)) act('spectrum/deleteassignment', { id: b.dataset.dela }, 'Assignment deleted.'); });
}
async function pagePlanner() {
  main().innerHTML = `${head('AI study planner', 'Plan my week', 'Built from your unfinished Spectrum deadlines (next 14 days).', '<a class="btn" href="#/spectrum">← Spectrum courses</a>')}<div id="out"><div class="info">Planning your week…</div></div>`;
  try {
    const r = (await api('spectrum/planner')).result;
    $('#out').innerHTML = `${r.note ? `<div class="warn">${esc(r.note)}</div>` : ''}<div class="card"><div class="row between"><h2>Your 7-day plan</h2>${r.fromAI ? '<span class="badge OPEN">AI</span>' : '<span class="badge CLOSED">Made by Java</span>'}</div><pre class="out" style="margin-top:12px">${esc(r.text)}</pre></div>`;
  } catch (e) { $('#out').innerHTML = errorHtml(e); }
}

/* ================= calendar ================= */
let calDate = null;       // the day the calendar is showing (its week / month / year is drawn)
let calView = 'week';     // 'day' | 'week' | 'month' | 'year'
let calSeq = 0;           // only the newest request may draw the page
let calTimer = null;      // moves the "now" line
const MONTHS = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'];
const CAL_H = 24, CAL_PX = 44;   // 24 hours, 44 pixels each
const isoDow = iso => (new Date(iso + 'T00:00:00').getDay() + 6) % 7;   // 0 = Monday
const mondayOf = iso => addDays(iso, -isoDow(iso));
const monthStart = iso => iso.slice(0, 8) + '01';
function addMonths(iso, n) {   // keeps the day, or uses the last day of a shorter month
  const y = Number(iso.slice(0, 4)), m = Number(iso.slice(5, 7)) - 1 + n;
  const last = new Date(Date.UTC(y, m + 1, 0)).getUTCDate();
  return new Date(Date.UTC(y, m, Math.min(Number(iso.slice(8)), last))).toISOString().slice(0, 10);
}
/** The 42 days of a month grid. sunday: true = weeks start on Sunday (mini month), false = Monday. */
function monthCells(iso, sunday) {
  const first = monthStart(iso), lead = sunday ? (isoDow(first) + 1) % 7 : isoDow(first);
  return Array.from({ length: 42 }, (_, i) => addDays(first, i - lead));
}
function miniMonthHtml(iso, busy, today) {
  return `<div class="mini-days">${['S', 'M', 'T', 'W', 'T', 'F', 'S'].map(d => `<b>${d}</b>`).join('')}${monthCells(iso, true).map(d =>
    `<button type="button" data-day="${d}" aria-label="${fmtDate(d)}" class="${d.slice(0, 7) === iso.slice(0, 7) ? '' : 'off'}${d === today ? ' today' : ''}${d === calDate ? ' sel' : ''}${busy.has(d) ? ' busy' : ''}">${Number(d.slice(8))}</button>`).join('')}</div>`;
}
function calTimeGrid(days, entries, own, today) {
  const lines = Array.from({ length: CAL_H }, (_, h) => `<div class="line" style="top:${h * CAL_PX}px"></div>`).join('');
  const cols = days.map(date => {
    const items = entries.filter(e => e.date === date && e.type !== 'DEADLINE' && !e.allDay);
    const lanes = calLanes(items);   // overlapping entries sit side by side instead of on top of each other
    return `<div class="col ${date === today ? 'today' : ''}">${lines}${items.map((e, k) => {
      const s = toMin(e.start), en = toMin(e.end), w = 100 / lanes[k].of;
      const side = `left:calc(${lanes[k].lane * w}% + 3px);right:auto;width:calc(${w}% - 6px)`;
      return `<div class="ev ${e.type} ${own ? '' : 'other'}${e.overlap ? ' overlap' : ''}" style="top:${s / 60 * CAL_PX}px;height:${Math.max(18, (en - s) / 60 * CAL_PX)}px;${side}" data-id="${esc(e.id)}" data-date="${date}">${e.overlap ? '<i class="ov" aria-label="Overlap">!</i>' : ''}<b>${esc(e.title)}</b><br>${e.start}–${e.end}${e.repeat === 'WEEKLY' && own ? ' · weekly' : ''}${e.type === 'CLASS' && own ? ' · class' : ''}</div>`;
    }).join('')}</div>`;
  });
  return `<div class="cal big" id="cal-grid" style="grid-template-columns:56px repeat(${days.length}, minmax(${days.length === 1 ? 0 : 84}px, 1fr))">
    <div class="head">GMT+8</div>${days.map(d => `<div class="head ${d === today ? 'today' : ''}">${DAYS[isoDow(d)]}<b>${Number(d.slice(8))}</b></div>`).join('')}
    <div class="allday small muted">All-day</div>${days.map(d => `<div class="allday ${d === today ? 'today' : ''}">${entries.filter(e => (e.type === 'DEADLINE' || e.allDay) && e.date === d).map(e => `<div class="dl ${e.type}">${esc(e.title)}</div>`).join('')}</div>`).join('')}
    <div class="times">${Array.from({ length: CAL_H - 1 }, (_, h) => `<div style="top:${(h + 1) * CAL_PX}px">${String(h + 1).padStart(2, '0')}:00</div>`).join('')}</div>${cols.join('')}
    ${days.includes(today) ? '<div class="now-line" id="now-line"><span></span></div>' : ''}</div>`;
}
function calMonthGrid(iso, entries, today) {
  return `<div class="cal-month">${DAYS.map(d => `<div class="mh">${d}</div>`).join('')}${monthCells(iso, false).map(d => {
    const items = entries.filter(e => e.date === d).sort((a, b) => (a.start || '').localeCompare(b.start || ''));
    return `<button type="button" class="mc${d.slice(0, 7) === iso.slice(0, 7) ? '' : ' off'}${d === today ? ' today' : ''}" data-day="${d}" data-open="day"><b>${Number(d.slice(8))}</b>${items.slice(0, 3).map(e => `<span class="pill ${e.type}">${e.type === 'DEADLINE' || e.allDay ? '' : e.start + ' '}${esc(e.title)}</span>`).join('')}${items.length > 3 ? `<span class="more">+${items.length - 3} more</span>` : ''}</button>`;
  }).join('')}</div>`;
}
function calYearGrid(iso, busy, today) {
  const y = iso.slice(0, 4);
  return `<div class="cal-year">${MONTHS.map((name, m) => { const first = `${y}-${String(m + 1).padStart(2, '0')}-01`;
    return `<div class="card"><button type="button" class="link-btn" data-day="${first}" data-open="month">${name}</button>${miniMonthHtml(first, busy, today)}</div>`; }).join('')}</div>`;
}
/** Puts the dashed red line at the current time (the calendar uses Malaysia time, GMT+8). */
function moveNowLine() {
  const line = $('#now-line'); if (!line) { clearInterval(calTimer); return; }
  const hm = new Date(Date.now() + 8 * 3600000).toISOString().slice(11, 16);
  line.style.top = ($('.times', $('#cal-grid')).offsetTop + toMin(hm) / 60 * CAL_PX) + 'px';
  $('span', line).textContent = hm;
}
async function pageCalendar(userId) {
  const seq = ++calSeq, today = todayIso();
  if (!calDate) calDate = today;
  const who = userId ? '&user=' + encodeURIComponent(userId) : '';
  const range = (from, weeks) => api(`calendar/range?from=${from}&weeks=${weeks}${who}`);
  const y = calDate.slice(0, 4), miniFrom = monthCells(calDate, true)[0];
  const [view, mini, now] = await Promise.all([
    calView === 'year' ? range(`${y}-01-01`, 54) : calView === 'month' ? range(monthStart(calDate), 6) : range(calDate, 1),
    range(miniFrom, 7), range(today, 1)]);
  if (seq !== calSeq || !location.hash.startsWith('#/calendar')) return;   // the user already moved on
  const j = view, own = j.own;
  const busy = new Set((calView === 'year' ? view : mini).entries.map(e => e.date)), miniBusy = new Set(mini.entries.map(e => e.date));
  const days = calView === 'day' ? [calDate] : Array.from({ length: 7 }, (_, i) => addDays(mondayOf(calDate), i));
  const label = calView === 'day' ? `${DAYS[isoDow(calDate)]}, ${fmtDate(calDate)}` : calView === 'week' ? `${fmtDate(days[0])} – ${fmtDate(days[6])}`
    : calView === 'month' ? `${MONTHS[Number(calDate.slice(5, 7)) - 1]} ${y}` : y;
  const todays = now.entries.filter(e => e.date === today).sort((a, b) => (a.start || '').localeCompare(b.start || ''));
  // entries that overlap something in the shown days (Java marks them); a pair A↔B is listed once
  const ovs = [];
  if (calView === 'day' || calView === 'week') j.entries.filter(e => e.overlap && days.includes(e.date)).forEach(e => { if (!ovs.some(o => o.date === e.date && e.overlap.includes(o.title + ' ' + o.start))) ovs.push(e); });
  const oldScroll = $('#cal-grid') ? $('#cal-grid').scrollTop : null;
  main().classList.add('wide');
  main().innerHTML = `${head(own ? 'Make room for what matters' : 'Availability', own ? 'Calendar' : `${j.ownerName}’s availability`, own ? 'View your Campusly schedule together with your imported Google Calendar and Spectrum deadlines.' : '', own ? '<button class="btn" id="gcal">Import Google (.ics)</button><button class="btn" id="ics">Import Spectrum (.ics)</button><button class="btn primary" id="add">Add activity</button>' : '<a class="btn" href="#/calendar">← My calendar</a>')}
  ${own ? '' : `<div class="info">You can only see when ${esc(j.ownerName)} is busy, not what they are doing (unless they made an activity public).</div>`}
  ${own && ovs.length ? `<div class="overlap-box"><b><i class="ov">!</i> ${ovs.length} overlap${ovs.length === 1 ? '' : 's'} ${calView === 'day' ? 'on this day' : 'this week'}</b>${ovs.map(e => `<div>${DAYS[isoDow(e.date)]} ${fmtDate(e.date)} · <b>${esc(e.title)}</b> ${e.start}–${e.end} — ${esc(e.overlap)}</div>`).join('')}</div>` : ''}
  <div class="cal-layout"><aside class="cal-side">
    <div class="card"><div class="row between"><button type="button" class="link-btn" id="mprev" aria-label="Previous month">‹</button><b>${MONTHS[Number(calDate.slice(5, 7)) - 1]} ${y}</b><button type="button" class="link-btn" id="mnext" aria-label="Next month">›</button></div>${miniMonthHtml(calDate, miniBusy, today)}</div>
    <div class="card"><h3>Today’s events</h3><p class="small muted">${DAYS[isoDow(today)]}, ${fmtDate(today)}</p>${todays.map(e => `<div class="today-ev ${e.type}"><span>${e.type === 'DEADLINE' ? 'Due today' : e.allDay ? 'All day' : `${e.start}–${e.end}`}</span><b>${esc(e.title)}</b></div>`).join('') || '<p class="small muted">Nothing planned today.</p>'}</div>
  </aside><section class="cal-body">
    <div class="row between" style="margin-bottom:12px"><div class="row"><button class="btn small" id="prev" aria-label="Previous">‹</button><button class="btn small" id="this">Today</button><button class="btn small" id="next" aria-label="Next">›</button><b>${label}</b>
      <select id="cal-view" class="cal-view" aria-label="Calendar view">${['day', 'week', 'month', 'year'].map(v => `<option value="${v}" ${v === calView ? 'selected' : ''}>${v[0].toUpperCase() + v.slice(1)}</option>`).join('')}</select></div>
      <div class="legend-cal"><span>Personal</span><span class="c">Class</span><span class="t">Team</span><span class="g">Google</span>${own ? '<span class="d">Deadline</span><span class="o">Overlap</span>' : ''}</div></div>
    ${calView === 'month' ? calMonthGrid(calDate, j.entries, today) : calView === 'year' ? calYearGrid(calDate, busy, today) : calTimeGrid(days, j.entries, own, today)}
  </section></div>`;
  const show = (date, v) => { calDate = date; if (v) calView = v; pageCalendar(userId).catch(e => showError(e)); };
  const step = n => calView === 'day' ? addDays(calDate, n) : calView === 'week' ? addDays(calDate, 7 * n) : addMonths(calDate, calView === 'month' ? n : 12 * n);
  $('#prev').onclick = () => show(step(-1)); $('#next').onclick = () => show(step(1)); $('#this').onclick = () => show(today);
  $('#mprev').onclick = () => show(addMonths(calDate, -1)); $('#mnext').onclick = () => show(addMonths(calDate, 1));
  $('#cal-view').onchange = e => show(calDate, e.target.value);
  $$('[data-day]', main()).forEach(b => b.onclick = () => show(b.dataset.day, b.dataset.open || (calView === 'month' || calView === 'year' ? 'day' : null)));
  const grid = $('#cal-grid');
  clearInterval(calTimer);
  if (grid) {
    grid.scrollTop = oldScroll === null ? 7 * CAL_PX : oldScroll;
    moveNowLine();
    if (oldScroll === null && $('#now-line')) grid.scrollTop = Math.max(0, parseFloat($('#now-line').style.top) - 300);
    calTimer = setInterval(moveNowLine, 30000);
  }
  if (!own) return;
  $('#add').onclick = () => activityForm(null, calDate);
  $('#ics').onclick = icsForm;
  $('#gcal').onclick = googleForm;
  $$('.ev').forEach(el => el.onclick = () => {
    const e = j.entries.find(x => x.id === el.dataset.id && x.date === el.dataset.date);
    const kind = e.type === 'TEAM' ? 'Team event' : e.type === 'CLASS' ? 'Class (from your Spectrum timetable)' : e.type === 'GOOGLE' ? 'Google Calendar event' : 'Personal activity';
    const why = e.type === 'CLASS' ? 'Change or delete classes on the <a href="#/spectrum" data-close>Spectrum page</a>.' : e.type === 'GOOGLE' ? 'Change this event in Google Calendar, then export and import it again.' : 'Only the team host can edit this event.';
    modal(`<div class="eyebrow">${kind}</div><h2>${esc(e.title)}</h2><p>${fmtDate(e.date)} · ${e.start}–${e.end}${e.repeat === 'WEEKLY' || e.type === 'CLASS' ? ' · repeats weekly' : ''}</p>
      ${e.overlap ? `<div class="warn"><b>! </b>${esc(e.overlap)}</div>` : ''}
      <p class="small muted">Visibility: ${e.visibility === 'PUBLIC' ? 'Public (others see the title)' : 'Busy only (others see “Busy”)'}</p><div id="merr"></div>
      <div class="actions">${e.canEdit ? '<button class="btn danger" id="del">Delete</button><button class="btn primary" id="ed">Edit</button>' : `<span class="small muted">${why}</span><button class="btn" data-close>Close</button>`}</div>`, (m, close) => {
      if (!e.canEdit) return;
      $('#ed', m).onclick = () => { close(); activityForm(e); };
      $('#del', m).onclick = async () => { try { await api('calendar/deleteactivity', { id: e.id }); close(); toast('Deleted.'); pageCalendar(); } catch (err) { showError(err, $('#merr', m)); } };
    });
  });
}
/* ---- Google Calendar: the student exports an .ics file and imports it; Java reads the text ---- */
function googleForm() {
  modal(`<h2>Import Google Calendar</h2><p class="muted">Campusly reads a file that you export yourself. Importing again replaces the Google events you imported before.</p>
    <ol class="small muted g-steps"><li>On a computer, open <a href="https://calendar.google.com/calendar/u/0/r/settings/export" target="_blank" rel="noopener">Google Calendar import &amp; export ↗</a>.</li><li>Press <b>Export</b> and open the .zip file that is downloaded.</li><li>Choose the <b>.ics</b> file of your calendar here.</li></ol>
    <div class="field"><label for="gfile">Calendar file (.ics)</label><input type="file" id="gfile" accept=".ics,text/calendar"></div><div id="merr"></div>
    <div class="actions"><button class="btn danger" id="goff">Remove imported events</button><button class="btn" data-close>Close</button></div>`, (m, close) => {
    const run = async (work, msg) => { try { const r = await work(); close(); toast(msg(r)); pageCalendar(); } catch (err) { showError(err, $('#merr', m)); } };
    $('#gfile', m).onchange = e => { const f = e.target.files[0]; if (f) run(async () => api('calendar/googleimport', { text: await f.text() }), r => `${r.events} Google event${r.events === 1 ? '' : 's'} shown in your Calendar.`); };
    $('#goff', m).onclick = () => run(() => api('calendar/googleremove', {}), () => 'Imported Google events removed.');
  });
}
/** Upload a Spectrum .ics file. The browser only reads the text; Java (CourseManager) understands it. */
function icsForm() {
  modal(`<h2>Import Spectrum calendar</h2><p class="small muted">In Spectrum open <b>Calendar → Import or export calendars → Export calendar</b>, choose “All courses”, then download the .ics file and choose it here. Deadlines with a course code are added to your courses and Calendar.</p>
    <form id="icsf"><div class="field"><label>Calendar file (.ics)</label><input type="file" id="icsfile" accept=".ics,text/calendar"></div><div id="merr"></div>
    <div class="actions"><button type="button" class="btn" data-close>Cancel</button><button class="btn primary">Import</button></div></form>`, (m, close) => {
    $('#icsf', m).onsubmit = async ev => {
      ev.preventDefault();
      const f = $('#icsfile', m).files[0];
      try {
        if (!f) throw Object.assign(new Error('Choose an .ics file first.'), { type: 'No file' });
        const text = await f.text();
        if (!text.includes('BEGIN:VCALENDAR')) throw Object.assign(new Error('This is not a calendar (.ics) file.'), { type: 'Wrong file' });
        const r = await api('spectrum/import', { text }); close(); toast(r.message); pageCalendar();
      } catch (err) { showError(err, $('#merr', m)); }
    };
  });
}
function toMin(t) { return Number(t.slice(0, 2)) * 60 + Number(t.slice(3, 5)); }
/** For one day: which lane each entry uses and how many lanes its overlap group needs (side-by-side layout). */
function calLanes(items) {
  const order = items.map((e, k) => k).sort((a, b) => toMin(items[a].start) - toMin(items[b].start));
  const out = items.map(() => ({ lane: 0, of: 1 }));
  let group = [], ends = [], groupEnd = -1;
  const close = () => { group.forEach(k => { out[k].of = ends.length; }); group = []; ends = []; };
  for (const k of order) {
    const s = toMin(items[k].start), e = toMin(items[k].end);
    if (s >= groupEnd) { close(); groupEnd = -1; }
    let lane = ends.findIndex(end => end <= s);
    if (lane < 0) { lane = ends.length; ends.push(e); } else ends[lane] = e;
    out[k].lane = lane; group.push(k); groupEnd = Math.max(groupEnd, e);
  }
  close();
  return out;
}
function activityForm(e, defDate) {
  modal(`<h2>${e ? 'Edit activity' : 'Add activity'}</h2><form id="af"><div class="field"><label>Title</label><input name="title" value="${esc(e ? e.title : '')}"></div>
    <div class="form-grid"><div class="field"><label>Date</label><input type="date" name="date" value="${e ? e.date : defDate}"></div><div></div>
    <div class="field"><label>Start time</label><input type="time" name="start" value="${e ? e.start : '18:00'}"></div><div class="field"><label>End time</label><input type="time" name="end" value="${e ? e.end : '20:00'}"></div></div>
    <div class="field"><label>Visibility</label><select name="visibility"><option value="BUSY">Busy only (others see “Busy”)</option><option value="PUBLIC" ${e && e.visibility === 'PUBLIC' ? 'selected' : ''}>Public (others see the title)</option></select></div>
    <div class="form-grid"><div class="field"><label>Repeat</label><select name="repeat"><option value="NONE">Does not repeat</option><option value="WEEKLY" ${e && e.repeat === 'WEEKLY' ? 'selected' : ''}>Every week</option></select></div>
    <div class="field"><label>Repeat until (optional)</label><input type="date" name="repeatUntil" value="${e ? e.repeatUntil : ''}"></div></div><div id="merr"></div>
    <div class="actions"><button type="button" class="btn" data-close>Cancel</button><button class="btn primary">Save</button></div></form>`, (m, close) => {
    $('#af', m).onsubmit = async ev => {
      ev.preventDefault();
      try {
        const r = await api(e ? 'calendar/editactivity' : 'calendar/addactivity', { ...(e ? { id: e.id } : {}), ...formObj(ev.target) }); close();
        toast(r.overlap ? `Saved – but it overlaps ${r.overlap}. Look for the ! in your calendar.` : 'Saved.'); pageCalendar();
      }
      catch (err) { showError(err, $('#merr', m)); }
    };
  });
}
/* ================= résumé (Harvard style, ported from the harvard-resume project) ================= */
// The page keeps the résumé in RS while you type. Every change is saved by Java (resume/saveresume, about 1 s after
// you stop typing); Java answers with the Résumé check. The same "view" object draws the preview and the Word file.
const RS_KINDS = [
  { kind: 'EDU', tab: 'Education', title: 'EDUCATION', add: 'Add education' },
  { kind: 'EXP', tab: 'Experience', title: 'EXPERIENCE', add: 'Add experience' },
  { kind: 'PROJ', tab: 'Projects', title: 'PROJECTS', add: 'Add project' },
  { kind: 'SKILL', tab: 'Skills', title: 'SKILLS', add: 'Add skill group' }
];
const RS_MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
let RS = null, RS_TAB = 'contact', RS_TIMER = null, RS_CHECKS = [];

/** Same escaping as Java's TextUtil.escape, so one block fits on one '|' line. */
function rsEsc(s) { return String(s || '').replace(/\\/g, '\\\\').replace(/\|/g, '\\p').replace(/\r/g, '').replace(/\n/g, '\\n'); }
function rsData() {
  const c = RS.contact;
  const lines = [['CONTACT', c.fullName, c.email, c.phone, c.location, c.linkedin, c.website]];
  RS.entries.forEach(e => lines.push([e.kind, e.a, e.b, e.c, e.d, e.start, e.end, e.bullets.filter(b => b.trim()).join('\n')]));
  return lines.map(f => f.map(rsEsc).join('|')).join('\n');
}
function rsBlank(kind) { return { kind, a: '', b: '', c: '', d: '', start: '', end: '', bullets: kind === 'SKILL' ? [] : [''] }; }

/* ---- view: what to print, in reading order (same idea as view.ts) ---- */
function rsDate(d) {
  if (!d) return '';
  if (d === 'PRESENT') return 'Present';
  if (d.startsWith('EXPECTED ')) return 'Expected ' + rsDate(d.slice(9));
  return d.length === 7 ? `${RS_MONTHS[Number(d.slice(5, 7)) - 1]} ${d.slice(0, 4)}` : d;
}
function rsRange(s, e) { const a = rsDate(s), b = rsDate(e); return a && b ? `${a} – ${b}` : a || b; }
const rsShowUrl = u => (u || '').trim().replace(/^https?:\/\//i, '').replace(/^www\./i, '').replace(/\/+$/, '');
const rsHref = u => { const t = (u || '').trim(); return !t ? '' : /^https?:\/\//i.test(t) ? t : 'https://' + t; };
function rsView() {
  const c = RS.contact, t = s => (s || '').trim();
  const contact = [{ text: t(c.location) }, { text: t(c.email), href: t(c.email) ? 'mailto:' + t(c.email) : '' }, { text: t(c.phone) },
    { text: rsShowUrl(c.linkedin), href: rsHref(c.linkedin) }, { text: rsShowUrl(c.website), href: rsHref(c.website) }].filter(l => l.text);
  const sections = [];
  for (const k of RS_KINDS) {
    const list = RS.entries.filter(e => e.kind === k.kind);
    if (k.kind === 'SKILL') {
      const rows = list.map(g => ({ label: t(g.a), items: t(g.b) })).filter(r => r.items);
      if (rows.length) sections.push({ kind: 'skills', title: k.title, rows });
      continue;
    }
    const entries = list.map(e => {
      const bullets = e.bullets.map(t).filter(Boolean);
      if (k.kind === 'EDU') return { heading: { left: t(e.a), right: t(e.c) }, sub: { left: t(e.b), right: rsRange(e.start, e.end) }, lines: [t(e.d) ? 'GPA: ' + t(e.d) : '', ...bullets].filter(Boolean), bullets: [] };
      if (k.kind === 'EXP') return { heading: { left: t(e.a), right: t(e.c) }, sub: { left: t(e.b), right: rsRange(e.start, e.end) }, lines: [], bullets };
      return { heading: { left: t(e.a), leftExtra: t(e.b) || undefined, right: rsDate(e.start) }, sub: t(e.c) ? { left: rsShowUrl(e.c), right: '', href: rsHref(e.c) } : undefined, lines: [], bullets };
    }).filter(v => v.heading.left || (v.sub && v.sub.left));
    if (entries.length) sections.push({ kind: 'entries', title: k.title, entries });   // empty sections are left out
  }
  return { name: t(c.fullName), contact, sections };
}
function rsPaperHtml(v) {
  const entry = e => `<div class="rs-entry"><div class="rs-row"><span><strong>${esc(e.heading.left)}</strong>${e.heading.leftExtra ? ` | <em>${esc(e.heading.leftExtra)}</em>` : ''}</span>${e.heading.right ? `<span>${esc(e.heading.right)}</span>` : ''}</div>
    ${e.sub && (e.sub.left || e.sub.right) ? `<div class="rs-row"><em>${esc(e.sub.left)}</em>${e.sub.right ? `<span>${esc(e.sub.right)}</span>` : ''}</div>` : ''}
    ${e.lines.map(l => `<p class="rs-line">${esc(l)}</p>`).join('')}${e.bullets.length ? `<ul class="rs-bullets">${e.bullets.map(b => `<li>${esc(b)}</li>`).join('')}</ul>` : ''}</div>`;
  return `<h1 class="rs-name${v.name ? '' : ' rs-empty'}">${esc(v.name || 'Your Name')}</h1>
    <p class="rs-contact">${v.contact.length ? v.contact.map(c => esc(c.text)).join(' | ') : '<span class="rs-empty">City, Country | email | phone | linkedin.com/in/you</span>'}</p>
    ${v.sections.map(s => `<section class="rs-section"><h2 class="rs-heading">${s.title}</h2>${s.kind === 'skills' ? s.rows.map(r => `<p class="rs-line">${r.label ? `<strong>${esc(r.label)}: </strong>` : ''}${esc(r.items)}</p>`).join('') : s.entries.map(entry).join('')}</section>`).join('')}`;
}

const RS_SAMPLE = {
  EDU: [{ heading: { left: 'Universiti Malaya', right: 'Kuala Lumpur, Malaysia' }, sub: { left: 'Bachelor of Computer Science', right: 'Sep 2026 – Expected Jul 2030' }, lines: ['GPA: 3.80', 'Relevant coursework: Fundamentals of Programming, Computer Systems and Organization'], bullets: [] }],
  EXP: [{ heading: { left: 'Student Society', right: 'Kuala Lumpur, Malaysia' }, sub: { left: 'Event Committee Member', right: 'Oct 2026 – Present' }, lines: [], bullets: ['Organised a coding workshop for 60 first-year students', 'Designed posters and managed sign-ups with a team of 5'] },
    { heading: { left: 'Campus Cafe', right: 'Petaling Jaya, Malaysia' }, sub: { left: 'Part-time Barista', right: 'Jan 2026 – Aug 2026' }, lines: [], bullets: ['Served up to 80 customers per shift and trained 2 new staff'] }],
  PROJ: [{ heading: { left: 'Campusly – Student Service Hub', leftExtra: 'Java, JavaScript', right: 'Dec 2026' }, lines: [], bullets: ['Built a web app with a Java backend, plain arrays and text files', 'Connected an AI assistant that answers from campus data'] }],
  SKILL: [{ label: 'Languages', items: 'Java, Python, JavaScript' }, { label: 'Tools', items: 'Git, Figma, VS Code' }, { label: 'Spoken', items: 'English, Malay, Mandarin' }]
};
/** The sections the student has not filled in yet, shown in grey on the preview only. */
function rsSampleHtml(v) {
  const missing = RS_KINDS.filter(k => !v.sections.some(s => s.title === k.title));
  return missing.length ? `<div class="rs-sample" aria-hidden="true">${rsPaperHtml({ name: 'x', contact: [], sections: missing.map(k => k.kind === 'SKILL' ? { kind: 'skills', title: k.title, rows: RS_SAMPLE.SKILL } : { kind: 'entries', title: k.title, entries: RS_SAMPLE[k.kind] }) }).replace(/^[\s\S]*?<\/p>/, '')}<p class="rs-tip">Grey text is only an example. It disappears when you fill in that section and is never downloaded.</p></div>` : '';
}
/* ---- editor ---- */
function rsField(label, path, value, attrs = '') { return `<div class="field"><label>${label}</label><input data-p="${path}" value="${esc(value)}" ${attrs}></div>`; }
function rsEndField(i, e, allow) {   // allow: 'PRESENT' (jobs) or 'EXPECTED' (studies)
  const mode = e.end === 'PRESENT' ? 'PRESENT' : e.end.startsWith('EXPECTED ') ? 'EXPECTED' : 'DATE';
  const month = mode === 'EXPECTED' ? e.end.slice(9) : mode === 'DATE' ? e.end : '';
  return `<div class="field"><label>End</label><div class="rs-end"><select data-endmode="${i}"><option value="DATE">Date</option><option value="${allow}" ${mode === allow ? 'selected' : ''}>${allow === 'PRESENT' ? 'Present' : 'Expected'}</option></select>
    <input type="month" data-endmonth="${i}" value="${esc(month)}" ${mode === 'PRESENT' ? 'disabled' : ''}></div></div>`;
}
function rsBullets(i, e, label) {
  return `<div class="field"><label>${label}</label><div class="rs-bl">${e.bullets.map((b, k) => `<div class="rs-b"><span class="dot">•</span><textarea rows="2" data-b="${i}.${k}" placeholder="${e.kind === 'EDU' ? 'Relevant coursework: …' : 'Built … / Led … / Designed …'}">${esc(b)}</textarea>
    ${e.kind === 'EDU' ? '' : `<button type="button" class="btn small" data-polish="${i}.${k}" title="AI rewrites this bullet with an action verb – it never adds facts">${icon('spark').replace('<svg', '<svg width="14" height="14"')}AI</button>`}
    <button type="button" class="x" data-delb="${i}.${k}" title="Remove">×</button></div>`).join('')}
    ${e.bullets.length < 8 ? `<button type="button" class="link-btn" data-addb="${i}">+ Add ${e.kind === 'EDU' ? 'line' : 'bullet'}</button>` : ''}</div></div>`;
}
function rsEntryCard(e, i, n, pos) {
  const head = `<div class="row between rs-card-head"><b>${esc(e.a || 'New entry')}</b><div class="row"><button type="button" class="btn small" data-up="${i}" ${pos === 0 ? 'disabled' : ''}>↑</button><button type="button" class="btn small" data-down="${i}" ${pos === n - 1 ? 'disabled' : ''}>↓</button><button type="button" class="btn small danger" data-dele="${i}">Remove</button></div></div>`;
  let body = '';
  if (e.kind === 'EDU') body = `<div class="form-grid">${rsField('Institution', i + '.a', e.a, 'placeholder="Universiti Malaya"')}${rsField('Location', i + '.c', e.c, 'placeholder="Kuala Lumpur, Malaysia"')}</div>
    ${rsField('Degree and major', i + '.b', e.b, 'placeholder="Bachelor of Computer Science (Software Engineering)"')}
    <div class="form-grid">${rsField('Start', i + '.start', e.start, 'type="month"')}${rsEndField(i, e, 'EXPECTED')}</div>${rsField('GPA (optional)', i + '.d', e.d, 'placeholder="3.72 / 4.00"')}${rsBullets(i, e, 'Details (coursework, awards)')}`;
  else if (e.kind === 'EXP') body = `<div class="form-grid">${rsField('Organisation', i + '.a', e.a, 'placeholder="Grab"')}${rsField('Location', i + '.c', e.c, 'placeholder="Kuala Lumpur"')}</div>
    ${rsField('Role', i + '.b', e.b, 'placeholder="Software Engineering Intern"')}<div class="form-grid">${rsField('Start', i + '.start', e.start, 'type="month"')}${rsEndField(i, e, 'PRESENT')}</div>${rsBullets(i, e, 'What you did')}`;
  else if (e.kind === 'PROJ') body = `<div class="form-grid">${rsField('Project name', i + '.a', e.a, 'placeholder="Campusly"')}${rsField('Date', i + '.start', e.start, 'type="month"')}</div>
    ${rsField('Tech stack', i + '.b', e.b, 'placeholder="Java, JavaScript, Figma"')}${rsField('Link (optional)', i + '.c', e.c, 'placeholder="github.com/you/project"')}${rsBullets(i, e, 'What it does / what you built')}`;
  else body = `<div class="form-grid">${rsField('Group name', i + '.a', e.a, 'placeholder="Languages"')}${rsField('Items (comma separated)', i + '.b', e.b, 'placeholder="Java, Python, SQL"')}</div>`;
  return `<div class="card rs-card">${head}${body}</div>`;
}
function rsEditorHtml() {
  if (RS_TAB === 'contact') {
    const c = RS.contact;
    return `<div class="card rs-card"><div class="form-grid">${rsField('Full name', 'c.fullName', c.fullName)}${rsField('Email', 'c.email', c.email, 'type="email"')}
      ${rsField('Phone', 'c.phone', c.phone, 'placeholder="+60 12-345 6789"')}${rsField('Location', 'c.location', c.location, 'placeholder="Kuala Lumpur, Malaysia"')}
      ${rsField('LinkedIn', 'c.linkedin', c.linkedin, 'placeholder="linkedin.com/in/your-name"')}${rsField('GitHub or portfolio', 'c.website', c.website, 'placeholder="github.com/your-name"')}</div></div>`;
  }
  const k = RS_KINDS.find(x => x.kind === RS_TAB);
  const idx = RS.entries.map((e, i) => e.kind === RS_TAB ? i : -1).filter(i => i >= 0);
  return idx.map((i, pos) => rsEntryCard(RS.entries[i], i, idx.length, pos)).join('') + `<button type="button" class="btn block" data-adde="${RS_TAB}">+ ${k.add}</button>`;
}
function rsChecksHtml() {
  const errs = RS_CHECKS.filter(c => c.severity === 'error').length, warns = RS_CHECKS.length - errs;
  return `<div class="row between"><b>Résumé check</b><span class="small ${errs ? '' : 'muted'}" style="${errs ? 'color:var(--red)' : ''}">${RS_CHECKS.length ? `${errs} to fix · ${warns} suggestion${warns === 1 ? '' : 's'}` : '✓ Looks good'}</span></div>
    ${RS_CHECKS.map(c => `<div class="rs-check ${c.severity}"><b>${c.severity === 'error' ? '!' : 'i'}</b><span><span class="muted small">${esc(c.where)}</span><br>${esc(c.message)}</span></div>`).join('')}`;
}

async function pageResume() {
  const j = await api('resume/getresume');
  RS_CHECKS = j.checks || [];
  RS = j.resume ? { contact: j.resume, entries: j.resume.entries.map(e => ({ ...e, bullets: e.kind === 'SKILL' ? [] : e.bullets.length ? e.bullets : [''] })) }
    : { contact: { fullName: ME.name || '', email: ME.email || '', phone: '', location: '', linkedin: '', website: '' },
        entries: [{ ...rsBlank('EDU'), a: ME.university || '', b: ME.courseYear || '' }, rsBlank('EXP'), { ...rsBlank('SKILL'), a: 'Skills', b: ME.skills || '' }] };
  main().innerHTML = `${head('Résumé builder · Harvard style', 'Your experience. A stronger first impression.', 'One clean A4 page that recruiters and ATS software can read. You write the facts; the AI only polishes wording and never invents anything.',
    '<button class="btn" id="pdf">Download PDF</button><button class="btn primary" id="docx">Download Word</button>')}
  <div class="rs-layout"><div class="rs-editor"><div class="chips" id="rstabs">${[['contact', 'Contact'], ...RS_KINDS.map(k => [k.kind, k.tab])].map(([k, l]) => `<button type="button" class="chip ${RS_TAB === k ? 'active' : ''}" data-tab="${k}">${l}</button>`).join('')}</div>
    <div id="rsed" style="margin-top:14px"></div><div id="err"></div><p class="small muted" id="rssave" style="margin-top:8px">Saved by Java to resumes.txt and resume_entries.txt while you type.</p></div>
    <div class="rs-side"><div class="rs-preview"><div class="paper" id="rspaper"></div></div><div class="card rs-checks" id="rschecks"></div></div></div>`;
  const fit = () => { const p = $('#rspaper'); if (!p) return; p.style.zoom = 1; p.style.zoom = Math.min(1, p.parentElement.clientWidth / p.offsetWidth).toFixed(3); };
  const draw = () => { const v = rsView(); $('#rspaper').innerHTML = rsPaperHtml(v) + rsSampleHtml(v); fit(); };
  window.onresize = fit;   // the A4 sheet always fits the column (real size again when printed)
  const drawEditor = () => { $('#rsed').innerHTML = rsEditorHtml(); bind(); };
  const drawChecks = () => { $('#rschecks').innerHTML = rsChecksHtml(); };
  const save = () => {
    clearTimeout(RS_TIMER); $('#rssave').textContent = 'Saving…';
    RS_TIMER = setTimeout(async () => {
      try { const r = await api('resume/saveresume', { data: rsData() }); RS_CHECKS = r.checks; drawChecks(); $('#err').innerHTML = ''; if ($('#rssave')) $('#rssave').textContent = `Saved · about ${r.lines} of 58 lines on one A4 page`; }
      catch (err) { showError(err, $('#err')); if ($('#rssave')) $('#rssave').textContent = 'Not saved – see the message above.'; }
    }, 900);
  };
  const changed = (redrawEditor) => { draw(); if (redrawEditor) drawEditor(); save(); };
  const bp = s => s.split('.').map(Number);
  function bind() {
    $$('#rsed [data-p]').forEach(inp => inp.oninput = () => {
      const [i, key] = inp.dataset.p.split('.');
      if (i === 'c') RS.contact[key] = inp.value; else RS.entries[Number(i)][key] = inp.value;
      if (key === 'a') { const h = inp.closest('.rs-card')?.querySelector('.rs-card-head b'); if (h) h.textContent = inp.value || 'New entry'; }
      changed(false);
    });
    $$('#rsed [data-endmode]').forEach(sel => sel.onchange = () => {
      const i = Number(sel.dataset.endmode), month = $(`[data-endmonth="${i}"]`).value;
      RS.entries[i].end = sel.value === 'PRESENT' ? 'PRESENT' : sel.value === 'EXPECTED' ? (month ? 'EXPECTED ' + month : '') : month;
      changed(true);
    });
    $$('#rsed [data-endmonth]').forEach(inp => inp.oninput = () => {
      const i = Number(inp.dataset.endmonth), mode = $(`[data-endmode="${i}"]`).value;
      RS.entries[i].end = inp.value ? (mode === 'EXPECTED' ? 'EXPECTED ' + inp.value : inp.value) : '';
      changed(false);
    });
    $$('#rsed [data-b]').forEach(t => t.oninput = () => { const [i, k] = bp(t.dataset.b); RS.entries[i].bullets[k] = t.value.replace(/\n/g, ' '); changed(false); });
    $$('#rsed [data-addb]').forEach(b => b.onclick = () => { RS.entries[Number(b.dataset.addb)].bullets.push(''); changed(true); });
    $$('#rsed [data-delb]').forEach(b => b.onclick = () => { const [i, k] = bp(b.dataset.delb); RS.entries[i].bullets.splice(k, 1); changed(true); });
    $$('#rsed [data-adde]').forEach(b => b.onclick = () => { RS.entries.push(rsBlank(b.dataset.adde)); changed(true); });
    $$('#rsed [data-dele]').forEach(b => b.onclick = async () => { if (await confirmBox('Remove this entry?', 'It disappears from your résumé.', 'Remove', true)) { RS.entries.splice(Number(b.dataset.dele), 1); changed(true); } });
    const move = (i, dir) => {   // swap with the previous / next entry of the same kind
      const same = RS.entries.map((e, x) => e.kind === RS.entries[i].kind ? x : -1).filter(x => x >= 0), p = same.indexOf(i), o = same[p + dir];
      if (o === undefined) return; [RS.entries[i], RS.entries[o]] = [RS.entries[o], RS.entries[i]]; changed(true);
    };
    $$('#rsed [data-up]').forEach(b => b.onclick = () => move(Number(b.dataset.up), -1));
    $$('#rsed [data-down]').forEach(b => b.onclick = () => move(Number(b.dataset.down), 1));
    $$('#rsed [data-polish]').forEach(b => b.onclick = async () => {
      const [i, k] = bp(b.dataset.polish), e = RS.entries[i], text = (e.bullets[k] || '').trim();
      if (!text) { toast('Write the bullet first – the AI only rewrites what you wrote.'); return; }
      b.disabled = true; b.textContent = '…';
      try {
        const r = (await api('resume/polish', { bullet: text, context: [e.b, e.a].filter(Boolean).join(' at ') })).result;
        modal(`<h2>Polished bullet</h2><p class="small muted">Before</p><div class="rs-before">${esc(text)}</div><p class="small muted" style="margin-top:12px">After ${r.fromAI ? '(AI)' : '(Java tidy-up – AI unavailable)'}</p>
          <textarea id="pol" rows="3" style="width:100%">${esc(r.text)}</textarea>${r.note ? `<div class="warn">${esc(r.note)}</div>` : ''}<p class="small muted">Check that every fact is still true. Nothing was added.</p>
          <div class="actions"><button class="btn" data-close>Keep mine</button><button class="btn primary" id="use">Use this</button></div>`, (m, close) => {
          $('#use', m).onclick = () => { e.bullets[k] = $('#pol', m).value.replace(/\n/g, ' ').trim(); close(); changed(true); };
        });
      } catch (err) { showError(err, $('#err')); }
      finally { b.disabled = false; }
    });
  }
  $$('#rstabs [data-tab]').forEach(b => b.onclick = () => { RS_TAB = b.dataset.tab; $$('#rstabs .chip').forEach(x => x.classList.toggle('active', x === b)); drawEditor(); });
  $('#pdf').onclick = () => {   // the print stylesheet shows only the A4 paper -> "Save as PDF"
    const errs = RS_CHECKS.filter(c => c.severity === 'error');
    if (errs.length) toast(`Heads-up: ${errs.length} thing${errs.length === 1 ? '' : 's'} to fix in the Résumé check.`);
    document.body.classList.add('print-resume'); setTimeout(() => { window.print(); document.body.classList.remove('print-resume'); }, 50);
  };
  $('#docx').onclick = async () => {
    try {
      const docx = await import('./dist/resume-docx.js?t=' + RX_TS);
    const blob = await docx.resumeDocxBlob(rsView());
      const a = document.createElement('a'); a.href = URL.createObjectURL(blob);
      a.download = ((RS.contact.fullName || 'resume').trim().replace(/[^\w\- ]+/g, '').replace(/\s+/g, '_') || 'resume') + '_Resume.docx';
      document.body.appendChild(a); a.click(); a.remove(); setTimeout(() => URL.revokeObjectURL(a.href), 4000);
      toast('Word file downloaded.');
    } catch (err) { showError({ type: 'LoadError', message: 'Could not build the Word file: ' + err.message }, $('#err')); }
  };
  draw(); drawEditor(); drawChecks();
  if (!j.resume) save();   // first visit: save the prefilled draft so the check runs
}

/* ================= campus assistant ================= */
const GREETING = 'What can I help with?';
function chatBubble(m) { return `<div class="msg ${m.role}">${m.note ? `<span class="note">${esc(m.note)}</span>` : ''}${esc(m.text)}</div>`; }
async function loadChat(box) {
  const j = await api('assistant/history');
  box.innerHTML = j.messages.length ? j.messages.map(chatBubble).join('') : `<div class="msg AI">${GREETING} Ask me about campus services, competitions, teams, second-hand items or your Spectrum deadlines.</div>`;
  box.scrollTop = box.scrollHeight;
}
async function sendChat(box, input) {
  const q = input.value.trim(); if (!q || $('#typing', box)) return;   // one question at a time
  input.value = ''; box.insertAdjacentHTML('beforeend', chatBubble({ role: 'USER', text: q }) + '<div class="msg AI" id="typing">…</div>'); box.scrollTop = box.scrollHeight;
  try {
    const r = await api('assistant/ask', { q });
    $('#typing', box).outerHTML = chatBubble({ role: 'AI', text: r.reply, note: r.note || '' }) + (r.type === 'NoInfoFoundException' ? ticketBtn : '');
    bindTicket(box, q);
  } catch (e) { $('#typing', box).outerHTML = `<div class="msg AI">${errorHtml(e)}</div>`; }
  box.scrollTop = box.scrollHeight;
}
/* question tickets: for questions the assistant cannot answer */
const ticketBtn = '<button type="button" class="btn small primary ticket-btn">Send a question ticket</button>';
function bindTicket(el, q, done) { const b = $$('.ticket-btn', el).pop(); if (b && !b.onclick) b.onclick = () => askTicket(q, done); }
function askTicket(q, done) {
  modal(`<h2>Send a question ticket</h2><p class="muted">The Admin will answer it. You will see the reply under “My tickets” on the assistant page.</p>
    <form id="tk"><div class="field"><label for="tk-q">Your question</label><textarea id="tk-q" name="q" maxlength="300">${esc(q)}</textarea></div><div id="terr"></div>
    <div class="actions"><button type="button" class="btn" data-close>Cancel</button><button class="btn primary">Send ticket</button></div></form>`, (m, close) => {
    $('#tk', m).onsubmit = async e => { e.preventDefault(); try { const j = await api('assistant/ticket', { q: $('#tk-q', m).value }); close(); toast('Ticket ' + j.id + ' sent to the Admin.'); if (done) done(); } catch (err) { showError(err, $('#terr', m)); } };
  });
}
async function showTickets() {
  const j = await api('assistant/tickets');
  modal(`<h2>My tickets</h2><div class="stack ticket-list">${j.tickets.map(t => `<div class="card"><div class="row between"><b>${esc(t.question)}</b>${badge(t.status)}</div><p class="small muted">${t.id} · sent ${fmtDate(t.created)}</p>${t.answer ? `<p class="ticket-answer">${esc(t.answer)}</p>` : '<p class="small muted">Waiting for the Admin.</p>'}</div>`).join('') || '<p class="muted">You have not sent any tickets yet.</p>'}</div>
    <div class="actions"><button class="btn" id="tk-new">New ticket</button><button class="btn primary" data-close>Close</button></div>`, (m, close) => { $('#tk-new', m).onclick = () => { close(); askTicket(''); }; });
}
async function pageAssistant() {
  $$('.chatpop').forEach(x => x.remove());
  const m = main(); m.classList.add('assist-main');
  m.innerHTML = `<aside class="assist-side"><div class="row between"><h3>History</h3><button class="link-btn" id="clear">Clear</button></div><div class="assist-list" id="hist"></div>${ME.role === 'ADMIN' ? '' : '<button type="button" class="btn small" id="my-tickets">My tickets</button>'}</aside>
  <section class="assist-stage"><div class="assist-talk"><div class="assist-figure planet" id="figure" data-color="#FF5A1F"></div><div class="speech-box"><div class="speech" id="speech" aria-live="polite" tabindex="0">${GREETING}</div></div></div>
    <form class="assist-input" id="ask"><input id="q" placeholder="Type your message…" maxlength="300" autocomplete="off" aria-label="Your message"><button class="btn primary">Send</button></form>
    <p class="small muted assist-note">${AI_ON ? 'Answers come from the UM and hackathon FAQ first. General AI answers are marked.' : 'AI key not set – Campusly shows its saved answers directly.'} Emails, student IDs and other people’s deadlines are never shared.</p></section>`;
  const speech = $('#speech'), input = $('#q'), figure = $('#figure');
  let pairs = [], busy = false;
  addPlanets([figure]);
  const say = html => { speech.innerHTML = html; speech.scrollTop = 0; };
  const answer = p => (p.note ? `<span class="note">${esc(p.note)}</span>` : '') + esc(p.a).replace(/\*\*(.+?)\*\*/g, '<b>$1</b>');
  const cannot = p => ME.role === 'ADMIN' ? '' : `<div class="ticket-row">${p.ticket ? ticketBtn : '<button type="button" class="link-btn small ticket-btn">Not what you need? Send a question ticket</button>'}</div>`;
  if ($('#my-tickets')) $('#my-tickets').onclick = () => showTickets().catch(showError);
  const draw = on => {
    $('#hist', m).innerHTML = pairs.map((p, i) => `<button type="button" data-i="${i}" class="${i === on ? 'on' : ''}"><span>${esc(p.a)}</span><b>${esc(p.q)}</b></button>`).reverse().join('') || `<p class="small muted">${GREETING}</p>`;
    $$('#hist button', m).forEach(b => b.onclick = () => { if (busy) return; const i = Number(b.dataset.i); say(`<span class="asked">${esc(pairs[i].q)}</span>${answer(pairs[i])}`); draw(i); });
  };
  const load = async () => {
    const j = await api('assistant/history'); pairs = [];
    j.messages.forEach(x => { if (x.role === 'USER') pairs.push({ q: x.text, a: '' }); else if (pairs.length) { pairs[pairs.length - 1].a = x.text; pairs[pairs.length - 1].note = x.note; } });
    if (m.isConnected) draw(-1);
  };
  $('#ask').onsubmit = async e => {
    e.preventDefault();
    const q = input.value.trim(); if (!q || busy) return;
    busy = true; input.value = ''; figure.classList.add('thinking'); say('<span class="dots"><i></i><i></i><i></i></span>');
    try {
      const r = await api('assistant/ask', { q }), p = { q, a: r.reply, note: r.note || '', ticket: r.type === 'NoInfoFoundException' };
      pairs.push(p); say(answer(p) + cannot(p)); bindTicket(speech, q); if (m.isConnected) draw(pairs.length - 1);
    } catch (err) { say(errorHtml(err)); input.value = q; }
    busy = false; figure.classList.remove('thinking');
  };
  $('#clear').onclick = async () => { if (await confirmBox('Clear chat history?', 'Your saved conversation will be deleted.', 'Clear', true)) { try { await api('assistant/clear', {}); say(GREETING); await load(); } catch (e) { showError(e); } } };
  await load();
  input.focus();
}
function toggleChatPopup() {
  const old = $('.chatpop'); if (old) { old.remove(); return; }
  const p = document.createElement('div'); p.className = 'chatpop';
  p.innerHTML = `<header><b>Campus AI</b><div class="row"><a class="small" href="#/assistant" id="full">Open full page</a><button class="link-btn" id="x" aria-label="Close chat">✕</button></div></header>
    <div class="chat"></div><div class="chat-input"><input placeholder="Ask a question…" maxlength="300"><button class="btn primary small">Send</button></div>`;
  document.body.appendChild(p);
  const box = $('.chat', p), input = $('input', p);
  loadChat(box).catch(e => { box.innerHTML = errorHtml(e); });
  $('#x', p).onclick = () => p.remove(); $('#full', p).onclick = () => p.remove();
  $('button.primary', p).onclick = () => sendChat(box, input); input.onkeydown = e => { if (e.key === 'Enter') sendChat(box, input); };
  input.focus();
}

/* ================= profile & settings ================= */
async function pageProfile() {
  await loadMe();
  const u = ME;
  main().innerHTML = `${head('', u.profileComplete ? 'Profile & settings' : 'Complete your profile', u.profileComplete ? 'Your student profile' : 'Add your name, student ID, skills and availability to host or join a team.')}
  <div class="card" style="margin-bottom:20px"><div class="row between"><b>Profile ${u.profilePercent}% complete</b><span class="small muted">${esc(u.email)}</span></div><div class="progress"><div style="width:${u.profilePercent}%"></div></div></div>
  <div class="grid main-side"><form class="card" id="f"><div class="form-grid">
    <div class="field"><label>Full name</label><input name="name" value="${esc(u.name)}"></div>
    <div class="field"><label>Student ID · private</label><input name="studentId" value="${esc(u.studentId)}" placeholder="24001234"></div>
    <div class="field"><label>University</label><input name="university" value="${esc(u.university || 'Universiti Malaya')}"></div>
    <div class="field"><label>Faculty</label><input name="faculty" value="${esc(u.faculty)}"></div>
    <div class="field"><label>Course / year</label><input name="courseYear" value="${esc(u.courseYear)}" placeholder="Computer Science · Year 2"></div>
    <div class="field"><label>Availability (what teammates can see)</label><input name="availability" value="${esc(u.availability)}" placeholder="Weekday evenings"></div>
    <div class="field full"><label>Skills (comma separated)</label><input name="skills" value="${esc(u.skills)}" placeholder="UI/UX design, Figma, React"></div>
    <div class="field full"><label>Experience</label><textarea name="experience">${esc(u.experience)}</textarea></div>
    <div class="field full"><label>Honours &amp; awards</label><textarea name="honours">${esc(u.honours)}</textarea></div></div>
    <div id="err"></div><div class="row"><button class="btn primary">Save profile →</button><a class="btn" href="#/resume">Build my résumé</a></div></form>
    <div><form class="card" id="pw"><h3>Change password</h3><div class="field"><label>Current password</label><input type="password" name="current"></div>
      <div class="field"><label>New password</label><input type="password" name="new"></div><div id="perr"></div><button class="btn">Change password</button></form>
      <div class="card"><h3>Make yourself comfortable</h3><p class="small muted">Your student ID is never shown to other students. Your email is only shown to people in your teams.</p><button class="btn danger" id="lo">Log out</button></div></div></div>`;
  $('#f').onsubmit = async e => {
    e.preventDefault();
    try { await api('profile/save', formObj(e.target)); await loadMe(); if (HOST_NEXT && ME.profileComplete) { toast('Profile saved. Now host your team!'); location.hash = '#/teams/host'; return; } toast(ME.profileComplete ? 'Profile saved.' : 'Profile saved. Still missing: ' + missingProfile().join(', ') + '.'); route(); } catch (err) { showError(err, $('#err')); }
  };
  $('#pw').onsubmit = async e => {
    e.preventDefault();
    try { await api('profile/password', formObj(e.target)); e.target.reset(); toast('Password changed.'); $('#perr').innerHTML = ''; } catch (err) { showError(err, $('#perr')); }
  };
  $('#lo').onclick = logout;
}

/* ================= admin ================= */
async function adminOverview() {
  const d = await api('admin/overview');
  const stat = (n, l) => `<div class="card"><div class="price">${n}</div><span class="muted">${l}</span></div>`;
  main().innerHTML = `${head('Admin', 'Overview', 'Everything happening on Campusly.', '<a class="btn primary" href="#/admin/report">Generate report</a>')}
  <div class="grid three">${stat(d.students, 'Students')}${stat(d.openTeams, 'Open teams')}${stat(d.lostOpen, 'Lost & found not returned')}${stat(d.forSale, 'Items for sale')}${stat(d.pendingRequests, 'Pending join requests')}
    ${stat(d.classes, 'Weekly classes in timetables')}${stat(d.unverified, 'Unverified competitions')}${stat(d.aiToday + ' / ' + d.aiTotal, 'AI replies today / total')}</div>`;
}
async function adminPosts() {
  let type = 'ALL';
  main().innerHTML = `${head('Admin', 'Posts', 'View and delete any post.')}<div class="chips" id="types">${['ALL', 'TEAM', 'LOST', 'FOUND', 'SALE'].map(t => `<button class="chip ${t === 'ALL' ? 'active' : ''}" data-t="${t}">${t === 'ALL' ? 'All' : t.charAt(0) + t.slice(1).toLowerCase()}</button>`).join('')}</div><div id="err"></div><div class="card" style="margin-top:16px;padding:8px 12px" id="list"></div>`;
  const load = async (q = '') => {
    const j = await api(`admin/posts?type=${type}&q=${encodeURIComponent(q)}`);
    $('#list').innerHTML = `<table class="table"><tr><th>ID</th><th>Type</th><th>Title</th><th>Posted by</th><th>Date</th><th>Status</th><th></th></tr>${j.posts.map(p => `<tr><td>${p.id}</td><td>${badge(p.type)}</td><td>${esc(p.title)}</td><td>${esc(p.ownerName)}</td><td>${p.createdDate}</td><td>${badge(p.status)}</td><td><button class="btn small danger" data-del="${p.id}" data-title="${esc(p.title)}">Delete</button></td></tr>`).join('')}</table>`;
    $$('[data-del]').forEach(b => b.onclick = async () => {
      if (!await confirmBox(`Delete post ${b.dataset.del} “${b.dataset.title}”?`, 'This cannot be undone.', 'Delete', true)) return;
      try { await api('admin/deletepost', { id: b.dataset.del }); toast('Post deleted.'); load(); } catch (e) { showError(e, $('#err')); }
    });
  };
  $$('#types .chip').forEach(c => c.onclick = () => { $$('#types .chip').forEach(x => x.classList.remove('active')); c.classList.add('active'); type = c.dataset.t; load(); });
  pageSearch = q => load(q);
  load();
}
async function adminUsers() {
  const j = await api('admin/users');
  main().innerHTML = `${head('Admin', 'Users', 'All accounts. Locked accounts can be unlocked here.')}<div id="err"></div><div class="card" style="padding:8px 12px"><table class="table"><tr><th>User ID</th><th>Student ID</th><th>Name</th><th>Email</th><th>Role</th><th>Faculty</th><th>Status</th><th></th></tr>
    ${j.users.map(u => `<tr><td>${u.id}</td><td>${esc(u.studentId || '—')}</td><td>${esc(u.name)}</td><td>${esc(u.email)}</td><td>${u.role}</td><td>${esc(u.faculty || '—')}</td>
      <td>${u.locked ? '<span class="badge" style="background:var(--red-bg);color:var(--red)">Locked</span> <button class="btn small" data-un="' + u.id + '">Unlock</button>' : badge('FORMED', 'Active')}</td>
      <td>${u.role === 'ADMIN' ? '<button class="btn small" disabled title="The Admin account cannot be deleted.">Delete</button>' : `<button class="btn small danger" data-del="${u.id}">Delete</button>`}</td></tr>`).join('')}</table></div>`;
  $$('[data-un]').forEach(b => b.onclick = async () => { try { await api('admin/unlock', { id: b.dataset.un }); toast('Unlocked.'); route(); } catch (e) { showError(e, $('#err')); } });
  $$('[data-del]').forEach(b => b.onclick = async () => {
    if (!await confirmBox(`Delete user ${b.dataset.del}?`, 'Only the account is deleted; their posts stay.', 'Delete', true)) return;
    try { await api('admin/deleteuser', { id: b.dataset.del }); toast('User deleted.'); route(); } catch (e) { showError(e, $('#err')); }
  });
}
async function adminFaq() {
  const j = await api('admin/faq');
  main().innerHTML = `${head('Admin', 'Campus FAQ', `Your own entries come first; the assistant also searches ${j.guideCount || 0} built-in UM and hackathon questions.`, '<button class="btn primary" id="add">Add entry</button>')}<div id="err"></div>
  <div class="stack">${j.entries.map((e, i) => `<div class="card"><div class="row between"><div>${tags(e.keywords)}${e.sample ? '<span class="badge applicant">Sample – replace with official UM text</span>' : ''}</div><button class="btn small danger" data-del="${i + 1}">Delete</button></div><p style="margin-top:8px">${esc(e.answer)}</p></div>`).join('')}</div>`;
  $('#main').insertAdjacentHTML('beforeend', `<h2 style="margin:28px 0 12px">Built-in questions</h2><form id="gs" class="team-bar"><div class="field"><input id="gq" placeholder="Search the built-in questions…" aria-label="Search the built-in questions"></div><button class="btn">Search</button></form><div id="gl" class="stack"></div>`);
  $('#gs').onsubmit = async e => { e.preventDefault(); try { const g = await api('admin/guide?q=' + encodeURIComponent($('#gq').value)); $('#gl').innerHTML = g.entries.map(x => `<div class="card"><b>Q${x.number}. ${esc(x.question)}</b><p class="ticket-answer">${esc(x.answer)}</p></div>`).join('') || '<p class="muted">No built-in question matches.</p>'; } catch (err) { showError(err, $('#err')); } };
  $('#add').onclick = () => modal(`<h2>Add FAQ entry</h2><form id="ff"><div class="field"><label>Keywords (comma separated)</label><input name="keywords" placeholder="scholarship, biasiswa"></div>
      <div class="field"><label>Answer (copied from an official UM page)</label><textarea name="answer"></textarea></div><div id="merr"></div><div class="actions"><button type="button" class="btn" data-close>Cancel</button><button class="btn primary">Add entry</button></div></form>`, (m, close) => {
    $('#ff', m).onsubmit = async e => { e.preventDefault(); try { await api('admin/addfaq', formObj(e.target)); close(); toast('Entry added.'); route(); } catch (err) { showError(err, $('#merr', m)); } };
  });
  $$('[data-del]').forEach(b => b.onclick = async () => { if (await confirmBox('Delete this entry?', 'The assistant will no longer use it.', 'Delete', true)) { try { await api('admin/deletefaq', { number: b.dataset.del }); route(); } catch (e) { showError(e, $('#err')); } } });
}
async function adminTickets() {
  const [j, mail] = await Promise.all([api('admin/tickets'), api('admin/messages')]);
  const open = j.tickets.filter(t => t.status === 'OPEN'), done = j.tickets.filter(t => t.status !== 'OPEN');
  const card = t => `<div class="card"><div class="row between"><b>${esc(t.question)}</b>${badge(t.status)}</div><p class="small muted">${t.id} · ${esc(t.from)} · ${fmtDate(t.created)}</p>${t.answer ? `<p class="ticket-answer">${esc(t.answer)}</p>` : ''}
    <div class="row"><button class="btn small primary" data-ans="${t.id}">${t.answer ? 'Change answer' : 'Answer'}</button><button class="btn small danger" data-del="${t.id}">Delete</button></div></div>`;
  main().innerHTML = `${head('Admin', 'Question tickets', 'Questions the campus assistant could not answer, and messages from the Contact form.')}<div id="err"></div>
    <h2>Open · ${open.length}</h2><div class="stack" style="margin:12px 0 28px">${open.map(card).join('') || '<p class="muted">No open tickets.</p>'}</div>
    <h2>Answered · ${done.length}</h2><div class="stack" style="margin-top:12px">${done.map(card).join('') || '<p class="muted">No answered tickets.</p>'}</div>
    <h2 style="margin-top:28px">Contact messages · ${mail.messages.length}</h2><div class="stack" style="margin-top:12px">${mail.messages.map(x => `<div class="card"><div class="row between"><b>${esc(x.topic)} · ${esc(x.name)}</b>${badge(x.status)}</div><p class="small muted">${x.id} · ${esc(x.email)} · ${fmtDate(x.date)}</p><p class="ticket-answer">${esc(x.message)}</p><div class="row">${x.status === 'NEW' ? `<button class="btn small primary" data-done="${x.id}">Mark as done</button>` : ''}<button class="btn small danger" data-mdel="${x.id}">Delete</button></div></div>`).join('') || '<p class="muted">No messages.</p>'}</div>`;
  $$('[data-done]').forEach(b => b.onclick = async () => { try { await api('admin/donemessage', { id: b.dataset.done }); route(); } catch (e) { showError(e, $('#err')); } });
  $$('[data-mdel]').forEach(b => b.onclick = async () => { if (await confirmBox('Delete this message?', 'It cannot be restored.', 'Delete', true)) { try { await api('admin/deletemessage', { id: b.dataset.mdel }); route(); } catch (e) { showError(e, $('#err')); } } });
  $$('[data-ans]').forEach(b => b.onclick = () => { const t = j.tickets.find(x => x.id === b.dataset.ans); modal(`<h2>Answer ${t.id}</h2><p>${esc(t.question)}</p><form id="af"><div class="field"><label for="af-a">Answer</label><textarea id="af-a" name="answer" maxlength="1000">${esc(t.answer)}</textarea></div>
    <div class="field"><label for="af-k">Add to Campus FAQ? Keywords, comma separated (optional)</label><input id="af-k" name="keywords" placeholder="Leave empty to answer only this student"></div><div id="merr"></div><div class="actions"><button type="button" class="btn" data-close>Cancel</button><button class="btn primary">Send answer</button></div></form>`, (m, close) => {
    $('#af', m).onsubmit = async e => { e.preventDefault(); try { await api('admin/answerticket', { id: t.id, ...formObj(e.target) }); close(); toast('Answer sent.'); route(); } catch (err) { showError(err, $('#merr', m)); } };
  }); });
  $$('[data-del]').forEach(b => b.onclick = async () => { if (await confirmBox('Delete this ticket?', 'The student will no longer see it.', 'Delete', true)) { try { await api('admin/deleteticket', { id: b.dataset.del }); route(); } catch (e) { showError(e, $('#err')); } } });
}
async function adminCompetitions() {
  const j = await api('admin/events');
  let filter = 'ALL';
  const render = () => {
    const list = j.events.filter(e => filter === 'ALL' || (filter === 'VERIFIED') === e.verified);
    $('#list').innerHTML = `<table class="table"><tr><th>Name</th><th>Date</th><th>Organiser</th><th>Added by</th><th>Status</th><th></th></tr>${list.map(e => `<tr style="${e.past ? 'opacity:.5' : ''}"><td>${esc(e.name)} ${e.past ? '<span class="tag grey">Past</span>' : ''}</td><td>${e.date}</td><td>${esc(e.organiser)}</td><td>${esc(e.createdBy)}</td>
      <td>${e.verified ? badge('VERIFIED', 'Verified') : badge('UNVERIFIED', 'Unverified')}</td><td class="row">${e.verified ? '' : `<button class="btn small primary" data-v="${e.id}">Verify</button>`}<button class="btn small" data-e="${e.id}">Edit</button><button class="btn small danger" data-d="${e.id}">Delete</button></td></tr>`).join('')}</table>`;
    $$('[data-v]').forEach(b => b.onclick = () => act('admin/verifyevent', { id: b.dataset.v }));
    $$('[data-d]').forEach(b => b.onclick = async () => { if (await confirmBox('Delete competition?', 'Teams linked to it keep their posts.', 'Delete', true)) act('admin/deleteevent', { id: b.dataset.d }); });
    $$('[data-e]').forEach(b => b.onclick = () => { const e = j.events.find(x => x.id === b.dataset.e); modal(`<h2>Edit competition</h2><form id="ef"><div class="field"><label>Name</label><input name="name" value="${esc(e.name)}"></div>
      <div class="form-grid"><div class="field"><label>Date</label><input type="date" name="date" value="${e.date}"></div><div class="field"><label>Organiser</label><input name="organiser" value="${esc(e.organiser)}"></div></div>
      <div class="field"><label>Link</label><input name="link" value="${esc(e.link)}"></div><div class="field"><label>Details</label><textarea name="details">${esc(e.details)}</textarea></div><div id="merr"></div>
      <div class="actions"><button type="button" class="btn" data-close>Cancel</button><button class="btn primary">Save</button></div></form>`, (m, close) => {
      $('#ef', m).onsubmit = async ev => { ev.preventDefault(); try { await api('admin/editevent', { id: e.id, ...formObj(ev.target) }); close(); toast('Saved.'); route(); } catch (err) { showError(err, $('#merr', m)); } };
    }); });
  };
  const act = async (p, d) => { try { await api(p, d); toast('Done.'); route(); } catch (e) { showError(e, $('#err')); } };
  main().innerHTML = `${head('Admin', 'Competitions', 'Students add competitions when they host a team. Verify the real ones.')}<div class="chips">${['ALL', 'UNVERIFIED', 'VERIFIED'].map(f => `<button class="chip ${f === 'ALL' ? 'active' : ''}" data-f="${f}">${f.charAt(0) + f.slice(1).toLowerCase()}</button>`).join('')}</div>
    <div id="err"></div><div class="card" style="margin-top:16px;padding:8px 12px" id="list"></div>`;
  $$('[data-f]').forEach(c => c.onclick = () => { $$('[data-f]').forEach(x => x.classList.remove('active')); c.classList.add('active'); filter = c.dataset.f; render(); });
  render();
}
async function adminReport() {
  main().innerHTML = `${head('Admin', 'Report', 'Java counts everything and saves the report to data/report.txt.')}<div id="out"><div class="info">Generating…</div></div>`;
  try {
    const j = await api('admin/report', {});
    $('#out').innerHTML = `<div class="success">Report saved to data/report.txt</div><div class="card"><pre class="out">${esc(j.report)}</pre><div class="row" style="margin-top:12px"><a class="btn" download="report.txt" href="data:text/plain;charset=utf-8,${encodeURIComponent(j.report)}">Download</a></div></div>`;
  } catch (e) { $('#out').innerHTML = errorHtml(e); }
}
async function adminAiLog() {
  const j = await api('admin/ailog');
  main().innerHTML = `${head('Admin', 'AI log', 'Every AI reply shown to a user (data/ai_log.txt).')}<div class="card" style="padding:8px 12px">${j.lines.length ? `<table class="table"><tr><th>Time</th><th>User</th><th>Feature</th><th>Reply</th></tr>
    ${j.lines.map(l => { const f = l.split(' | '); return `<tr><td class="small">${esc(f[0])}</td><td>${esc(f[1])}</td><td><span class="tag">${esc(f[2])}</span></td><td class="small">${esc(f.slice(3).join(' | '))}</td></tr>`; }).join('')}</table>` : '<div class="empty">The AI log is empty. AI replies appear here after a key is set in config.txt.</div>'}</div>`;
}

/* ================= start ================= */
navigate();
