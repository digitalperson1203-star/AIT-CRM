process.chdir(__dirname);
const { chromium } = require("playwright"),
  assert = require("node:assert/strict");
(async () => {
  const b = await chromium.launch({ channel: "chrome" });
  const p = await b.newPage({
    viewport: { width: 1440, height: 935 },
    deviceScaleFactor: 0.65,
  });
  p.setDefaultTimeout(12000);
  p.on("pageerror", (e) => console.log(e.message));
  const button = (name) => p.getByRole("button", { name, exact: true });
  const click = async (n) => button(n).click();
  const fill = async (n, v) => p.getByLabel(n, { exact: true }).fill(v);
  const closed = () => p.locator("dialog").waitFor({ state: "detached" });
  try {
    await p.goto(
      process.env.AIT_WRITE_TEST
        ? "http://127.0.0.1:8879"
        : "http://127.0.0.1:8766",
    );
    await click("Explore demo");
    await p.getByText(/Today.s reminders/).waitFor();
    const times = await p
      .locator(".scheduled time")
      .evaluateAll((nodes) => nodes.map((n) => n.dateTime));
    assert.deepEqual(times, [...times].sort());
    assert(
      times.every((t) =>
        t.startsWith(
          new Date().toLocaleDateString("sv-SE", { timeZone: "Asia/Kolkata" }),
        ),
      ),
    );
    if (times.length) {
      await p.locator(".scheduled .pending").first().click();
      await click("Close");
    }
    await p.locator("#flash").waitFor({ state: "hidden" });
    await p.screenshot({ path: "../franchise.png" });
    await click("Prospects");
    await click("Arpit Rao");
    const next = p.getByRole("combobox", { name: "Next action" });
    await next.selectOption("Video meeting");
    assert.equal(await next.inputValue(), "Video meeting");
    await next.selectOption("");
    await fill("Custom action", "Visit franchise office");
    const values = () =>
      p
        .locator("dialog form")
        .evaluate((form) => new FormData(form).getAll("next"));
    assert.deepEqual(await values(), ["Visit franchise office"]);
    await next.selectOption("Send pamphlet");
    assert.deepEqual(await values(), ["Send pamphlet"]);
    await click("Close");
    await click("Add prospect");
    assert.equal(await next.inputValue(), "Introduction call");
    await click("Close");
    await click("Ishita Verma");
    await click("History");
    await click("Follow-up");
    await click("Close");
    await click("Follow-ups");
    await click("Media library");
    await p.getByText("Upload company material").waitFor();
    if (process.env.AIT_WRITE_TEST) {
      const ctx = await b.newContext({ baseURL: "http://127.0.0.1:8879" });
      const req = ctx.request;
      const csrf = async () => ({
        "X-CSRF-TOKEN": (await (await req.get("/api/session")).json()).token,
      });
      assert(
        (
          await req.post("/login", {
            form: { username: "arjun", password: "AIT-demo-only" },
            headers: await csrf(),
          })
        ).ok(),
      );
      const view = await (await req.get("/api/franchise")).json();
      const { id, rev } = view.leads.find((l) => l.owner === "arjun");
      for (const command of ["adminEdit", "correct"]) {
        assert.equal(
          (
            await req.post("/api/franchise", {
              headers: await csrf(),
              data: { id, rev, command, entryIndex: 0, correction: "Blocked" },
            })
          ).status(),
          403,
        );
      }
      await ctx.close();
      await click("Today");
      await click("Complete follow-up for Arpit Rao");
      await next.selectOption("Send pamphlet");
      const future = new Date(Date.now() + 86400000 + 330 * 60000)
        .toISOString()
        .slice(0, 16);
      await p.locator("dialog [name=due]").fill(future);
      await click("Complete & schedule");
      await closed();
      await p.getByText(/Completed today/).click();
      await p.locator(".finished .task").first().click();
      await p
        .locator("dialog")
        .getByText(/Completed: Video meeting/)
        .waitFor();
      await click("Close");
      await p.reload();
      await click("Follow-ups");
      await click("Complete follow-up for Arpit Rao");
      await p
        .getByText("Send pamphlet", { exact: true })
        .filter({ visible: true })
        .last()
        .waitFor();
      await p.locator("dialog input[type=checkbox]").uncheck();
      await click("Mark completed");
      await closed();
      await p.getByText(/Follow-up completed/).waitFor();
      await click("Prospects");
      await p
        .getByRole("row")
        .filter({ hasText: "Arpit Rao" })
        .getByText("Not scheduled")
        .waitFor();
      await click("Media library");
      await fill("Title", "Test image");
      await p.locator("input[type=file]").setInputFiles("public/logo.png");
      await click("Upload");
      await p.locator(".photo").waitFor();
      await click("Prospects");
      await click("Add prospect");
      await fill("Full name", "Fixture Prospect");
      await fill("Mobile / WhatsApp", "9000000099");
      await fill("Preferred city or district", "Pune");
      await p.locator("[name=consent]").check();
      await p.locator("dialog .primary").click();
      await closed();
      const chat = p.getByRole("link", { name: "WhatsApp Fixture Prospect" });
      await chat.waitFor();
      assert.equal(
        await chat.getAttribute("href"),
        "https://web.whatsapp.com/send?phone=919000000099",
      );
      await p.getByLabel("Open WhatsApp in").selectOption("app");
      assert.equal(
        await chat.getAttribute("href"),
        "whatsapp://send?phone=919000000099",
      );
      const mobile = await b.newPage({
        userAgent: "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 Mobile",
        viewport: { width: 390, height: 820 },
      });
      await mobile.goto("http://127.0.0.1:8879");
      await mobile.getByText("Explore demo").click();
      await mobile.getByLabel("Toggle sidebar").click();
      await mobile
        .getByRole("button", { name: "Prospects", exact: true })
        .click();
      assert.equal(
        await mobile
          .getByRole("link", { name: "WhatsApp Fixture Prospect" })
          .getAttribute("href"),
        "https://wa.me/919000000099",
      );
      await mobile.close();
      await click("Fixture Prospect");
      await click("Snooze 30 min");
      await closed();
      await click("Fixture Prospect");
      await p
        .locator("dialog textarea")
        .fill("Asked about territory availability");
      await p.locator("dialog select[name=stage]").selectOption("Interested");
      await click("Save follow-up");
      await closed();
      await click("Media library");
      await click("Share");
      await p.getByText("Fixture Prospect · Pune").click();
      await p.getByText("Record draft").waitFor();
      await click("Record draft");
      await p.getByText(/Draft recorded/).waitFor();
      await click("History");
      await p.getByText(/WhatsApp draft prepared/).waitFor();
      await click("Close");
      await p.reload();
      await click("Prospects");
      await click("Fixture Prospect");
      await click("History");
      const event = p
        .locator(".event")
        .filter({ hasText: "Asked about territory" });
      await event.getByText("Edit notes").click();
      await event.locator("textarea").fill("Corrected territory request");
      await click("Save correction");
      await closed();
      await click("Edit Fixture Prospect");
      await p.locator("dialog select[name=stage]").selectOption("Meeting");
      await p.locator("dialog [name=due]").fill(future);
      await click("Save profile");
      await closed();
      await p.reload();
      await click("Prospects");
      await click("Edit Fixture Prospect");
      assert.equal(
        await p.locator("dialog select[name=stage]").inputValue(),
        "Meeting",
      );
      assert.equal(await p.locator("dialog [name=due]").inputValue(), future);
      await click("History");
      await p
        .locator(".event > p")
        .filter({ hasText: "Corrected territory request" })
        .first()
        .waitFor();
      await click("Close");
      await click("Media library");
      await p.getByText("Edit material").first().click();
      await fill("Material title", "Updated brochure");
      await click("Save material");
      await p.getByRole("heading", { name: "Updated brochure" }).waitFor();
      await click("Prospects");
      await click("Fixture Prospect");
      await click("Close");
    }
    await click("Today");
    await p.locator("#flash").waitFor({ state: "hidden" });
    await p.setViewportSize({ width: 375, height: 812 });
    assert(await p.evaluate(() => document.body.scrollWidth <= 375));
    await p.screenshot({ path: "../.tools/fran-mobile.png" });
    console.log("Franchise checks passed");
  } catch (e) {
    console.log(e.message, (await p.locator("body").innerText()).slice(-460));
    process.exitCode = 1;
  } finally {
    await b.close();
  }
})();
