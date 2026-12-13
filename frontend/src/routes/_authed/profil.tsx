import { useState, type FormEvent } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { createFileRoute } from "@tanstack/react-router";
import { Check, Info, MapPin, ShieldCheck, UserRound } from "lucide-react";
import { toast } from "sonner";
import { mapApiFieldErrors, mapPasswordError } from "@/api/errors";
import {
  getGetAccountQueryKey,
  useChangePassword,
  useGetAccount,
  useGetDashboard,
  useUpdatePaymentDetails,
} from "@/api/generated/endpoints";
import type { InvoiceDelivery, PaymentInfo, PaymentMethod } from "@/api/generated/model";
import { ApiError } from "@/api/httpClient";
import PageHeader from "@/components/PageHeader";
import { useDocumentTitle } from "@/hooks/useDocumentTitle";
import { formatCt, formatDate, formatEur, formatKwh, formatNoticePeriod } from "@/lib/format";

export const Route = createFileRoute("/_authed/profil")({
  component: ProfilPage,
});

function Field({ label, value }: { label: string; value: string }) {
  return (
    <div className="border-b border-border/60 py-3 last:border-0">
      <p className="text-[11px] text-muted-foreground">{label}</p>
      <p className="mt-0.5 text-[13.5px] font-medium tnum">{value}</p>
    </div>
  );
}

const inputClass =
  "h-11 w-full rounded-2xl border border-input bg-background px-4 text-[13.5px] transition-colors placeholder:text-muted-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring";

