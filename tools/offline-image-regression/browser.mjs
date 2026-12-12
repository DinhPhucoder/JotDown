import assert from 'node:assert/strict';
import { pathToFileURL } from 'node:url';

// Reuse an installed Playwright package; this project adds no dependency.
const { chromium } = await import(pathToFileURL(process.env.PLAYWRIGHT_MODULE).href);
const origin = process.env.JOTDOWN_UI_URL || 'http://localhost:5177';
assert(['localhost', '127.0.0.1'].includes(new URL(origin).hostname), 'Use a local frontend and isolated fixture backend');
const scenario = process.argv[2] || 'new';
assert(['new', 'upload-retry', 'existing'].includes(scenario));
const png = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aY9sAAAAASUVORK5CYII=', 'base64');
const title = `offline-image-${scenario}-${Date.now()}`;
const browser = await chromium.launch({ headless: true });
const context = await browser.newContext();
const page = await context.newPage();
let rejectUpload = scenario === 'upload-retry';
let uploaded = 0;
let failedUploads = 0;
const pushes = [];
page.on('response', async response => {
  if (response.url().includes('/api/')) console.log(response.status(), new URL(response.url()).pathname);
  if (response.url().endsWith('/sync/push')) pushes.push(await response.json());
});
// Only the external Cloudinary boundary is simulated. All app API calls are real.
await page.route('https://api.cloudinary.com/**', async route => {
  if (rejectUpload) {
    failedUploads++;
    return route.fulfill({ status: 503, json: { error: { message: 'Fixture upload unavailable' } } });
  }
  uploaded++;
  return route.fulfill({ json: { secure_url: `https://res.cloudinary.com/offline-image-fixture/image/upload/note-attachments/${title}.png`, bytes: png.length, format: 'png', original_filename: title } });
});
await page.route('https://res.cloudinary.com/offline-image-fixture/**', route => route.fulfill({ contentType: 'image/png', body: png }));
const card = () => page.locator('.note-card').filter({ hasText: title });
async function waitForImage() {
  await card().locator('img').waitFor({ timeout: 20000 });
  await page.waitForFunction(name => {
    const note = [...document.querySelectorAll('.note-card')].find(el => el.textContent.includes(name));
    return [...(note?.querySelectorAll('img') || [])].some(img => img.complete && img.naturalWidth > 0 && img.src.startsWith('https://'));
  }, title, { timeout: 20000 });
}
try {
  await page.goto(`${origin}/login`);
  await page.locator('input[name=email]').fill(process.env.JOTDOWN_FIXTURE_EMAIL || 'sync1@example.invalid');
  await page.locator('input[name=password]').fill(process.env.JOTDOWN_FIXTURE_PASSWORD || 'password');
  // Let the initial empty-queue pull finish before changing the network.
  await Promise.all([
    page.waitForResponse(r => r.url().includes('/sync/pull') && r.ok()),
    (async () => {
      await page.getByRole('button', { name: 'Đăng nhập', exact: true }).click();
      await page.waitForURL('**/notes');
      await page.getByRole('button', { name: 'Tạo ghi chú mới', exact: true }).waitFor();
    })(),
  ]);
  if (scenario !== 'existing') await context.setOffline(true);
  await page.getByRole('button', { name: 'Tạo ghi chú mới', exact: true }).click();
  await page.getByPlaceholder('Tiêu đề', { exact: true }).fill(title);
  const onlineCreate = scenario === 'existing'
    ? page.waitForResponse(r => /\/v1\/notes$/.test(r.url()) && r.request().method() === 'POST' && r.status() === 201)
    : null;
  await page.getByRole('button', { name: 'Đóng', exact: true }).click();
  await card().waitFor();
  if (scenario === 'existing') {
    await onlineCreate;
    const settledPull = page.waitForResponse(r => r.url().includes('/sync/pull') && r.ok());
    await page.reload();
    await settledPull;
    await card().waitFor();
    await context.setOffline(true);
  }
  await card().click();
  await page.locator('input[type=file]').setInputFiles({ name: `${title}.png`, mimeType: 'image/png', buffer: png });
  await page.locator('.note-editor-modal img').first().waitFor();
  await page.getByRole('button', { name: 'Đóng', exact: true }).click();
  const sync = page.waitForResponse(r => r.url().endsWith('/sync/push') && r.ok());
  const uploadFailure = scenario === 'upload-retry'
    ? page.waitForResponse(r => r.url().startsWith('https://api.cloudinary.com/') && r.status() === 503)
    : null;
  await context.setOffline(false);
  await sync;
  if (scenario === 'upload-retry') {
    // Failure must preserve enough durable state for a reload and a later retry.
    await uploadFailure;
    const reloadedUploadFailure = page.waitForResponse(r => r.url().startsWith('https://api.cloudinary.com/') && r.status() === 503);
    await page.reload();
    await reloadedUploadFailure;
    assert(failedUploads >= 2, 'Failed upload must be retried from durable state after reload');
    assert.equal(uploaded, 0);
    rejectUpload = false;
    await page.reload();
  }
  await waitForImage();
  await page.reload();
  await waitForImage();
  assert.equal(await card().count(), 1, 'Reload must keep one note and its uploaded image');
  assert.equal(uploaded, 1, 'Successful upload must not be repeated after reload');
  const createdAcknowledgements = pushes.flatMap(p => p.created || []);
  assert.equal(createdAcknowledgements.length, scenario === 'existing' ? 0 : 1, 'Reload must not replay an acknowledged CREATE');
  console.log(JSON.stringify({ scenario, pass: true, imageSurvivedReload: true, failedUploads, createdAcknowledgements }));
} catch (error) {
  console.log('Failure URL:', page.url());
  console.log((await page.locator('body').innerText()).slice(0, 1500));
  throw error;
} finally {
  await browser.close();
}
