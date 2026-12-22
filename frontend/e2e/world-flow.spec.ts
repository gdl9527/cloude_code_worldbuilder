import { expect, test, type Page } from '@playwright/test';

/**
 * Core user journey:
 * 注册 → 建世界 → 建地图 → 建人物 → 侧栏拖入定位 → 地图内拖动 →
 * 刷新核对 → 建事件（参与人物）→ 时间线筛选 → 搜索聚焦。
 */

const stamp = Date.now();
const EMAIL = `e2e-${stamp}@test.com`;
const PASSWORD = 'secret123';

async function boardOf(page: Page): Promise<{
  world: { id: number };
  maps: { id: number; name: string }[];
  characters: { id: number; name: string; placement: { mapId: number; x: number; y: number } | null }[];
}> {
  const worldId = Number(page.url().match(/\/worlds\/(\d+)/)?.[1]);
  const response = await page.request.get(`/api/worlds/${worldId}/board`);
  expect(response.ok()).toBeTruthy();
  return response.json();
}

test('完整创作路径：世界 → 地图 → 人物拖放 → 事件 → 时间线 → 搜索', async ({ page }) => {
  // ---- 注册 ----
  await page.goto('/register');
  await page.getByPlaceholder('邮箱').fill(EMAIL);
  await page.getByPlaceholder('昵称').fill('E2E用户');
  await page.getByPlaceholder('密码（至少 8 位）').fill(PASSWORD);
  await page.getByRole('button', { name: '注册', exact: true }).click();
  await expect(page).toHaveURL(/\/$/, { timeout: 15_000 });

  // ---- 建世界 ----
  await page.getByRole('button', { name: '新建世界' }).click();
  const worldDialog = page.locator('[role="dialog"]');
  await worldDialog.getByPlaceholder('世界名称').fill('E2E世界');
  await worldDialog.getByRole('button', { name: '创建', exact: true }).click();
  await page.getByText('E2E世界').click();
  await expect(page).toHaveURL(/\/worlds\/\d+$/);

  // ---- 建地图（世界自带一张默认地图）----
  await page.getByRole('button', { name: '创建' }).click();
  await page.getByRole('button', { name: '新建地图' }).click();
  const mapDialog = page.locator('[role="dialog"]');
  await mapDialog.getByPlaceholder('地图名称').fill('E2E地图');
  await mapDialog.getByRole('button', { name: '创建', exact: true }).click();
  await expect(
    page.locator('.react-flow__node[data-id^="map-"]', { hasText: 'E2E地图' }),
  ).toBeVisible({ timeout: 15_000 });

  // ---- 建人物 ----
  await page.getByRole('button', { name: '创建' }).click();
  await page.getByRole('button', { name: '新建人物' }).click();
  const charDialog = page.locator('[role="dialog"]');
  await charDialog.getByPlaceholder('人物姓名').fill('E2E角色');
  await charDialog.getByRole('button', { name: '创建', exact: true }).click();
  await page.getByRole('tab', { name: /人物/ }).click();
  await expect(page.locator('aside').getByText('E2E角色', { exact: true })).toBeVisible();

  // ---- 从侧栏拖到地图 ----
  await page.waitForTimeout(800); // let fitView settle
  const mapNode = page.locator('.react-flow__node[data-id^="map-"]', { hasText: 'E2E地图' });
  const source = page.locator('aside').getByText('E2E角色', { exact: true });
  await source.dragTo(mapNode);
  await expect(page.getByText('已把 E2E角色 放到「E2E地图」')).toBeVisible({ timeout: 15_000 });
  await expect(page.locator('.react-flow__node[data-id^="pin-"]')).toBeVisible();

  // ---- API 核对定位已保存 ----
  let board = await boardOf(page);
  const placed = board.characters.find((c) => c.name === 'E2E角色')?.placement;
  expect(placed).not.toBeNull();
  expect(placed!.x).toBeGreaterThan(0);
  expect(placed!.x).toBeLessThan(1);

  // ---- 地图内拖动头像，位置应变化 ----
  const pin = page.locator('.react-flow__node[data-id^="pin-"]');
  const before = await pin.boundingBox();
  expect(before).not.toBeNull();
  await page.mouse.move(before!.x + before!.width / 2, before!.y + before!.height / 2);
  await page.mouse.down();
  await page.mouse.move(before!.x + before!.width / 2 + 60, before!.y + before!.height / 2 + 40, { steps: 8 });
  await page.mouse.up();
  await page.waitForTimeout(500);

  board = await boardOf(page);
  const moved = board.characters.find((c) => c.name === 'E2E角色')?.placement;
  expect(moved).not.toBeNull();
  expect(moved!.x).not.toBeCloseTo(placed!.x, 2);
  expect(moved!.y).not.toBeCloseTo(placed!.y, 2);

  // ---- 刷新后位置保持 ----
  await page.reload();
  await expect(page.locator('.react-flow__node[data-id^="pin-"]')).toBeVisible({ timeout: 15_000 });
  const afterReload = await boardOf(page);
  expect(afterReload.characters.find((c) => c.name === 'E2E角色')?.placement?.x).toBeCloseTo(moved!.x, 4);

  // ---- 建事件（含参与人物）----
  await page.getByRole('button', { name: '创建' }).click();
  await page.getByRole('button', { name: '新建事件' }).click();
  const eventDialog = page.locator('[role="dialog"]');
  await eventDialog.getByPlaceholder('事件标题').fill('E2E事件');
  await eventDialog.getByPlaceholder('时间文本（如：第三纪元 102 年春）').fill('第一年');
  await eventDialog.getByRole('button', { name: 'E2E角色' }).click(); // participant chip
  await eventDialog.getByRole('button', { name: '创建', exact: true }).click();

  // ---- 时间线 ----
  await page.getByRole('button', { name: '时间线', exact: true }).click();
  const drawer = page.locator('aside').filter({ hasText: '时间线' });
  await expect(drawer.getByText('E2E事件')).toBeVisible({ timeout: 15_000 });

  // 按人物筛选
  await drawer.locator('select').first().selectOption({ label: 'E2E角色' });
  await expect(drawer.getByText('E2E事件')).toBeVisible();

  // ---- 搜索 ----
  const searchInput = page.getByPlaceholder('搜索地图、人物、事件…');
  await searchInput.fill('E2E地图');
  await expect(page.getByRole('button', { name: 'E2E地图', exact: true })).toBeVisible({ timeout: 10_000 });

  // ---- 悬停卡片 ----
  await page.locator('.react-flow__node[data-id^="pin-"]').hover();
  await expect(page.getByText('E2E角色', { exact: true }).last()).toBeVisible();
});
