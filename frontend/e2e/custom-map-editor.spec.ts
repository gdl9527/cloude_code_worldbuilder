import { expect, test } from '@playwright/test';

/**
 * Custom map editor journey: create a custom map, place terrain stamps, draw a
 * brush stroke, save — the world tile must then show the sketch image and the
 * backend must hold sketchJson + imageId.
 */
test('自定义地图：创建 → 绘制 → 保存 → 板块显示草图', async ({ page }) => {
  const stamp = Date.now();
  await page.goto('/register');
  await page.getByPlaceholder('邮箱').fill(`editor-${stamp}@test.com`);
  await page.getByPlaceholder('昵称').fill('ED');
  await page.getByPlaceholder('密码（至少 8 位）').fill('secret123');
  await page.getByRole('button', { name: '注册', exact: true }).click();
  await expect(page).toHaveURL(/\/$/);

  await page.getByRole('button', { name: '新建世界' }).click();
  const worldDialog = page.locator('[role="dialog"]');
  await worldDialog.getByPlaceholder('世界名称').fill('E编辑世界');
  await worldDialog.getByRole('button', { name: '创建', exact: true }).click();
  await page.getByText('E编辑世界').click();
  await expect(page).toHaveURL(/\/worlds\/\d+$/);

  // Create a custom (hand-drawn) map.
  await page.getByRole('button', { name: '创建' }).click();
  await page.getByRole('button', { name: '新建地图' }).click();
  const mapDialog = page.locator('[role="dialog"]');
  await mapDialog.getByRole('button', { name: '自定义绘制' }).click();
  await mapDialog.getByPlaceholder('地图名称').fill('手绘大陆');
  await mapDialog.getByRole('button', { name: '创建并开始绘制' }).click();
  await expect(page).toHaveURL(/\/maps\/\d+\/editor/);

  // Place two mountain stamps (default tool).
  const canvas = page.getByTestId('sketch-canvas');
  await expect(canvas).toBeVisible();
  const box = (await canvas.boundingBox())!;
  await page.mouse.click(box.x + box.width * 0.3, box.y + box.height * 0.3);
  await page.mouse.click(box.x + box.width * 0.6, box.y + box.height * 0.5);

  // Draw a brush stroke.
  await page.getByRole('button', { name: '画笔' }).click();
  await page.mouse.move(box.x + box.width * 0.2, box.y + box.height * 0.7);
  await page.mouse.down();
  await page.mouse.move(box.x + box.width * 0.8, box.y + box.height * 0.7, { steps: 10 });
  await page.mouse.up();

  // Save: sketchJson + PNG upload + imageId, then back to the world.
  await page.getByRole('button', { name: '保存' }).click();
  await expect(page).toHaveURL(/\/worlds\/\d+$/, { timeout: 20_000 });

  const worldId = Number(page.url().match(/\/worlds\/(\d+)/)?.[1]);
  const response = await page.request.get(`/api/worlds/${worldId}/board`);
  expect(response.ok()).toBeTruthy();
  const board = await response.json();
  const customMap = board.maps.find((m: { name: string }) => m.name === '手绘大陆');
  expect(customMap).toBeTruthy();
  expect(customMap.mapStyle).toBe('custom');
  expect(customMap.imageId).toBeTruthy();
  expect(customMap.sketchJson).toContain('stamp');
  expect(customMap.sketchJson).toContain('path');

  // The tile shows the sketch image.
  const tile = page.locator('.react-flow__node[data-id^="map-"]', { hasText: '手绘大陆' });
  await expect(tile.locator('img')).toBeVisible({ timeout: 15_000 });
});
