// Small celestial symbols for each product portal on the galaxy hub.
export function PortalGlyph({ kind, color = '#fff', size = 34 }) {
  const s = { width: size, height: size, viewBox: '0 0 40 40', fill: 'none', 'aria-hidden': true };
  switch (kind) {
    case 'teammate': // constellation
      return (<svg {...s}><g stroke={color} strokeWidth="1.4" opacity="0.9"><path d="M7 28 L15 14 L25 19 L33 9" /><path d="M15 14 L19 31" /></g>
        {[[7, 28], [15, 14], [25, 19], [33, 9], [19, 31]].map(([x, y], i) => <circle key={i} cx={x} cy={y} r={i === 1 ? 3 : 2.2} fill="#fff" stroke={color} strokeWidth="1.2" />)}</svg>);
    case 'lost': // echo ripples
      return (<svg {...s}><circle cx="20" cy="20" r="4" fill="#fff" />{[9, 14, 19].map((r, i) => <circle key={r} cx="20" cy="20" r={r} stroke={color} strokeWidth="1.4" opacity={0.9 - i * 0.25} strokeDasharray={i ? '4 4' : undefined} />)}</svg>);
    case 'market': // black hole with accretion ring
      return (<svg {...s}><ellipse cx="20" cy="20" rx="17" ry="7" stroke={color} strokeWidth="2.4" transform="rotate(-18 20 20)" /><circle cx="20" cy="20" r="8" fill="#05060f" stroke="#fff" strokeWidth="1.4" /></svg>);
    case 'spectrum': // orbit system
      return (<svg {...s}><circle cx="20" cy="20" r="16" stroke={color} strokeWidth="1.4" strokeDasharray="5 4" /><circle cx="20" cy="20" r="10" stroke={color} strokeWidth="1.6" /><circle cx="20" cy="20" r="4.5" fill="#fff" /><circle cx="30" cy="20" r="2.4" fill={color} /><circle cx="9" cy="27" r="1.8" fill="#fff" /></svg>);
    case 'resume': // career city
      return (<svg {...s}><circle cx="20" cy="20" r="17" stroke={color} strokeWidth="1.4" /><g fill={color}><rect x="11" y="18" width="4" height="10" rx="1" /><rect x="17" y="12" width="5" height="16" rx="1" /><rect x="24" y="16" width="4" height="12" rx="1" /></g><g fill="#fff"><circle cx="19.5" cy="15" r="0.9" /><circle cx="19.5" cy="19" r="0.9" /><circle cx="26" cy="19.5" r="0.8" /></g></svg>);
    case 'assistant': // the oracle eye
      return (<svg {...s}><path d="M3 20 C10 9 30 9 37 20 C30 31 10 31 3 20Z" stroke="#fff" strokeWidth="1.6" /><circle cx="20" cy="20" r="6.5" fill={color} /><circle cx="20" cy="20" r="2.6" fill="#fff" /></svg>);
    default:
      return <svg {...s}><circle cx="20" cy="20" r="6" fill={color} /></svg>;
  }
}
