import { ICONS } from '../content.js';

/** Simple stroke icon (paths from content.js). Decorative unless a label is given. */
export default function Icon({ name, size = 20, color = 'currentColor', stroke = 2, label }) {
  const d = ICONS[name] || '';
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke={color} strokeWidth={stroke}
      strokeLinecap="round" strokeLinejoin="round" role={label ? 'img' : undefined}
      aria-label={label} aria-hidden={label ? undefined : true}>
      {d.split(' M').map((p, i) => <path key={i} d={(i ? 'M' : '') + p} />)}
    </svg>
  );
}
