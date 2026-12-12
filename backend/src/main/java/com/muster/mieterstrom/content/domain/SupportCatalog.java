package com.muster.mieterstrom.content.domain;

import com.muster.mieterstrom.content.api.SupportContent;
import java.util.List;

public final class SupportCatalog {

    private static final SupportContent CONTENT = new SupportContent(
            new SupportContent.Contact(
                    "MUSTER company GmbH",
                    "Musterstraße 1",
                    "70173",
                    "Stuttgart",
                    "service@muster-mieterstrom.example",
                    "+49 711 0000000",
                    "Mo–Fr 8:00–18:00"),
            List.of(
                    new SupportContent.FaqEntry(
                            "Wie wird mein Strom abgerechnet?",
                            "Monatlich nach dem tatsächlichen Verbrauch: ein Grundpreis und ein Arbeitspreis pro"
                                    + " Kilowattstunde. Es gibt keine monatliche Vorauszahlung und keine"
                                    + " Jahresendrechnung. Die Rechnung im Folgemonat entspricht diesem Verbrauch."),
                    new SupportContent.FaqEntry(
                            "Warum hat Solarstrom keinen eigenen Preis?",
                            "Der Tarif hat einen einheitlichen Arbeitspreis für den gesamten Verbrauch. Der"
                                    + " ausgewiesene Solaranteil zeigt, wie viel davon rechnerisch aus der Anlage auf"
                                    + " dem Dach stammt. Der Preis liegt bei 90 Prozent des genannten"
                                    + " Grundversorgungstarifs."),
                    new SupportContent.FaqEntry(
                            "Muss ich den Zählerstand selbst ablesen?",
                            "Nein. Das intelligente Messsystem übermittelt die Tageswerte automatisch. Im Portal"
                                    + " sehen Sie die Werte bis zum letzten verfügbaren Tag."),
                    new SupportContent.FaqEntry(
                            "Wann wird der Betrag abgebucht?",
                            "Die Rechnung wird am 2. des Folgemonats erstellt. Der Rechnungsbetrag wird per"
                                    + " SEPA-Lastschrift am 12. des Folgemonats eingezogen."),
                    new SupportContent.FaqEntry(
                            "Kann ich hier etwas ändern?",
                            "Nein. Das ist eine Demo mit einem festen Beispielkunden. Formulare werden geprüft,"
                                    + " Änderungen werden nicht gespeichert.")));

    private SupportCatalog() {}

    public static SupportContent supportContent() {
        return CONTENT;
    }
}
