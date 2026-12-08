// Entry point of dist/hub-disc.js: pieces of the Welcome page used after login.
import { createRoot } from 'react-dom/client';
import AccretionDisc from './components/AccretionDisc.jsx';
import MarbleSprite from './components/MarbleSprite.jsx';

const mount = (el, node) => { const root = createRoot(el); root.render(node); return { unmount() { root.unmount(); } }; };
/** The galaxy behind every logged-in page. view = { yaw, tilt } from galaxy.js, so dragging the hub turns it. */
export const mountDisc = (el, view) => mount(el, <AccretionDisc baseColor="#1900FF" accentColor="#A0C0FF" density={38} dotSize={120} speed={100} distance={250} tilt={24} core={7} arms={4} scatter={55} bulge={100} view={view} />);
/** A little planet: the AI assistant (orange) or a team (its eyes follow the cursor). fx = { dizzy } for the assistant. */
export const mountPlanet = (el, color, fx) => mount(el, <MarbleSprite spriteColor={color || '#FF5A1F'} scale={128} fx={fx || null} />);