function ProfilPage() {
  const accountQuery = useGetAccount();
  const dashboardQuery = useGetDashboard();
  useDocumentTitle("Profil");

  if (accountQuery.isPending) {
    return (
      <div className="space-y-5">
        <div className="h-20 animate-pulse rounded-3xl bg-card/80 ring-1 ring-border/60" />
        <div className="grid gap-5 lg:grid-cols-3">
          <div className="h-[320px] animate-pulse rounded-3xl bg-card/80 ring-1 ring-border/60 lg:col-span-2" />
          <div className="h-[320px] animate-pulse rounded-3xl bg-card/80 ring-1 ring-border/60" />
        </div>
      </div>
    );
  }

  if (accountQuery.isError || !accountQuery.data) {
    return (
      <section className="rounded-3xl bg-card p-6 shadow-card ring-1 ring-border/70">
        <h1 className="font-heading text-xl font-semibold tracking-tight">Profildaten konnten nicht geladen werden</h1>
        <button
          type="button"
          onClick={() => void accountQuery.refetch()}
          className="mt-4 rounded-2xl bg-primary px-4 py-2.5 text-[13px] font-semibold text-primary-foreground transition-colors hover:bg-primary/90"
        >
          Erneut versuchen
        </button>
      </section>
    );
  }

  const { customer, contract, meter, payment, tariff } = accountQuery.data;
  const fullAddress = `${customer.street}, ${customer.postalCode} ${customer.city}`;
  const meterUpdatedText = meter.lastReadingDate
    ? `${formatDate(meter.lastReadingDate)} · automatisch übermittelt${meter.lastReadingKwh ? ` (${formatKwh(meter.lastReadingKwh, 2)})` : ""}`
    : "Noch keine Messwerte";
  const nextCollection = dashboardQuery.data?.nextCollection ?? null;

  return (
    <div className="animate-rise-in space-y-5">
      <PageHeader
        eyebrow="Profil"
        title="Ihre Daten"
        description="Stammdaten, Vertrag und Zahlungsdaten für Ihre Mieterstrom-Versorgung."
      />

      <div className="grid gap-5 lg:grid-cols-3">
        <section className="rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70 sm:p-6 lg:col-span-2">
          <div className="flex items-center gap-3">
            <span className="grid h-11 w-11 place-items-center rounded-full bg-secondary text-primary">
              <UserRound className="h-5 w-5" />
            </span>
            <div>
              <p className="text-[15px] font-semibold tracking-tight">{customer.fullName}</p>
              <p className="text-[12px] text-muted-foreground">Mieter · {customer.street}</p>
            </div>
          </div>

          <div className="mt-5">
            <Field label="Kundennummer" value={customer.customerNumber} />
            <Field label="Vertragsnummer" value={contract.contractNumber} />
            <Field label="Adresse" value={fullAddress} />
            <Field label="Zählerstand zuletzt aktualisiert" value={meterUpdatedText} />
            <Field label="Zählernummer / Marktlokations-ID (fiktiv)" value={`${meter.meterNumber} · ${meter.maloId}`} />
          </div>
        </section>

        <div className="space-y-5">
          <section className="rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70">
            <h2 className="flex items-center gap-2 font-heading text-[15px] font-semibold tracking-tight">
              <ShieldCheck className="h-4 w-4 text-primary" />
              Vertrag
            </h2>
            <dl className="mt-4 space-y-2.5 text-[12px]">
              <div className="flex items-center justify-between gap-3">
                <dt className="text-muted-foreground">Tarif</dt>
                <dd className="font-medium">{tariff.name}</dd>
              </div>
              <div className="flex items-center justify-between gap-3">
                <dt className="text-muted-foreground">Arbeitspreis (brutto)</dt>
                <dd className="font-medium tnum">{formatCt(tariff.energyPriceGrossCt, 2)}</dd>
              </div>
              <div className="flex items-center justify-between gap-3">
                <dt className="text-muted-foreground">Grundpreis (brutto)</dt>
                <dd className="font-medium tnum">{formatEur(tariff.basePriceGross)} / Monat</dd>
              </div>
              <div className="flex items-center justify-between gap-3">
                <dt className="text-muted-foreground">Vertragsbeginn</dt>
                <dd className="font-medium tnum">{formatDate(contract.startDate)}</dd>
              </div>
              <div className="flex items-center justify-between gap-3">
                <dt className="text-muted-foreground">Kündigungsfrist</dt>
                <dd className="text-right font-medium">{formatNoticePeriod(contract.noticePeriod)}</dd>
              </div>
              <div className="flex items-center justify-between gap-3">
                <dt className="text-muted-foreground">Nächste Abbuchung</dt>
                <dd className="text-right font-medium tnum">
                  {nextCollection
                    ? `${formatEur(nextCollection.grossAmount)} am ${formatDate(nextCollection.date)}`
                    : "Keine offene Lastschrift"}
                </dd>
              </div>
            </dl>
          </section>

          <section className="rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70">
            <h2 className="flex items-center gap-2 font-heading text-[15px] font-semibold tracking-tight">
              <MapPin className="h-4 w-4 text-primary" />
              Lieferadresse
            </h2>
            <p className="mt-3 text-[13px] leading-relaxed text-muted-foreground">{fullAddress}</p>
          </section>
        </div>
      </div>

      <div className="grid gap-5 lg:grid-cols-3">
        <PaymentForm
          key={`${payment.paymentMethod}-${payment.accountHolder}-${payment.iban}-${payment.invoiceDelivery}`}
          payment={payment}
        />

        <div className="space-y-5">
          <PasswordForm />

          <section className="rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70">
            <h2 className="font-heading text-[15px] font-semibold tracking-tight">Vertrag kündigen</h2>
            <p className="mt-2 text-[12px] leading-relaxed text-muted-foreground">
              Eine Kündigung ist in der Demo nicht möglich.
            </p>
            <button
              type="button"
              disabled
              className="mt-4 w-full cursor-not-allowed rounded-2xl border border-border px-4 py-3 text-[13px] font-medium text-muted-foreground opacity-60"
            >
              Vertrag kündigen
            </button>
          </section>
        </div>
      </div>

      <p className="flex items-start gap-2 rounded-3xl bg-secondary/70 px-4 py-3.5 text-[11.5px] leading-relaxed text-muted-foreground">
        <Info className="mt-0.5 h-4 w-4 shrink-0 text-primary" />
        Demo-Version: Änderungen werden geprüft und nicht gespeichert.
      </p>
    </div>
  );
}

