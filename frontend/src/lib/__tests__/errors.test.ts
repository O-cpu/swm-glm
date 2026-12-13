import { describe, expect, it } from "vitest";
import { mapApiFieldErrors, mapFieldErrorCode, mapLoginError, mapPasswordError } from "@/api/errors";
import { ApiError } from "@/api/httpClient";

describe("API error code mapping (Appendix B)", () => {
  it("maps every documented validation field code to exact Appendix B German copy", () => {
    expect(mapFieldErrorCode("iban.required")).toBe("Bitte geben Sie eine IBAN ein.");
    expect(mapFieldErrorCode("iban.invalid")).toBe("Die IBAN ist ungültig.");
    expect(mapFieldErrorCode("accountHolder.required")).toBe("Bitte geben Sie den Kontoinhaber ein.");
    expect(mapFieldErrorCode("accountHolder.invalid")).toBe("Der Kontoinhaber enthält ungültige Zeichen.");
    expect(mapFieldErrorCode("paymentMethod.invalid")).toBe("Bitte wählen Sie eine gültige Zahlungsart.");
    expect(mapFieldErrorCode("invoiceDelivery.invalid")).toBe("Bitte wählen Sie eine gültige Versandart.");
    expect(mapFieldErrorCode("password.mismatch")).toBe("Die Passwörter stimmen nicht überein.");
    expect(mapFieldErrorCode("password.policy")).toBe(
      "Das neue Passwort muss mindestens 8 Zeichen lang sein und einen Buchstaben und eine Ziffer enthalten.",
    );
    expect(mapFieldErrorCode("password.unchanged")).toBe("Das neue Passwort muss sich vom bisherigen unterscheiden.");
    expect(mapFieldErrorCode("password.wrong")).toBe("Das aktuelle Passwort ist nicht korrekt.");
  });

  it("maps multi-field validation errors from ApiError into a field dictionary", () => {
    const err = new ApiError(422, {
      status: 422,
      code: "VALIDATION_ERROR",
      title: "Validation failed",
      errors: [
        { field: "accountHolder", message: "accountHolder.required" },
        { field: "iban", message: "iban.invalid" },
      ],
    });
    expect(mapApiFieldErrors(err)).toEqual({
      accountHolder: "Bitte geben Sie den Kontoinhaber ein.",
      iban: "Die IBAN ist ungültig.",
    });
  });

  it("maps login and password API errors", () => {
    expect(
      mapLoginError(new ApiError(401, { status: 401, code: "INVALID_CREDENTIALS", title: "Invalid credentials" })),
    ).toBe("Benutzername oder Passwort ist falsch.");
    expect(
      mapLoginError(new ApiError(429, { status: 429, code: "RATE_LIMITED", title: "Too many requests" })),
    ).toContain("Zu viele Anmeldeversuche");
    expect(
      mapPasswordError(
        new ApiError(401, {
          status: 401,
          code: "INVALID_CREDENTIALS",
          title: "Invalid credentials",
          errors: [{ field: "currentPassword", message: "password.wrong" }],
        }),
      ),
    ).toBe("Das aktuelle Passwort ist nicht korrekt.");
    expect(
      mapPasswordError(
        new ApiError(422, {
          status: 422,
          code: "VALIDATION_ERROR",
          title: "Validation failed",
          errors: [{ field: "newPassword", message: "password.policy" }],
        }),
      ),
    ).toBe("Das neue Passwort muss mindestens 8 Zeichen lang sein und einen Buchstaben und eine Ziffer enthalten.");
  });
});
