// Dark "event horizon" pill used by every main button of the Welcome, Log in and Create account pages.
import './CosmicButton.css';
export default function CosmicButton({ children, size = 'md', block = false, type = 'button', ...props }) {
  return <button type={type} className={'cosmic cosmic-' + size + (block ? ' block' : '')} {...props}><span>{children}</span></button>;
}
