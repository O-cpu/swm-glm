interface DemoFooterProps {
  className?: string;
}

export default function DemoFooter({ className = "" }: DemoFooterProps) {
  return (
    <footer className={`w-full border-t border-border/60 text-[12px] text-muted-foreground ${className}`}>
      <div className="mx-auto flex w-full max-w-[1280px] flex-col gap-2 px-4 py-4 sm:flex-row sm:items-center sm:justify-between sm:px-6 lg:px-8">
        <div>
          <p className="font-medium text-foreground/80">
            Öffentliche Demo der fiktiven MUSTER company GmbH — alle Mess- und Abrechnungsdaten sind simuliert.
          </p>
        </div>
        <nav aria-label="Rechtliches und Technik" className="flex flex-wrap items-center gap-4 text-[12px]">
          <a
            href="/so-funktionierts/"
            className="underline-offset-4 transition-colors hover:text-foreground hover:underline"
          >
            So funktioniert&apos;s
          </a>
          <a href="/impressum/" className="underline-offset-4 transition-colors hover:text-foreground hover:underline">
            Impressum
          </a>
          <a
            href="/datenschutz/"
            className="underline-offset-4 transition-colors hover:text-foreground hover:underline"
          >
            Datenschutz
          </a>
        </nav>
      </div>
    </footer>
  );
}
