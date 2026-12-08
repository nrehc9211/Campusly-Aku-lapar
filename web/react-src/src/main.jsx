// Entry point of the React bundle (web/dist/campusly-react.js).
// app.js loads this with import() and calls mount(...) for the public pages only.
import { createRoot } from 'react-dom/client';
import Welcome from './welcome/Welcome.jsx';
import Auth from './auth/Auth.jsx';
import Galaxy from './components/Galaxy.jsx';
import './space.css';

/**
 * Mounts a public page.
 * kind: 'welcome' | 'auth'.  props: see Welcome.jsx / Auth.jsx.
 * Returns { kind, render(props), unmount() } so app.js can update or remove the page.
 */
export function mount(el, kind, props) {
  const root = createRoot(el);
  const handle = {
    kind,
    render(p) { root.render(kind === 'welcome' ? <Welcome {...p} /> : <Auth {...p} />); },
    unmount() { root.unmount(); }
  };
  handle.render(props);
  return handle;
}

/**
 * Mounts the Welcome-page starfield (React Bits Galaxy) as the background of the logged-in app.
 * app.js puts it in <div id="app-bg">; galaxy.js still draws the hub spiral, portals and explorer on top.
 * Returns { unmount() }.
 */
export function mountBackground(el) {
  const root = createRoot(el);
  root.render(<Galaxy transparent clickWarp={false} rotationSpeed={0} mouseInteraction={false} dpr={1.25} density={1} glowIntensity={0.3} starSpeed={0.4}
    hueShift={250} saturation={0.5} twinkleIntensity={0.4} mouseRepulsion={false} intro={false} />);
  return { unmount() { root.unmount(); } };
}

// The résumé -> Word code is its own bundle (dist/resume-docx.js, from resumeDocx.js).