function PaymentForm({ payment }: { payment: PaymentInfo }) {
  const queryClient = useQueryClient();
  const updatePayment = useUpdatePaymentDetails();

  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod>(payment.paymentMethod);
  const [accountHolder, setAccountHolder] = useState(payment.accountHolder);
  const [iban, setIban] = useState(payment.iban);
  const [invoiceDelivery, setInvoiceDelivery] = useState<InvoiceDelivery>(payment.invoiceDelivery);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState("");

  const isSepa = paymentMethod === "SEPA_DIRECT_DEBIT";
  const dirty =
    paymentMethod !== payment.paymentMethod ||
    accountHolder !== payment.accountHolder ||
    (isSepa && iban !== payment.iban) ||
    invoiceDelivery !== payment.invoiceDelivery;

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setFieldErrors({});
    setFormError("");
    try {
      await updatePayment.mutateAsync({
        data: {
          paymentMethod,
          accountHolder,
          iban: isSepa ? iban : null,
          invoiceDelivery,
        },
      });
    } catch (err) {
      if (err instanceof ApiError) {
        if (err.status === 403 && err.code === "DEMO_READ_ONLY") {
          toast.info("Demo-Version: Die Eingaben sind gültig und werden nicht gespeichert.");
          void queryClient.invalidateQueries({ queryKey: getGetAccountQueryKey() });
          return;
        }
        if (err.status === 422) {
          setFieldErrors(mapApiFieldErrors(err));
          return;
        }
        if (err.status === 429) {
          setFormError("Zu viele Anfragen. Bitte versuchen Sie es später erneut.");
          return;
        }
      }
      setFormError("Die Angaben konnten nicht geprüft werden. Bitte versuchen Sie es erneut.");
    }
  };

  const reset = () => {
    setPaymentMethod(payment.paymentMethod);
    setAccountHolder(payment.accountHolder);
    setIban(payment.iban);
    setInvoiceDelivery(payment.invoiceDelivery);
    setFieldErrors({});
    setFormError("");
  };

  return (
    <form
      onSubmit={(event) => void submit(event)}
      className="rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70 sm:p-6 lg:col-span-2"
    >
      <h2 className="font-heading text-[17px] font-semibold tracking-tight">Zahlungsdaten</h2>
      <p className="mt-1 text-[12px] text-muted-foreground">
        Wählen Sie Ihre Zahlungsart und den gewünschten Rechnungsversand.
      </p>

      {formError ? (
        <p
          role="alert"
          className="mt-4 rounded-2xl bg-destructive/10 px-4 py-3 text-[12.5px] font-medium text-destructive"
        >
          {formError}
        </p>
      ) : null}

      <div className="mt-6 grid gap-4 sm:grid-cols-2">
        <div className="space-y-2">
          <label htmlFor="payment-method" className="text-[12px] font-medium text-muted-foreground">
            Zahlungsart
          </label>
          <select
            id="payment-method"
            value={paymentMethod}
            onChange={(event) => {
              setPaymentMethod(event.target.value as PaymentMethod);
              setFieldErrors((prev) => ({ ...prev, paymentMethod: "", iban: "" }));
            }}
            aria-invalid={fieldErrors.paymentMethod ? true : undefined}
            aria-describedby={fieldErrors.paymentMethod ? "payment-method-error" : undefined}
            className={inputClass}
          >
            <option value="SEPA_DIRECT_DEBIT">SEPA-Lastschrift</option>
            <option value="BANK_TRANSFER">Überweisung</option>
          </select>
          {fieldErrors.paymentMethod ? (
            <p id="payment-method-error" className="text-[12px] text-destructive">
              {fieldErrors.paymentMethod}
            </p>
          ) : null}
        </div>

        <div className="space-y-2">
          <label htmlFor="invoice-delivery" className="text-[12px] font-medium text-muted-foreground">
            Rechnungsversand
          </label>
          <select
            id="invoice-delivery"
            value={invoiceDelivery}
            onChange={(event) => {
              setInvoiceDelivery(event.target.value as InvoiceDelivery);
              setFieldErrors((prev) => ({ ...prev, invoiceDelivery: "" }));
            }}
            aria-invalid={fieldErrors.invoiceDelivery ? true : undefined}
            aria-describedby={fieldErrors.invoiceDelivery ? "invoice-delivery-error" : undefined}
            className={inputClass}
          >
            <option value="EMAIL">E-Mail</option>
            <option value="POSTAL">Post</option>
          </select>
          {fieldErrors.invoiceDelivery ? (
            <p id="invoice-delivery-error" className="text-[12px] text-destructive">
              {fieldErrors.invoiceDelivery}
            </p>
          ) : null}
        </div>

        <div className="space-y-2">
          <label htmlFor="account-holder" className="text-[12px] font-medium text-muted-foreground">
            Kontoinhaber
          </label>
          <input
            id="account-holder"
            value={accountHolder}
            onChange={(event) => {
              setAccountHolder(event.target.value);
              setFieldErrors((prev) => ({ ...prev, accountHolder: "" }));
            }}
            autoComplete="name"
            aria-invalid={fieldErrors.accountHolder ? true : undefined}
            aria-describedby={fieldErrors.accountHolder ? "account-holder-error" : undefined}
            className={inputClass}
          />
          {fieldErrors.accountHolder ? (
            <p id="account-holder-error" className="text-[12px] text-destructive">
              {fieldErrors.accountHolder}
            </p>
          ) : null}
        </div>

        {isSepa ? (
          <div className="space-y-2">
            <label htmlFor="iban" className="text-[12px] font-medium text-muted-foreground">
              IBAN
            </label>
            <input
              id="iban"
              value={iban}
              onChange={(event) => {
                setIban(event.target.value);
                setFieldErrors((prev) => ({ ...prev, iban: "" }));
              }}
              placeholder="DE89 3704 0044 0532 0130 00"
              autoComplete="off"
              spellCheck={false}
              aria-invalid={fieldErrors.iban ? true : undefined}
              aria-describedby={fieldErrors.iban ? "iban-error" : undefined}
              className={`${inputClass} tnum`}
            />
            {fieldErrors.iban ? (
              <p id="iban-error" className="text-[12px] text-destructive">
                {fieldErrors.iban}
              </p>
            ) : null}
          </div>
        ) : null}
      </div>

      <div className="mt-5 rounded-2xl bg-secondary/60 px-4 py-3 text-[12px]">
        <p className="text-muted-foreground">SEPA-Mandatsreferenz</p>
        <p className="mt-0.5 font-medium text-foreground tnum">
          {payment.mandateReference} · erteilt am {formatDate(payment.mandateSignedOn)}
        </p>
      </div>

      <div className="mt-6 flex flex-wrap items-center gap-3">
        <button
          type="submit"
          disabled={!dirty || updatePayment.isPending}
          className="flex items-center gap-2 rounded-2xl bg-primary px-5 py-3 text-[13px] font-semibold text-primary-foreground transition-colors hover:bg-primary/90 disabled:cursor-not-allowed disabled:opacity-40"
        >
          <Check className="h-4 w-4" />
          Änderungen prüfen
        </button>
        <button
          type="button"
          onClick={reset}
          disabled={!dirty}
          className="rounded-2xl px-4 py-3 text-[13px] font-medium text-muted-foreground transition-colors hover:text-foreground disabled:opacity-40"
        >
          Zurücksetzen
        </button>
      </div>
    </form>
  );
}

