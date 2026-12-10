import { useReducedMotion } from '@mantine/hooks'
import { Bar, BarChart, Cell, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { Money } from '../../components/Money'
import { useInView } from '../../hooks/useInView'

const GRID = 'var(--border-default)'

function MoneyTooltip({ active, payload, label, money }) {
  if (!active || !payload?.length) return null
  const value = payload[0].value
  return (
    <div style={{ background: 'var(--bg-surface)', color: 'var(--text-primary)', border: '1px solid var(--border-default)', borderRadius: 12, padding: '8px 12px', fontSize: 13 }}>
      <div style={{ marginBottom: 2 }}>{label}</div>
      <strong>{money ? <Money value={value} size={13} strong /> : value}</strong>
    </div>
  )
}

// Vertical bar chart. `data` rows: { label, value }. money=true renders OMR values.
export function SimpleBarChart({ data, money = false, height = 260, ariaLabel }) {
  // Highlight the largest bar in Golden Yellow; the rest are Dried Plum.
  const [ref, inView] = useInView()
  const reduceMotion = useReducedMotion()
  const peak = data.reduce((best, row, i) => (row.value > (data[best]?.value ?? -Infinity) ? i : best), 0)
  return (
    <>
    <div ref={ref} role="img" aria-label={ariaLabel} style={{ width: '100%', height }}>
      {/* Mounted when scrolled into view so the bars' entrance is actually seen; the box keeps its height meanwhile. */}
      {inView && <ResponsiveContainer>
        <BarChart data={data} margin={{ top: 8, right: 8, left: 0, bottom: 0 }}>
          <CartesianGrid vertical={false} stroke={GRID} />
          <XAxis dataKey="label" tickLine={false} axisLine={false} fontSize={12} interval={0} tickFormatter={(v) => { const t = String(v ?? ''); return t.length > 12 ? `${t.slice(0, 11)}...` : t }} />
          <YAxis tickLine={false} axisLine={false} fontSize={12} width={48} />
          <Tooltip cursor={{ fill: 'var(--bg-subtle)' }} content={<MoneyTooltip money={money} />} />
          <Bar dataKey="value" fill="var(--brand-primary)" radius={[8, 8, 0, 0]} maxBarSize={48}
            isAnimationActive={!reduceMotion} animationDuration={650} animationEasing="ease-out">
            {data.map((row, i) => (
              <Cell key={i} fill={i === peak ? 'var(--brand-accent)' : 'var(--brand-primary)'}
                stroke={i === peak ? 'var(--brand-primary)' : 'none'} strokeWidth={1} />
            ))}
          </Bar>
        </BarChart>
      </ResponsiveContainer>}
    </div>
    {/* The chart is an image to assistive tech, so the same numbers are offered as a table. */}
    <div className="bb-sr"><table>
      <caption>{ariaLabel}</caption>
      <tbody>
        {data.map((row, i) => <tr key={i}><th scope="row">{row.label}</th><td>{money ? `OMR ${Number(row.value).toFixed(3)}` : row.value}</td></tr>)}
      </tbody>
    </table></div>
    </>
  )
}
