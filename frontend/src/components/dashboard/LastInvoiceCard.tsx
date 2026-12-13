import { useState } from "react";
import { Link } from "@tanstack/react-router";
import { ArrowRight, FileDown } from "lucide-react";
import { toast } from "sonner";
import type { InvoiceSummaryResponse } from "@/api/generated/model";
import { downloadInvoicePdf } from "@/api/httpClient";
import { formatDate, formatEur, formatInvoiceStatus, formatMonthLong } from "@/lib/format";

export default function LastInvoiceCard({ invoice }: { invoice: InvoiceSummaryResponse | null }) {
  const [downloading, setDownloading] = useState(false);

  if (!invoice) {
    return (
      <section className="flex h-full flex-col rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70 sm:p-6">
        <h2 className="font-heading text-[17px] font-semibold tracking-tight">Letzte Rechnung</h2>
        <p className="mt-6 text-[13px] text-muted-foreground">Noch keine Rechnung erstellt.</p>
        <div className="mt-auto pt-6">
          <Link
            to="/rechnungen"
            className="group flex items-center justify-center gap-1.5 text-[12.5px] font-medium text-muted-foreground transition-colors hover:text-primary"
          >
            Alle Rechnungen
            <ArrowRight className="h-3.5 w-3.5 transition-transform group-hover:translate-x-0.5" />
          </Link>
        </div>
      </section>
    );
  }

  const paid = invoice.status === "PAID";
  const statusLabel = formatInvoiceStatus(invoice.status);

  const handleDownload = async () => {
    setDownloading(true);
    try {
      await downloadInvoicePdf(invoice.invoiceNumber);
      toast.success("Rechnung als PDF gespeichert");
    } catch {
      toast.error("PDF konnte nicht heruntergeladen werden.");
    } finally {
      setDownloading(false);
    }
  };

  return (
    <section className="flex h-full flex-col rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70 sm:p-6">
      <div className="flex items-start justify-between gap-2">
        <h2 className="font-heading text-[17px] font-semibold tracking-tight">Letzte Rechnung</h2>
        <span
          className={
            "rounded-full px-2.5 py-1 text-[11px] font-semibold " +
            (paid ? "bg-positive/10 text-positive" : "bg-warning/10 text-warning")
          }
        >
          {statusLabel}
        </span>
      </div>

      <div className="mt-6">
        <p className="text-[13px] text-muted-foreground">
          {formatMonthLong(invoice.billingMonth)} · <span className="tnum">{invoice.invoiceNumber}</span>
        </p>
        <p className="mt-1 font-heading text-[32px] font-semibold leading-none tracking-tight tnum">
          {formatEur(invoice.grossAmount)}
        </p>
        <p className="mt-2 text-[11px] text-muted-foreground tnum">Rechnungsdatum {formatDate(invoice.issuedOn)}</p>
        <p className="mt-0.5 text-[11px] text-muted-foreground tnum">Abbuchung {formatDate(invoice.collectionOn)}</p>
      </div>

      <div className="mt-auto space-y-3 pt-6">
        <button
          type="button"
          onClick={() => void handleDownload()}
          disabled={downloading}
          className="flex w-full items-center justify-center gap-2 rounded-2xl bg-primary px-4 py-3 text-[13px] font-semibold text-primary-foreground transition-colors hover:bg-primary/90 disabled:opacity-50"
        >
          <FileDown className="h-4 w-4" />
          Rechnung herunterladen
        </button>
        <Link
          to="/rechnungen"
          className="group flex items-center justify-center gap-1.5 text-[12.5px] font-medium text-muted-foreground transition-colors hover:text-primary"
        >
          Alle Rechnungen
          <ArrowRight className="h-3.5 w-3.5 transition-transform group-hover:translate-x-0.5" />
        </Link>
      </div>
    </section>
  );
}
