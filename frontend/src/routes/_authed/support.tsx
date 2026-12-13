import { createFileRoute } from "@tanstack/react-router";
import { Building2, Clock, Mail, Phone } from "lucide-react";
import { useGetAccount, useGetSupportContent } from "@/api/generated/endpoints";
import PageHeader from "@/components/PageHeader";
import { Accordion, AccordionContent, AccordionItem, AccordionTrigger } from "@/components/ui/accordion";
import { useDocumentTitle } from "@/hooks/useDocumentTitle";

export const Route = createFileRoute("/_authed/support")({
  component: SupportPage,
});

function SupportPage() {
  const supportQuery = useGetSupportContent();
  const accountQuery = useGetAccount();
  useDocumentTitle("Support");

  if (supportQuery.isPending) {
    return (
      <div className="space-y-5">
        <div className="h-20 animate-pulse rounded-3xl bg-card/80 ring-1 ring-border/60" />
        <div className="grid gap-5 lg:grid-cols-3">
          <div className="h-[240px] animate-pulse rounded-3xl bg-card/80 ring-1 ring-border/60" />
          <div className="h-[320px] animate-pulse rounded-3xl bg-card/80 ring-1 ring-border/60 lg:col-span-2" />
        </div>
      </div>
    );
  }

  if (supportQuery.isError || !supportQuery.data) {
    return (
      <section className="rounded-3xl bg-card p-6 shadow-card ring-1 ring-border/70">
        <h1 className="font-heading text-xl font-semibold tracking-tight">Support-Inhalte nicht verfügbar</h1>
        <button
          type="button"
          onClick={() => void supportQuery.refetch()}
          className="mt-4 rounded-2xl bg-primary px-4 py-2.5 text-[13px] font-semibold text-primary-foreground transition-colors hover:bg-primary/90"
        >
          Erneut versuchen
        </button>
      </section>
    );
  }

  const { contact, faq } = supportQuery.data;
  const contractNumber = accountQuery.data?.contract.contractNumber;

  return (
    <div className="animate-rise-in space-y-5">
      <PageHeader
        eyebrow="Support"
        title="Wir sind für Sie da"
        description="Fragen zu Abrechnung, Zählerstand oder Vertrag beantworten wir gerne."
      />

      <div className="grid gap-5 lg:grid-cols-3">
        <div className="space-y-4 lg:col-span-1">
          <section className="rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70">
            <h2 className="font-heading text-[15px] font-semibold tracking-tight">Kontakt</h2>
            <ul className="mt-4 space-y-3 text-[12.5px]">
              <li className="flex items-start gap-2.5">
                <Building2 className="mt-0.5 h-4 w-4 shrink-0 text-primary" />
                <span>
                  <span className="block font-medium text-foreground">{contact.supplierName}</span>
                  <span className="block text-muted-foreground">
                    {contact.street}, {contact.postalCode} {contact.city}
                  </span>
                </span>
              </li>
              <li className="flex items-center gap-2.5">
                <Mail className="h-4 w-4 shrink-0 text-primary" />
                {contact.email}
              </li>
              <li className="flex items-center gap-2.5">
                <Phone className="h-4 w-4 shrink-0 text-primary" />
                {contact.phone}
              </li>
              <li className="flex items-center gap-2.5 text-muted-foreground">
                <Clock className="h-4 w-4 shrink-0 text-primary" />
                {contact.serviceHours}
              </li>
            </ul>
            {contractNumber ? (
              <p className="mt-4 text-[11px] leading-relaxed text-muted-foreground">
                Bitte halten Sie Ihre Vertragsnummer <span className="tnum">{contractNumber}</span> bereit.
              </p>
            ) : null}
          </section>

          <p className="rounded-3xl bg-secondary/70 px-4 py-3.5 text-[11.5px] leading-relaxed text-muted-foreground">
            Demo-Version: Kontaktdaten sind Beispieldaten.
          </p>
        </div>

        <section className="rounded-3xl bg-card p-5 shadow-card ring-1 ring-border/70 sm:p-6 lg:col-span-2">
          <h2 className="font-heading text-[17px] font-semibold tracking-tight">Häufige Fragen</h2>
          <Accordion type="single" collapsible className="mt-4">
            {faq.map((item) => (
              <AccordionItem key={item.question} value={item.question}>
                <AccordionTrigger className="text-left text-[13.5px]">{item.question}</AccordionTrigger>
                <AccordionContent className="text-[12.5px] leading-relaxed text-muted-foreground">
                  {item.answer}
                </AccordionContent>
              </AccordionItem>
            ))}
          </Accordion>
        </section>
      </div>
    </div>
  );
}
