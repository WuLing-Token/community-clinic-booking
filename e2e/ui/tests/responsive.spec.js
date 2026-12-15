import { test, expect } from '@playwright/test'
import { assertNoHorizontalOverflow, login } from './helpers.js'

const PATIENT_ROUTES = [
  '/patient/home',
  '/patient/departments',
  '/patient/departments/1',
  '/patient/doctors/1',
  '/patient/appointments',
  '/patient/visitors',
  '/patient/messages',
  '/patient/triage'
]

const DOCTOR_ROUTES = [
  '/doctor/queue',
  '/doctor/schedules'
]

const ADMIN_ROUTES = [
  '/admin/dashboard',
  '/admin/departments',
  '/admin/doctors',
  '/admin/templates',
  '/admin/schedules',
  '/admin/rules',
  '/admin/users',
  '/admin/appointments'
]

async function waitSettle(page) {
  await page.waitForLoadState('networkidle').catch(() => {})
  await page.waitForTimeout(250)
}

test.describe('桌面端 (1440x900) 与手机端 (390x844) 全站双端适配', () => {
  test('登录与注册页双端布局正常且无横向溢出', async ({ browser }) => {
    const desktopCtx = await browser.newContext({ locale: 'zh-CN', timezoneId: 'Asia/Shanghai', viewport: { width: 1440, height: 900 } })
    const desktopPage = await desktopCtx.newPage()
    for (const route of ['/login', '/register']) {
      await desktopPage.goto(route)
      await waitSettle(desktopPage)
      const brandBox = await desktopPage.locator('.brand').boundingBox()
      const panelBox = await desktopPage.locator('.panel').boundingBox()
      expect(brandBox && panelBox).toBeTruthy()
      expect(brandBox.x).toBeLessThan(panelBox.x)
      expect(panelBox.width).toBeGreaterThanOrEqual(500)
      await assertNoHorizontalOverflow(desktopPage)
    }
    await desktopCtx.close()

    const mobileCtx = await browser.newContext({ locale: 'zh-CN', timezoneId: 'Asia/Shanghai', viewport: { width: 390, height: 844 } })
    const mobilePage = await mobileCtx.newPage()
    for (const route of ['/login', '/register']) {
      await mobilePage.goto(route)
      await waitSettle(mobilePage)
      const brandBox = await mobilePage.locator('.brand').boundingBox()
      const panelBox = await mobilePage.locator('.panel').boundingBox()
      expect(brandBox && panelBox).toBeTruthy()
      expect(brandBox.y).toBeLessThan(panelBox.y)
      await assertNoHorizontalOverflow(mobilePage)
    }
    await mobileCtx.close()
  })

  test('患者端所有页面具备桌面侧栏多栏布局与手机底栏布局', async ({ browser }) => {
    const desktopCtx = await browser.newContext({ locale: 'zh-CN', timezoneId: 'Asia/Shanghai', viewport: { width: 1440, height: 900 } })
    const desktopPage = await desktopCtx.newPage()
    await login(desktopPage, 'patient_wang', 'patient123')

    const railBox = await desktopPage.locator('.patient-rail').boundingBox()
    const workspaceBox = await desktopPage.locator('.patient-workspace').boundingBox()
    expect(railBox.width).toBeGreaterThanOrEqual(200)
    expect(workspaceBox.width).toBeGreaterThanOrEqual(900)
    expect(await desktopPage.locator('.tabbar').evaluate((el) => getComputedStyle(el).position)).not.toBe('fixed')
    await expect(desktopPage.locator('.tabbar a[href="/patient/messages"]')).toHaveCount(1)

    for (const route of PATIENT_ROUTES) {
      await desktopPage.goto(route)
      await waitSettle(desktopPage)
      await assertNoHorizontalOverflow(desktopPage)
    }
    await desktopPage.goto('/patient/doctors/1')
    await waitSettle(desktopPage)
    expect(await desktopPage.locator('.book').evaluate((el) => getComputedStyle(el).position)).not.toBe('fixed')
    const bookBox = await desktopPage.locator('.book').boundingBox()
    const mainBox = await desktopPage.locator('.schedule-main').boundingBox()
    expect(bookBox.x).toBeGreaterThan(mainBox.x)
    await desktopCtx.close()

    const mobileCtx = await browser.newContext({ locale: 'zh-CN', timezoneId: 'Asia/Shanghai', viewport: { width: 390, height: 844 } })
    const mobilePage = await mobileCtx.newPage()
    await login(mobilePage, 'patient_wang', 'patient123')

    expect(await mobilePage.locator('.tabbar').evaluate((el) => getComputedStyle(el).position)).toBe('fixed')
    expect(await mobilePage.locator('.rail-brand').evaluate((el) => getComputedStyle(el).display)).toBe('none')

    for (const route of PATIENT_ROUTES) {
      await mobilePage.goto(route)
      await waitSettle(mobilePage)
      await assertNoHorizontalOverflow(mobilePage)
    }
    await mobilePage.goto('/patient/doctors/1')
    await waitSettle(mobilePage)
    expect(await mobilePage.locator('.book').evaluate((el) => getComputedStyle(el).position)).toBe('fixed')
    await mobileCtx.close()
  })

  test('医生端双端布局正常且手机端无横向溢出', async ({ browser }) => {
    const desktopCtx = await browser.newContext({ locale: 'zh-CN', timezoneId: 'Asia/Shanghai', viewport: { width: 1440, height: 900 } })
    const desktopPage = await desktopCtx.newPage()
    await login(desktopPage, 'doctor_zhang', 'doctor123')
    const asideBox = await desktopPage.locator('aside').boundingBox()
    const mainBox = await desktopPage.locator('main').boundingBox()
    expect(asideBox.width).toBeGreaterThanOrEqual(180)
    expect(asideBox.x).toBeLessThan(mainBox.x)
    for (const route of DOCTOR_ROUTES) {
      await desktopPage.goto(route)
      await waitSettle(desktopPage)
      await assertNoHorizontalOverflow(desktopPage)
    }
    await desktopCtx.close()

    const mobileCtx = await browser.newContext({ locale: 'zh-CN', timezoneId: 'Asia/Shanghai', viewport: { width: 390, height: 844 } })
    const mobilePage = await mobileCtx.newPage()
    await login(mobilePage, 'doctor_zhang', 'doctor123')
    const mAsideBox = await mobilePage.locator('aside').boundingBox()
    expect(mAsideBox.height).toBeLessThan(140)
    for (const route of DOCTOR_ROUTES) {
      await mobilePage.goto(route)
      await waitSettle(mobilePage)
      await assertNoHorizontalOverflow(mobilePage)
    }
    await mobileCtx.close()
  })

  test('管理端全部页面双端布局正常且手机端无横向溢出', async ({ browser }) => {
    const desktopCtx = await browser.newContext({ locale: 'zh-CN', timezoneId: 'Asia/Shanghai', viewport: { width: 1440, height: 900 } })
    const desktopPage = await desktopCtx.newPage()
    await login(desktopPage, 'admin', 'admin123')
    const asideBox = await desktopPage.locator('aside').boundingBox()
    const mainBox = await desktopPage.locator('main').boundingBox()
    expect(asideBox.width).toBeGreaterThanOrEqual(180)
    expect(asideBox.x).toBeLessThan(mainBox.x)
    for (const route of ADMIN_ROUTES) {
      await desktopPage.goto(route)
      await waitSettle(desktopPage)
      await assertNoHorizontalOverflow(desktopPage)
    }
    await desktopCtx.close()

    const mobileCtx = await browser.newContext({ locale: 'zh-CN', timezoneId: 'Asia/Shanghai', viewport: { width: 390, height: 844 } })
    const mobilePage = await mobileCtx.newPage()
    await login(mobilePage, 'admin', 'admin123')
    const mAsideBox = await mobilePage.locator('aside').boundingBox()
    expect(mAsideBox.height).toBeLessThan(140)
    for (const route of ADMIN_ROUTES) {
      await mobilePage.goto(route)
      await waitSettle(mobilePage)
      await assertNoHorizontalOverflow(mobilePage)
    }
    await mobileCtx.close()
  })
})