function PasswordForm() {
  const changePassword = useChangePassword();
  const [current, setCurrent] = useState("");
  const [next, setNext] = useState("");
  const [repeat, setRepeat] = useState("");
  const [error, setError] = useState("");

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setError("");
    try {
      await changePassword.mutateAsync({
        data: {
          currentPassword: current,
          newPassword: next,
          confirmPassword: repeat,
        },
      });
    } catch (err) {
      if (err instanceof ApiError && err.status === 403 && err.code === "DEMO_READ_ONLY") {
        setError("");
        setCurrent("");
        setNext("");
        setRepeat("");
        toast.info("Demo-Version: Das Passwort wird nicht geändert.");
        return;
      }
      setError(mapPasswordError(err));
    }
  };

  return (
    <form
      onSubmit={(event) => void submit(event)}
      className="rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70"
    >
      <h2 className="font-heading text-[15px] font-semibold tracking-tight">Passwort ändern</h2>
      <div className="mt-4 space-y-3">
        <input
          type="password"
          aria-label="Aktuelles Passwort"
          placeholder="Aktuelles Passwort"
          autoComplete="current-password"
          value={current}
          onChange={(e) => setCurrent(e.target.value)}
          aria-invalid={error ? true : undefined}
          className={inputClass}
        />
        <input
          type="password"
          aria-label="Neues Passwort"
          placeholder="Neues Passwort"
          autoComplete="new-password"
          value={next}
          onChange={(e) => setNext(e.target.value)}
          aria-invalid={error ? true : undefined}
          className={inputClass}
        />
        <input
          type="password"
          aria-label="Neues Passwort wiederholen"
          placeholder="Neues Passwort wiederholen"
          autoComplete="new-password"
          value={repeat}
          onChange={(e) => setRepeat(e.target.value)}
          aria-invalid={error ? true : undefined}
          className={inputClass}
        />
      </div>
      {error ? (
        <p role="alert" className="mt-3 text-[12px] text-destructive">
          {error}
        </p>
      ) : null}
      <button
        type="submit"
        disabled={!current || !next || !repeat || changePassword.isPending}
        className="mt-4 w-full rounded-2xl bg-secondary px-4 py-3 text-[13px] font-semibold text-primary transition-colors hover:bg-secondary/70 disabled:cursor-not-allowed disabled:opacity-40"
      >
        Passwort ändern
      </button>
    </form>
  );
}
