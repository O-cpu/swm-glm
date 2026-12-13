import { useState } from "react";
import { createFileRoute } from "@tanstack/react-router";
import { FileDown } from "lucide-react";
import { toast } from "sonner";
import { useListInvoices } from "@/api/generated/endpoints";
import type { InvoiceSummaryResponse } from "@/api/generated/model";
import { downloadInvoicePdf } from "@/api/httpClient";
import EmptyState from "@/components/EmptyState";
import PageHeader from "@/components/PageHeader";
import { useDocumentTitle } from "@/hooks/useDocumentTitle";
import { formatDate, formatEur, formatInvoiceStatus, formatKwh, formatMonthLong } from "@/lib/format";

export const Route = createFileRoute("/_authed/rechnungen")({
  component: RechnungenPage,
});

function RechnungenPage() {
  const invoicesQuery = useListInvoices();
  const [downloadingId, setDownloadingId] = useState<string | null>(null);
  useDocumentTitle("Rechnungen");

  if (invoicesQuery.isPending) {
    return (
      <div className="space-y-5">
        <div className="h-20 animate-pulse rounded-3xl bg-card/80 ring-1 ring-border/60" />
        <div className="grid gap-4 sm:grid-cols-3">
          {[0, 1, 2].map((i) => (
            <div key={i} className="h-24 animate-pulse rounded-3xl bg-card/80 ring-1 ring-border/60" />
          ))}
        </div>
        <div className="h-[320px] animate-pulse rounded-3xl bg-card/80 ring-1 ring-border/60" />
      </div>
    );
  }

  if (invoicesQuery.isError || !invoicesQuery.data) {
    return (
      <section className="rounded-3xl bg-card p-6 shadow-card ring-1 ring-border/70">
        <h1 className="font-heading text-xl font-semibold tracking-tight">Rechnungen konnten nicht geladen werden</h1>
        <button
          type="button"
          onClick={() => void invoicesQuery.refetch()}
          className="mt-4 rounded-2xl bg-primary px-4 py-2.5 text-[13px] font-semibold text-primary-foreground transition-colors hover:bg-primary/90"
        >
          Erneut versuchen
        </button>
      </section>
    );
  }

  const { openCount, openGrossAmount, paidGrossAmount, invoices } = invoicesQuery.data;
  const openHint =
    openCount === 0 ? "Keine offenen Posten" : openCount === 1 ? "1 offene Rechnung" : `${openCount} offene Rechnungen`;

  const handleDownload = async (invoice: InvoiceSummaryResponse) => {
    setDownloadingId(invoice.invoiceNumber);
    try {
      await downloadInvoicePdf(invoice.invoiceNumber);
      toast.success("Rechnung als PDF gespeichert");
    } catch {
      toast.error("PDF konnte nicht heruntergeladen werden.");
    } finally {
      setDownloadingId(null);
    }
  };

  return (
    <div className="animate-rise-in space-y-5">
      <PageHeader
        eyebrow="Rechnungen"
        title="Ihre Abrechnungen"
        description="Alle Monatsrechnungen seit Vertragsbeginn. Rechnungen lassen sich als PDF herunterladen."
      />

      <div className="grid gap-4 sm:grid-cols-3">
        <div className="rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70">
          <p className="text-[11px] text-muted-foreground">Offene Posten</p>
          <p
            className={`mt-1 text-[22px] font-semibold tracking-tight tnum ${openCount === 0 ? "text-positive" : "text-warning"}`}
          >
            {formatEur(openGrossAmount)}
          </p>
          <p className="mt-1 text-[11px] text-muted-foreground">{openHint}</p>
        </div>
        <div className="rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70">
          <p className="text-[11px] text-muted-foreground">Bezahlt (gesamt)</p>
          <p className="mt-1 text-[22px] font-semibold tracking-tight tnum">{formatEur(paidGrossAmount)}</p>
        </div>
        <div className="rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70">
          <p className="text-[11px] text-muted-foreground">Offene Rechnungen</p>
          <p
            className={`mt-1 text-[22px] font-semibold tracking-tight tnum ${openCount === 0 ? "text-positive" : "text-warning"}`}
          >
            {openCount}
          </p>
        </div>
      </div>

      {invoices.length === 0 ? (
        <EmptyState hint="Sobald eine Rechnung vorliegt, erscheint sie hier." />
      ) : (
        <section className="overflow-hidden rounded-3xl bg-card shadow-card ring-1 ring-border/70">
          <div className="hidden grid-cols-[1.4fr_0.9fr_0.9fr_1.1fr_auto] gap-4 border-b border-border/70 px-5 py-3 text-[11px] font-semibold uppercase tracking-wide text-muted-foreground sm:grid">
            <span>Monat</span>
            <span>Rechnungsdatum</span>
            <span className="text-right">Betrag</span>
            <span className="text-right">Status</span>
            <span className="w-[132px]" />
          </div>
          <ul className="divide-y divide-border/70">
            {invoices.map((invoice) => {
              const paid = invoice.status === "PAID";
              const statusLabel = formatInvoiceStatus(invoice.status);
              const busy = downloadingId === invoice.invoiceNumber;
              return (
                <li
                  key={invoice.invoiceNumber}
                  className="grid gap-2 px-5 py-4 sm:grid-cols-[1.4fr_0.9fr_0.9fr_1.1fr_auto] sm:items-center sm:gap-4"
                >
                  <div>
                    <p className="text-[13px] font-medium">
                      {formatMonthLong(invoice.billingMonth)}{" "}
                      <span className="font-normal text-muted-foreground tnum">· {invoice.invoiceNumber}</span>
                    </p>
                    <p className="text-[11px] text-muted-foreground tnum">
                      {formatKwh(invoice.consumptionKwh, 2)} Verbrauch
                    </p>
                  </div>
                  <p className="text-[12px] text-muted-foreground tnum sm:text-[13px]">
                    {formatDate(invoice.issuedOn)}
                  </p>
                  <p className="text-[13px] font-semibold tnum sm:text-right">{formatEur(invoice.grossAmount)}</p>
                  <div className="sm:text-right">
                    <span
                      className={
                        "inline-block rounded-full px-2.5 py-1 text-[11px] font-semibold " +
                        (paid ? "bg-positive/10 text-positive" : "bg-warning/10 text-warning")
                      }
                    >
                      {statusLabel}
                    </span>
                  </div>
                  <button
                    type="button"
                    disabled={busy}
                    aria-label={`Rechnung ${invoice.invoiceNumber} als PDF herunterladen`}
                    onClick={() => void handleDownload(invoice)}
                    className="flex w-full items-center justify-center gap-1.5 rounded-xl bg-secondary px-3 py-2 text-[12px] font-medium text-primary transition-colors hover:bg-secondary/70 disabled:opacity-50 sm:w-[132px]"
                  >
                    <FileDown className="h-3.5 w-3.5" />
                    {busy ? "Lädt …" : "PDF"}
                  </button>
                </li>
              );
            })}
          </ul>
        </section>
      )}
    </div>
  );
}
