// Exercise the production SPA through the loopback gateway started by browser_smoke.py.
import assert from 'node:assert/strict';
import { randomBytes, randomUUID } from 'node:crypto';
import { readFile } from 'node:fs/promises';
import { chromium } from 'playwright-core';

const [gateway, baseline, executablePath] = process.argv.slice(2);
const { eventId, runId } = JSON.parse(await readFile(baseline, 'utf8'));
const browser = await chromium.launch({ executablePath });
try {
  const page = await browser.newPage();
  page.setDefaultTimeout(20_000);
  const eventTitle = 'Local smoke ' + runId;
  for (const visit of ['direct', 'reload']) {
    const response = visit === 'direct'
      ? await page.goto(gateway + '/events/' + eventId)
      : await page.reload();
    assert.equal(response.status(), 200);
    const policy = response.headers()['content-security-policy'].split(';').map(s => s.trim());
    for (const directive of ["connect-src 'self'", "script-src 'self'", "frame-ancestors 'none'"]) {
      assert.ok(policy.includes(directive), 'Missing gateway policy: ' + directive);
    }
    await page.getByRole('heading', { name: eventTitle, exact: true }).waitFor();
  }
  await page.getByRole('link', { name: 'Sign in to reserve' }).click();
  await page.getByRole('link', { name: 'New to Ticketing? Register' }).click();
  await page.getByLabel('Full name').fill('Browser Smoke');
  try {
    await page.getByLabel('Email address').fill('browser-' + randomUUID() + '@example.com');
    await page.getByLabel('Password', { exact: true }).fill('Local1!' + randomBytes(20).toString('hex'));
  } catch {
    // A failed fill can include its input value in Playwright's call log.
    throw new Error('Could not fill the registration credentials.');
  }
  await page.getByRole('button', { name: 'Create account and sign in' }).click();
  await page.getByRole('button', { name: 'Reserve tickets' }).click();
  await page.getByRole('button', { name: 'Create order', exact: true }).click();
  await page.getByRole('button', { name: 'Simulate approved payment' }).click();
  await page.getByRole('heading', { name: 'My tickets' }).waitFor();
  const code = page.locator('article.ticket code');
  await code.waitFor();
  assert.ok((await code.innerText()).trim().length > 0, 'Missing issued ticket code');
  console.log('PASS: Chrome loaded and reloaded the live event, registered a buyer and displayed the paid ticket.');
} finally {
  await browser.close();
}
