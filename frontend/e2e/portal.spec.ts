import { readFileSync } from "node:fs";
import { expect, test } from "@playwright/test";

test.describe("Static SEO pages, public routes, and security headers", () => {
  test("serves raw HTML for /so-funktionierts/, legal pages, OpenAPI, and blocks /actuator", async ({ request }) => {
    const howItWorks = await request.get("/so-funktionierts/");
    expect(howItWorks.status()).toBe(200);
    expect(howItWorks.headers()["content-type"]).toContain("text/html");
    expect(howItWorks.headers()["x-content-type-options"]).toBe("nosniff");
    expect(howItWorks.headers()["referrer-policy"]).toBe("no-referrer");
    expect(howItWorks.headers()["x-frame-options"]).toBe("DENY");

    const html = await howItWorks.text();
    for (const required of ["Mieterstrom", "SonarCloud", "Trivy", "OpenAPI", "/swagger-ui", "MUSTER company GmbH"]) {
      expect(html).toContain(required);
    }

    const impressum = await request.get("/impressum/");
    expect(impressum.status()).toBe(200);
    const impressumHtml = await impressum.text();
    for (const placeholder of [
      "TODO_OPERATOR_NAME",
      "TODO_OPERATOR_ADDRESS",
      "TODO_OPERATOR_EMAIL",
      "TODO_OPERATOR_PHONE",
    ]) {
      expect(impressumHtml).toContain(placeholder);
    }

    const datenschutz = await request.get("/datenschutz/");
    expect(datenschutz.status()).toBe(200);
    const datenschutzHtml = await datenschutz.text();
    expect(datenschutzHtml).toContain("HttpOnly");
    expect(datenschutzHtml).toContain("demo-user");

    const robots = await request.get("/robots.txt");
    expect(robots.status()).toBe(200);
    const robotsTxt = await robots.text();
    expect(robotsTxt).toContain("Allow: /so-funktionierts/");
    // Caddy renders the absolute URLs from DOMAIN so search engines get a valid sitemap reference.
    expect(robotsTxt).toContain("Sitemap: https://e2e.mieterstrom.test/sitemap.xml");
    expect(robotsTxt).not.toContain("{{");

    // Same for the sitemap itself: exactly the five public URLs, absolute, template fully rendered.
    const sitemap = await request.get("/sitemap.xml");
    expect(sitemap.status()).toBe(200);
    const sitemapXml = await sitemap.text();
    const locations = [...sitemapXml.matchAll(/<loc>([^<]+)<\/loc>/g)].map((match) => match[1]);
    expect(locations).toEqual([
      "https://e2e.mieterstrom.test/",
      "https://e2e.mieterstrom.test/login",
      "https://e2e.mieterstrom.test/so-funktionierts/",
      "https://e2e.mieterstrom.test/impressum/",
      "https://e2e.mieterstrom.test/datenschutz/",
    ]);

    const buildInfo = await request.get("/api/v1/public/build");
    expect(buildInfo.status()).toBe(200);
    const buildJson = (await buildInfo.json()) as { version: string; commit: string; time: string };
    expect(buildJson.version).toBeTruthy();
    expect(buildJson.commit).toBeTruthy();

    const apiDocs = await request.get("/v3/api-docs");
    expect(apiDocs.status()).toBe(200);
    expect(await apiDocs.text()).toContain("Mieterstrom Tenant Portal API");

    const swaggerUi = await request.get("/swagger-ui/index.html");
    expect(swaggerUi.status()).toBe(200);

    // Actuator must never be exposed publicly via Caddy.
    const actuator = await request.get("/actuator/health");
    expect(actuator.status()).toBe(404);
  });
});

