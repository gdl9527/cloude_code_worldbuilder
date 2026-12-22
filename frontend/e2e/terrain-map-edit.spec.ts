import { expect, test } from '@playwright/test';

/**
 * Random terrain maps can be hand-edited: the editor starts from the generated
 * sketch, saving stores sketchJson while the map stays a terrain map, and the
 * tile then renders the edited sketch.
 */
test('随机地形地图：编辑 → 修改 → 保存后保持 terrain 类型', async ({ page }) => {
  const stamp = Date.now();
  await page.goto('/register');
  await page.getByPlaceholder('邮箱').fill(`terrain-edit-${stamp}@test.com`);
  await page.getByPlaceholder('昵称').fill('TE');
  await page.getByPlaceholder('密码（至少 8 位）').fill('secret123');
  await page.getByRole('button', { name: '注册', exact: true }).click();
  await expect(page).toHaveURL(/\/$/);

  await page.getByRole('button', { name: '新建世界' }).click();
  const worldDialog = page.locator('[role="dialog"]');
  await worldDialog.getByPlaceholder('世界名称').fill('T编辑世界');
  await worldDialog.getByRole('button', { name: '创建', exact: true }).click();
  await page.getByText('T编辑世界').click();
  await expect(page).toHaveURL(/\/worlds\/\d+$/);

  // Create a random terrain map.
  await page.getByRole('button', { name: '创建' }).click();
  await page.getByRole('button', { name: '新建地图' }).click();
  const mapDialog = page.locator('[role="dialog"]');
  await mapDialog.getByPlaceholder('地图名称').fill('随机大陆');
  await mapDialog.getByRole('button', { name: '创建', exact: true }).click();
  await expect(page.locator('.react-flow__node[data-id^="map-"]', { hasText: '随机大陆' })).toBeVisible();

  // Open the editor from the map list (pencil icon).
  await page.getByRole('tab', { name: /地图/ }).click();
  const row = page.locator('aside').locator('div.group', { hasText: '随机大陆' }).first();
  await row.getByTitle('编辑地图').click();
  await expect(page).toHaveURL(/\/maps\/\d+\/editor/);

  // Rename the map from the editor title bar.
  const mapNameInput = page.getByPlaceholder('地图名称');
  await expect(mapNameInput).toBeVisible();
  await mapNameInput.fill('雪域大陆');
  await mapNameInput.press('Enter');

  // The generated sketch is the starting point: place one more stamp (auto-selected).
  const canvas = page.getByTestId('sketch-canvas');
  await expect(canvas).toBeVisible();
  const box = (await canvas.boundingBox())!;
  const stampCount = await page.locator('svg g[transform]').count();
  await page.mouse.click(box.x + box.width * 0.1, box.y + box.height * 0.1);

  // The stamp edit bar appears.
  const nameInput = page.getByPlaceholder('自定义名称（如：白漫城）');
  await expect(nameInput).toBeVisible();
  await expect(page.locator('svg g[transform]')).toHaveCount(stampCount + 1);

  // Delete the selected stamp with the keyboard.
  await page.keyboard.press('Delete');
  await expect(nameInput).toBeHidden();
  await expect(page.locator('svg g[transform]')).toHaveCount(stampCount);

  // Place again and delete via the × handle on the icon.
  await page.getByRole('button', { name: '城镇' }).click();
  await page.mouse.click(box.x + box.width * 0.1, box.y + box.height * 0.1);
  await expect(nameInput).toBeVisible();
  await page.getByTestId('stamp-delete').click();
  await expect(nameInput).toBeHidden();
  await expect(page.locator('svg g[transform]')).toHaveCount(stampCount);

  // Place one more and name it like a place.
  await page.getByRole('button', { name: '城镇' }).click();
  await page.mouse.click(box.x + box.width * 0.1, box.y + box.height * 0.1);
  await expect(nameInput).toBeVisible();
  await nameInput.fill('白漫城');

  // Save.
  await page.getByRole('button', { name: '保存' }).click();
  await expect(page).toHaveURL(/\/worlds\/\d+$/, { timeout: 20_000 });

  const worldId = Number(page.url().match(/\/worlds\/(\d+)/)?.[1]);
  const response = await page.request.get(`/api/worlds/${worldId}/board`);
  expect(response.ok()).toBeTruthy();
  const board = await response.json();
  const map = board.maps.find((m: { name: string }) => m.name === '雪域大陆');
  expect(map).toBeTruthy();
  expect(map.mapStyle).toBe('terrain');
  expect(map.sketchJson).toBeTruthy();
  expect(map.sketchJson).toContain('stamp');
  expect(map.sketchJson).toContain('白漫城'); // custom place name persisted
  expect(map.imageId).toBeTruthy();

  // The world canvas tile shows the renamed map.
  await expect(
    page.locator('.react-flow__node[data-id^="map-"]', { hasText: '雪域大陆' }),
  ).toBeVisible();
});
