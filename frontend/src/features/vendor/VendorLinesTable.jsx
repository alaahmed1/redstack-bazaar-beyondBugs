import { columnHelper } from '../../components/columnHelper'
import { DataTable } from '../../components/DataTable'
import { Money } from '../../components/Money'
import { StatusBadge } from '../../components/StatusBadge'
import { CATEGORY_LABELS } from '../../utils/categories'
import { formatDate, shortId } from '../../utils/format'

const columns = columnHelper.columns([
  columnHelper.accessor('orderId', { header: 'Order', cell: (c) => shortId(c.getValue()) }),
  columnHelper.accessor('orderedAt', { header: 'Date', cell: (c) => formatDate(c.getValue()) }),
  columnHelper.accessor('productName', { header: 'Product' }),
  columnHelper.accessor('category', { header: 'Category', cell: (c) => CATEGORY_LABELS[c.getValue()] }),
  columnHelper.accessor('quantity', { header: 'Qty' }),
  columnHelper.accessor('lineSubtotal', { header: 'Subtotal', cell: (c) => <Money value={c.getValue()} /> }),
  columnHelper.accessor('lineFee', { header: 'Fee', cell: (c) => <Money value={c.getValue()} /> }),
  columnHelper.accessor('orderStatus', { header: 'Status', cell: (c) => <StatusBadge status={c.getValue()} /> }),
])

export const VendorLinesTable = ({ lines }) => <DataTable columns={columns} data={lines} caption="Sold lines" />
