import { tableFeatures, useTable } from '@tanstack/react-table'

const features = tableFeatures({})
const EMPTY = []

// Thin TanStack Table (v9) wrapper: `columns` come from columnHelper.columns([...]).
export function DataTable({ columns, data, caption }) {
  const table = useTable({ features, columns, data: data ?? EMPTY })
  return (
    <div className="bb-scroll-x">
      <table className="bb-table bb-table--stack">
        {caption && <caption style={{ display: 'none' }}>{caption}</caption>}
        <thead>
          {table.getHeaderGroups().map((group) => (
            <tr key={group.id}>
              {group.headers.map((header) => (
                <th key={header.id} scope="col">
                  {header.isPlaceholder ? null : <table.FlexRender header={header} />}
                </th>
              ))}
            </tr>
          ))}
        </thead>
        <tbody>
          {table.getRowModel().rows.map((row) => (
            <tr key={row.id}>
              {row.getAllCells().map((cell) => (
                <td key={cell.id} data-label={typeof cell.column.columnDef.header === 'string' ? cell.column.columnDef.header : ''}>
                  <table.FlexRender cell={cell} />
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
