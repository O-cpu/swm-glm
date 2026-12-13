import { ApiError } from "@/api/httpClient";

const FIELD_CODE_MESSAGES: Record<string, string> = {
  "iban.required": "Bitte geben Sie eine IBAN ein.",
  "iban.invalid": "Die IBAN ist ungültig.",
  "accountHolder.required": "Bitte geben Sie den Kontoinhaber ein.",
  "accountHolder.invalid": "Der Kontoinhaber enthält ungültige Zeichen.",
  "paymentMethod.invalid": "Bitte wählen Sie eine gültige Zahlungsart.",
  "invoiceDelivery.invalid": "Bitte wählen Sie eine gültige Versandart.",
  "password.mismatch": "Die Passwörter stimmen nicht überein.",
  "password.policy":
    "Das neue Passwort muss mindestens 8 Zeichen lang sein und einen Buchstaben und eine Ziffer enthalten.",
  "password.unchanged": "Das neue Passwort muss sich vom bisherigen unterscheiden.",
  "password.wrong": "Das aktuelle Passwort ist nicht korrekt.",
};

export function mapFieldErrorCode(code: string): string {
  return FIELD_CODE_MESSAGES[code] ?? "Bitte prüfen Sie Ihre Eingabe.";
}

export function mapApiFieldErrors(error: unknown): Record<string, string> {
  if (!(error instanceof ApiError)) {
    return {};
  }
  const result: Record<string, string> = {};
  for (const item of error.errors) {
    if (!(item.field in result)) {
      result[item.field] = mapFieldErrorCode(item.message);
    }
  }
  return result;
}

export function mapLoginError(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.code === "INVALID_CREDENTIALS") {
      return "Benutzername oder Passwort ist falsch.";
    }
    if (error.code === "RATE_LIMITED") {
      return "Zu viele Anmeldeversuche. Bitte warten Sie einen Moment.";
    }
  }
  return "Anmeldung derzeit nicht möglich. Bitte versuchen Sie es erneut.";
}

export function mapPasswordError(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.errors.length > 0) {
      return mapFieldErrorCode(error.errors[0].message);
    }
    if (error.code === "INVALID_CREDENTIALS") {
      return mapFieldErrorCode("password.wrong");
    }
    if (error.code === "RATE_LIMITED") {
      return "Zu viele Versuche. Bitte warten Sie einen Moment.";
    }
  }
  return "Die Anfrage konnte nicht verarbeitet werden.";
}
