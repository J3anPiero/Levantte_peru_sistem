import type { Metadata } from "next";
import { orderStatusLabel } from "@/data/orders";
import { conteoPorEstado, listarPedidos } from "@/lib/pedidos-db";
import { formatDateTime, formatPrice } from "@/lib/format";
import { StatusPill } from "@/components/admin/status-pill";
import { ExportCsvButton } from "@/components/admin/export-csv-button";
import { PendingAction } from "@/components/admin/pending-action";
import { OrderStatusSelect } from "@/components/admin/order-status-select";
import type { OrderStatus } from "@/lib/types";

export const metadata: Metadata = { title: "Pedidos" };

const statuses = Object.keys(orderStatusLabel) as OrderStatus[];

// Los pedidos cambian de estado desde esta misma pantalla: una versión
// prerrenderizada mostraría el estado de antes del último cambio.
export const dynamic = "force-dynamic";

export default async function AdminOrders() {
  const [orders, conteo] = await Promise.all([listarPedidos(), conteoPorEstado()]);
  return (
    <>
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div><h1 className="text-2xl font-bold sm:text-[26px]">Pedidos</h1><p className="mt-1 text-sm text-muted">{orders.length} pedidos · {conteo.porValidar} con pago por validar</p></div>
        <ExportCsvButton
          filename="pedidos"
          label="Exportar CSV"
          headers={["Pedido", "Fecha", "Cliente", "Items", "Comprobante", "Pago", "Total", "Estado"]}
          rows={orders.map((o) => [
            o.number,
            formatDateTime(o.date),
            o.customer,
            o.items.reduce((s, i) => s + i.qty, 0),
            o.invoiceType,
            o.paymentMethod,
            o.total,
            orderStatusLabel[o.status],
          ])}
        />
      </div>
      <div className="flex flex-wrap gap-2">
        <span className="chip bg-ink text-white">Todos ({conteo.total})</span>
        {statuses.map((s) => (
          <span key={s} className="chip">{orderStatusLabel[s]} ({conteo.porEstado.get(s) ?? 0})</span>
        ))}
      </div>
      <div className="card overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full border-collapse text-[13px] whitespace-nowrap">
            <thead><tr className="text-left text-[11px] font-semibold tracking-[0.08em] text-muted uppercase">{["Pedido", "Fecha", "Cliente", "Ítems", "Comprobante", "Pago", "Total", "Estado", ""].map((h) => <th key={h} className="px-3.5 py-3">{h}</th>)}</tr></thead>
            <tbody>
              {orders.map((o) => (
                <tr key={o.number} className="border-t border-line hover:bg-mist">
                  <td className="px-3.5 py-3 font-bold">{o.number}</td>
                  <td className="px-3.5 py-3 text-muted">{formatDateTime(o.date)}</td>
                  <td className="px-3.5 py-3">{o.customer}</td>
                  <td className="px-3.5 py-3">{o.items.reduce((s, i) => s + i.qty, 0)}</td>
                  <td className="px-3.5 py-3 capitalize">{o.invoiceType}</td>
                  <td className="px-3.5 py-3">{o.paymentMethod}</td>
                  <td className="px-3.5 py-3 font-semibold">{formatPrice(o.total)}</td>
                  <td className="px-3.5 py-3"><OrderStatusSelect numero={o.number} actual={o.status} /></td>
                  <td className="px-3.5 py-3"><PendingAction variant="link" detail="Abrirá la ficha del pedido.">Ver detalle</PendingAction></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </>
  );
}
