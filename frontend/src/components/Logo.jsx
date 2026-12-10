import { Link } from 'react-router-dom'

export function Logo({ to = '/', sub }) {
  return (
    <Link to={to} style={{ textDecoration: 'none', color: 'inherit', display: 'inline-block' }} aria-label="Beyond Bazaar home">
      <span className="bb-display" style={{ fontSize: 19, display: 'block', whiteSpace: 'nowrap' }}>Beyond Bazaar</span>
      {sub && <span className="bb-eyebrow">( {sub} )</span>}
    </Link>
  )
}