test.describe("Mieterstrom portal golden-clock flows (2026-12-11T10:15:00+01:00)", () => {
  test("covers login, dashboard, drill-down, PDF download, read-only profile, password policy, responsive viewports, and logout", async ({
    page,
  }) => {
    // Scenario 1: Unauthenticated visit redirects to /login; login lands on dashboard with golden figures.
    await page.setViewportSize({ width: 1280, height: 800 });
    await page.goto("/");
    await expect(page).toHaveURL(/\/login/);

    // Verify login fits 390px mobile viewport without horizontal overflow.
    await page.setViewportSize({ width: 390, height: 844 });
    const loginOverflow = await page.evaluate(() => document.documentElement.scrollWidth > window.innerWidth);
    expect(loginOverflow).toBe(false);

    await page.setViewportSize({ width: 1280, height: 800 });
    await page.getByLabel("Benutzername").fill("demo-user");
    await page.getByLabel("Passwort").fill("demo-user123");
    await page.getByRole("button", { name: "Anmelden" }).click();

    await expect(page).toHaveURL(/\/$/);
    await expect(page.getByText(/97,37/).first()).toBeVisible();
    await expect(page.getByText(/RE-2026-11/).first()).toBeVisible();
    await expect(page.getByText(/107,68/).first()).toBeVisible();
    await expect(page.getByText(/1\.253 kWh/).first()).toBeVisible();
    await expect(page.getByText(/34,27 ct\/kWh/).first()).toBeVisible();
    await expect(page.getByText(/11,25/).first()).toBeVisible();
    await expect(page.getByText("Lastschrift angekündigt").first()).toBeVisible();

    // Verify zero horizontal overflow at both 1280px and 390px on the dashboard.
    expect(await page.evaluate(() => document.documentElement.scrollWidth > window.innerWidth)).toBe(false);
    await page.setViewportSize({ width: 390, height: 844 });
    expect(await page.evaluate(() => document.documentElement.scrollWidth > window.innerWidth)).toBe(false);
    await page.setViewportSize({ width: 1280, height: 800 });

    // Scenario 2: Verbrauch drill-down 2026 -> November 2026 -> invoice hint.
    await page.getByRole("link", { name: "Verbrauch" }).first().click();
    await expect(page).toHaveURL(/\/verbrauch/);
    await expect(page.getByText("Verbrauch nach Jahren")).toBeVisible();
    await page.getByRole("button", { name: "2026", exact: true }).click();
    await expect(page.getByText("Monate 2026")).toBeVisible();
    await page.getByRole("button", { name: "November 2026" }).click();
    await expect(page.getByText("Entspricht Rechnung RE-2026-11.")).toBeVisible();

    // Day level (click the last bar, 30 November): Appendix B day hint, and spec 7.3 requires the
    // UI to say that the rounded day amounts are not what the monthly invoice is made of.
    await page.locator(".recharts-bar-rectangle path.recharts-rectangle").nth(29).click();
    await expect(page.getByRole("heading", { name: "30.11.2026" })).toBeVisible();
    await expect(
      page.getByText("Nur Arbeitspreis. Der Grundpreis wird mit der Monatsrechnung berechnet."),
    ).toBeVisible();
    await expect(page.getByText("nicht aus der Summe der Tagesbeträge")).toBeVisible();

    // Scenario 3: Download November 2026 PDF and verify real %PDF bytes.
    await page.getByRole("link", { name: "Rechnungen" }).first().click();
    await expect(page).toHaveURL(/\/rechnungen/);
    const downloadPromise = page.waitForEvent("download");
    await page.getByRole("button", { name: "Rechnung RE-2026-11 als PDF herunterladen" }).click();
    const download = await downloadPromise;
    expect(download.suggestedFilename()).toBe("Rechnung_RE-2026-11.pdf");
    const downloadPath = await download.path();
    expect(downloadPath).toBeTruthy();
    const pdfHeader = readFileSync(downloadPath!).subarray(0, 4).toString("ascii");
    expect(pdfHeader).toBe("%PDF");
    await expect(page.getByText("Rechnung als PDF gespeichert")).toBeVisible();

    // Scenario 4: Submit valid new IBAN -> demo toast -> reload -> original IBAN preserved.
    await page.getByRole("link", { name: "Profil" }).first().click();
    await expect(page).toHaveURL(/\/profil/);
    const ibanInput = page.getByLabel("IBAN");
    await expect(ibanInput).toHaveValue("DE89370400440532013000");
    await ibanInput.fill("DE12500105170648489890");
    await page.getByRole("button", { name: "Änderungen prüfen" }).click();
    await expect(page.getByText("Demo-Version: Die Eingaben sind gültig und werden nicht gespeichert.")).toBeVisible();

    await page.reload();
    await expect(page.getByLabel("IBAN")).toHaveValue("DE89370400440532013000");

    // Scenario 5: Submit too-short password -> Appendix B policy error.
    await page.getByLabel("Aktuelles Passwort").fill("demo-user123");
    await page.getByLabel("Neues Passwort", { exact: true }).fill("short1");
    await page.getByLabel("Neues Passwort wiederholen").fill("short1");
    await page.getByRole("button", { name: "Passwort ändern" }).click();
    await expect(
      page.getByText(
        "Das neue Passwort muss mindestens 8 Zeichen lang sein und einen Buchstaben und eine Ziffer enthalten.",
      ),
    ).toBeVisible();

    // Verify Support loads Appendix B FAQ from backend.
    await page.getByRole("link", { name: "Support" }).first().click();
    await expect(page).toHaveURL(/\/support/);
    await expect(page.getByText("Warum hat Solarstrom keinen eigenen Preis?")).toBeVisible();

    // Scenario 6: Log out and confirm private route redirects to /login.
    await page.getByRole("button", { name: "Abmelden" }).click();
    await expect(page).toHaveURL(/\/login/);
    await page.goto("/rechnungen");
    await expect(page).toHaveURL(/\/login/);
  });
});
