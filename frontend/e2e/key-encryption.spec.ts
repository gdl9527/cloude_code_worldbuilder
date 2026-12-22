import { expect, test } from '@playwright/test';

/**
 * Verifies the WebCrypto (browser) ↔ Java (backend) RSA-OAEP interop:
 * the key encrypted in the page must decrypt server-side and land in the
 * local keystore; clearing removes it again. No real provider key needed.
 */
test('密钥加密传输：浏览器加密 → 保存到本地加密文件 → 清除', async ({ page }) => {
  const stamp = Date.now();
  await page.goto('/register');
  await page.getByPlaceholder('邮箱').fill(`key-${stamp}@test.com`);
  await page.getByPlaceholder('昵称').fill('KEY');
  await page.getByPlaceholder('密码（至少 8 位）').fill('secret123');
  await page.getByRole('button', { name: '注册', exact: true }).click();
  await expect(page).toHaveURL(/\/$/);

  // Encrypt exactly like ImagePicker does (WebCrypto RSA-OAEP / SHA-256).
  const encrypted = await page.evaluate(async () => {
    const response = await fetch('/api/ai/public-key', { credentials: 'same-origin' });
    const dto = (await response.json()) as { publicKey: string };
    const binary = Uint8Array.from(atob(dto.publicKey), (c) => c.charCodeAt(0));
    const key = await crypto.subtle.importKey(
      'spki',
      binary,
      { name: 'RSA-OAEP', hash: 'SHA-256' },
      false,
      ['encrypt'],
    );
    const encrypted = await crypto.subtle.encrypt(
      { name: 'RSA-OAEP' },
      key,
      new TextEncoder().encode('sk-e2e-transport-key'),
    );
    return btoa(String.fromCharCode(...new Uint8Array(encrypted)));
  });

  // page.request bypasses the app's fetch wrapper, so attach the CSRF header manually.
  const cookies = await page.context().cookies();
  const csrf = cookies.find((c) => c.name === 'XSRF-TOKEN')?.value ?? '';
  const headers = { 'X-XSRF-TOKEN': decodeURIComponent(csrf) };

  const save = await page.request.put('/api/ai/settings', {
    data: { encryptedKey: encrypted },
    headers,
  });
  expect(save.ok()).toBeTruthy();
  expect((await save.json()).hasSavedKey).toBe(true);

  const read = await page.request.get('/api/ai/settings');
  expect((await read.json()).hasSavedKey).toBe(true);

  const clear = await page.request.delete('/api/ai/settings', { headers });
  expect(clear.ok()).toBeTruthy();
  expect((await clear.json()).hasSavedKey).toBe(false);

  // Garbage ciphertext must be rejected, not stored.
  const bad = await page.request.put('/api/ai/settings', {
    data: { encryptedKey: 'bm90LXZhbGlk' },
    headers,
  });
  expect(bad.status()).toBe(400);
});
