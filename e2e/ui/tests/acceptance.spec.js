import { test, expect } from '@playwright/test'
import {
  api,
  assertNoHorizontalOverflow,
  chooseSelect,
  expectMessage,
  fillItem,
  login,
  logout,
  shot,
  stamp,
  tokenOf
} from './helpers.js'

test.describe.configure({ mode: 'serial' })

const id = stamp()
const deptName = `验收科${id}`
const deptCode = `E2E${id}`
const doctorUsername = `e2edoc${id}`
const doctorName = `验收医${id}`
const patientUsername = `e2epat${id}`
const patientName = `验收患${id}`
const visitorName = `验收家属${id}`
const followUpDate = shanghaiDate(30)

test.beforeAll(async ({ request }) => {
  const { status, body } = await api(request, null, 'POST', '/api/auth/login', {
    username: 'admin',
    password: 'admin123'
  })
  expect(status, JSON.stringify(body)).toBe(200)
  expect(body.code).toBe(0)
})

test('管理员：科室医生、周模板、批量发布和号源', async ({ page }) => {
  await login(page, 'admin', 'admin123')
  await expect(page.getByRole('heading', { name: '统计看板' })).toBeVisible()

  await page.getByRole('link', { name: '科室管理' }).click()
  await expect(page.getByRole('heading', { name: '科室管理' })).toBeVisible()
  await expect(page.getByText('全科', { exact: true }).first()).toBeVisible()

  await page.getByRole('button', { name: '新增科室' }).click()
  const deptDialog = page.locator('.el-dialog:visible')
  await fillItem(deptDialog, '名称', deptName)
  await fillItem(deptDialog, '编码', deptCode)
  await fillItem(deptDialog, '位置', '验收楼')
  await deptDialog.getByRole('button', { name: '保存' }).click()
  await expectMessage(page, '已保存')
  const deptRow = page.locator('tr').filter({ hasText: deptName })
  await expect(deptRow).toContainText('启用')

  await deptRow.getByRole('button', { name: '编辑' }).click()
  await fillItem(page.locator('.el-dialog:visible'), '位置', '验收楼二层')
  await page.locator('.el-dialog:visible').getByRole('button', { name: '保存' }).click()
  await expectMessage(page, '已保存')
  await expect(deptRow).toContainText('验收楼二层')

  await deptRow.getByRole('button', { name: '停用' }).click()
  await expect(deptRow).toContainText('停用')
  await shot(page, '01-admin-departments')

  await page.getByRole('link', { name: '医生管理' }).click()
  await expect(page.getByText('张伟').first()).toBeVisible()
  await page.getByRole('button', { name: '新增医生' }).click()
  const doctorDialog = page.locator('.el-dialog:visible')
  await fillItem(doctorDialog, '账号', doctorUsername)
  await fillItem(doctorDialog, '密码', 'doctor123')
  await fillItem(doctorDialog, '姓名', doctorName)
  await fillItem(doctorDialog, '手机', '13800008801')
  await chooseSelect(page, doctorDialog, '科室', '全科')
  await fillItem(doctorDialog, '职称', '医师')
  await fillItem(doctorDialog, '专长', '验收专长')
  await doctorDialog.getByRole('button', { name: '保存' }).click()
  await expectMessage(page, '已保存')
  const doctorRow = page.locator('tr').filter({ hasText: doctorName })
  await expect(doctorRow).toContainText('在岗')

  await doctorRow.getByRole('button', { name: '编辑' }).click()
  await fillItem(page.locator('.el-dialog:visible'), '专长', '验收专长已改')
  await page.locator('.el-dialog:visible').getByRole('button', { name: '保存' }).click()
  await expectMessage(page, '已保存')
  await expect(doctorRow).toContainText('验收专长已改')
  await doctorRow.getByRole('button', { name: '停用' }).click()
  await expect(doctorRow).toContainText('停用')
  await shot(page, '02-admin-doctors')

  await page.getByRole('link', { name: '周模板' }).click()
  await expect(page.getByRole('heading', { name: '周模板排班' })).toBeVisible()
  const zhangRow = page.locator('tr').filter({ hasText: '张伟' }).first()
  await expect(zhangRow).toContainText('上午')
  await zhangRow.getByRole('button', { name: /上午/ }).first().click()
  const templateDialog = page.locator('.el-dialog:visible')
  await expect(templateDialog).toContainText('编辑模板')
  await templateDialog.getByRole('button', { name: '保存' }).click()
  await expectMessage(page, '模板已保存')
  await shot(page, '03-admin-templates')

  await page.getByRole('link', { name: '排班与号源' }).click()
  await expect(page.getByRole('heading', { name: '排班与号源' })).toBeVisible()
  const publishSwitch = page.getByRole('switch', { name: '直接发布' })
  if ((await publishSwitch.getAttribute('aria-checked')) !== 'true') {
    await publishSwitch.click()
  }
  await page.getByRole('button', { name: '批量生成' }).click()
  await expectMessage(page, '生成排班')

  const doctorFilter = page.locator('.el-form').nth(1).locator('.el-select').nth(1)
  await doctorFilter.click()
  await page.locator('.el-select-dropdown:visible .el-select-dropdown__item').filter({ hasText: '张伟' }).first().click()
  await expect(page.locator('tr').filter({ hasText: '张伟' }).first()).toContainText('已发布')
  await page.locator('.el-table__expand-icon').first().click()
  await expect(page.locator('.pill').first()).toBeVisible()
  await shot(page, '04-admin-schedules')
  await logout(page)
})

test('患者：注册新账号，就诊人增删改', async ({ page }) => {
  await page.goto('/register')
  await page.getByRole('textbox', { name: '用户名', exact: true }).fill(patientUsername)
  await page.getByRole('textbox', { name: '密码', exact: true }).fill('patient123')
  await page.getByRole('textbox', { name: '姓名', exact: true }).fill(patientName)
  await page.getByRole('textbox', { name: '手机', exact: true }).fill('13900001111')
  await page.getByRole('button', { name: '注册并登录' }).click()
  await page.waitForURL('**/patient/home')
  await expect(page.getByText(patientName)).toBeVisible()
  await shot(page, '05-patient-register')

  await page.getByRole('link', { name: '就诊人' }).click()
  await expect(page.getByText(patientName).first()).toBeVisible()
  await page.getByRole('button', { name: '新增就诊人' }).click()
  const dialog = page.locator('.el-dialog:visible')
  await fillItem(dialog, '姓名', visitorName)
  await chooseSelect(page, dialog, '关系', '子女')
  await chooseSelect(page, dialog, '性别', '女')
  await dialog.getByRole('button', { name: '保存' }).click()
  await expectMessage(page, '已保存')
  await expect(page.getByText(visitorName)).toBeVisible()

  const card = page.locator('article.card').filter({ hasText: visitorName })
  await card.getByRole('button', { name: '编辑' }).click()
  const renamed = `${visitorName}乙`
  await fillItem(page.locator('.el-dialog:visible'), '姓名', renamed)
  const chronic = page.locator('.el-dialog:visible').getByText('慢病', { exact: true })
    .locator('xpath=ancestor::*[contains(@class,"el-form-item")][1]')
    .locator('.el-switch')
  await chronic.click()
  await chooseSelect(page, page.locator('.el-dialog:visible'), '慢病标记', '高血压')
  await page.keyboard.press('Escape')
  await page.locator('.el-dialog:visible').getByRole('button', { name: '保存' }).click()
  await expectMessage(page, '已保存')
  const renamedCard = page.locator('article.card').filter({ hasText: renamed })
  await expect(renamedCard).toContainText('慢病')
  await expect(renamedCard).toContainText('高血压')
  await shot(page, '06-patient-visitors')

  await renamedCard.getByRole('button', { name: '删除' }).click()
  await page.locator('.el-message-box:visible').getByRole('button', { name: '确定' }).click()
  await expectMessage(page, '已删除')
  await expect(page.getByText(renamed)).toHaveCount(0)
  await logout(page)
})

test('患者：分时段预约、支付、签到、候诊', async ({ page }) => {
  await login(page, 'patient_wang', 'patient123')
  await page.getByRole('link', { name: '挂号' }).click()
  await page.getByRole('button', { name: /全科/ }).click()
  await page.getByRole('button', { name: /张伟/ }).click()
  await expect(page.getByRole('heading', { name: '张伟' })).toBeVisible()

  const openSlots = page.locator('.period .slots button:not([disabled])')
  await expect(openSlots.first(), '今天张伟没有可预约时段，请确认后端时区为 Asia/Shanghai 且未过上午班').toBeVisible()
  const todayOn = page.locator('.dates button.on')
  await expect(todayOn).toContainText('今天')
  const slot = openSlots.last()
  const slotText = (await slot.innerText()).replace(/\s+/g, ' ')
  await slot.click()
  const visitor = page.locator('.book .el-select')
  await expect(visitor).toContainText('王小明')
  await expect(visitor).toContainText('慢病')
  await page.getByRole('button', { name: /预约 \d{2}:\d{2}/ }).click()
  await page.waitForURL('**/patient/pay/**')
  await expect(page.getByText('待支付')).toBeVisible()
  await expect(page.locator('.clock')).toHaveText(/^\d{2}:\d{2}$/)
  await expect(page.locator('.clock')).not.toHaveText('00:00')
  await expect(page.getByText('王小明')).toBeVisible()
  await shot(page, '07-patient-unpaid')
  test.info().annotations.push({ type: 'slot', description: slotText })

  await page.getByRole('button', { name: '确认支付' }).click()
  await expect(page.getByRole('heading', { name: '支付成功' })).toBeVisible()
  await page.getByRole('button', { name: '查看预约' }).click()
  const booked = page.locator('article.card').filter({ hasText: '已预约' }).filter({ hasText: '王小明' }).first()
  await expect(booked).toBeVisible()
  await booked.getByRole('button', { name: '签到' }).click()
  await page.waitForURL('**/patient/queue/**')
  await expect(page.getByText('我的排队号')).toBeVisible()
  await expect(page.locator('.mine strong')).not.toHaveText('')
  await expect(page.getByText(/前面还有/)).toBeVisible()
  await expect(page.getByText('尚未叫号')).toBeVisible()
  await shot(page, '08-patient-queue')
  await logout(page)
})

test('医生工作站与实时叫号', async ({ browser }) => {
  const patientContext = await browser.newContext({ locale: 'zh-CN', timezoneId: 'Asia/Shanghai', viewport: { width: 1440, height: 900 } })
  const doctorContext = await browser.newContext({ locale: 'zh-CN', timezoneId: 'Asia/Shanghai', viewport: { width: 1440, height: 900 } })
  const patient = await patientContext.newPage()
  const doctor = await doctorContext.newPage()

  await login(patient, 'patient_wang', 'patient123')
  await patient.getByRole('link', { name: '预约' }).click()
  const waiting = patient.locator('article.card').filter({ hasText: '王小明' }).filter({ hasText: '候诊中' }).first()
  await waiting.getByRole('button', { name: '候诊进度' }).click()
  await patient.waitForURL('**/patient/queue/**')
  const myNo = (await patient.locator('.mine strong').innerText()).trim()
  await expect(patient.getByText('尚未叫号')).toBeVisible()
  const aheadBefore = (await patient.locator('.ahead').innerText()).replace(/\s+/g, '')

  let patientLoads = 0
  patient.on('load', () => { patientLoads += 1 })
  const noShowReady = await bookPaidToday(patient.request)

  await login(doctor, 'doctor_zhang', 'doctor123')
  await expect(doctor.getByRole('heading', { name: '当日接诊' })).toBeVisible()
  await expect(doctor.getByText('张伟').first()).toBeVisible()
  const patientRow = doctor.locator('tr').filter({ hasText: '王小明' }).first()
  await expect(patientRow).toContainText('候诊中')
  await expect(patientRow).toContainText('慢病复诊')
  await shot(doctor, '09-doctor-today')

  await doctor.getByRole('button', { name: '叫号 / 开始就诊' }).click()
  await expectMessage(doctor, '已叫号')
  await expect(doctor.getByText(`正在就诊 ${myNo} 号 王小明`)).toBeVisible()
  await expect(doctor.locator('section.current')).toContainText('慢病复诊')

  const callNotice = patient.locator('.el-notification').filter({ hasText: '叫号提醒' }).last()
  await expect(callNotice).toBeVisible()
  await expect(callNotice).toContainText('王小明')
  await expect(patient.locator('.now strong')).toHaveText(myNo)
  await expect(patient.getByText('正在就诊，请进入诊室')).toBeVisible()
  const aheadAfter = (await patient.locator('.ahead').innerText()).replace(/\s+/g, '')
  expect(aheadAfter).not.toBe(aheadBefore)
  expect(patientLoads).toBe(0)
  await shot(patient, '10-realtime-patient-called')

  await doctor.getByRole('button', { name: '重呼', exact: true }).click()
  await expectMessage(doctor, '已重呼')
  await expect(patient.locator('.el-notification').filter({ hasText: '叫号提醒' }).last()).toBeVisible()
  expect(patientLoads).toBe(0)

  await doctor.getByRole('button', { name: '过号', exact: true }).click()
  await expectMessage(doctor, '已过号')
  await expect(patient.getByText('您已过号')).toBeVisible()
  await expect(patient.locator('.el-notification').filter({ hasText: '过号' }).last()).toBeVisible()
  await expect(doctor.locator('tr').filter({ hasText: '王小明' }).first()).toContainText('已过号')
  expect(patientLoads).toBe(0)

  await doctor.getByRole('button', { name: '叫号 / 开始就诊' }).click()
  await expect(doctor.getByText(`正在就诊 ${myNo} 号 王小明`)).toBeVisible()
  await doctor.getByPlaceholder('诊断备注，完成就诊时必填').fill('血压稳定，继续原方案')
  await doctor.getByRole('button', { name: '完成就诊' }).click()
  await expectMessage(doctor, '就诊已完成')
  await expect(patient.getByText('就诊已完成')).toBeVisible()
  expect(patientLoads).toBe(0)
  await shot(doctor, '11-doctor-completed')

  const token = await tokenOf(patient)
  const { body } = await api(patient.request, token, 'GET', '/api/patient/appointments')
  const done = (body.data || []).find((item) => item.visitorName === '王小明' && item.status === 'COMPLETED')
  expect(done, JSON.stringify(body).slice(0, 500)).toBeTruthy()
  expect(done.chronicRevisit).toBe(true)
  expect(done.diagnosis).toContain('血压稳定')
  expect(done.followUpDate).toBe(followUpDate)

  if (noShowReady) {
    const missed = doctor.locator('tr').filter({ hasText: '李婷' }).first()
    await missed.getByRole('button', { name: '标记爽约' }).click()
    await doctor.locator('.el-message-box:visible').getByRole('button', { name: '确定' }).click()
    await expectMessage(doctor, '已标记爽约')
    await expect(missed).toContainText('爽约')
    await shot(doctor, '12-doctor-noshow')
  }

  await patientContext.close()
  await doctorContext.close()
})

test('取消退款、改约和消息未读数', async ({ page }) => {
  await login(page, 'patient_wang', 'patient123')
  await page.getByRole('link', { name: '挂号' }).click()
  await page.getByRole('button', { name: /全科/ }).click()
  await page.getByRole('button', { name: /张伟/ }).click()
  await page.locator('.dates button').filter({ hasText: '明天' }).click()
  const openSlots = page.locator('.period .slots button:not([disabled])')
  await expect(openSlots.nth(1)).toBeVisible()
  const firstSlot = openSlots.nth(0)
  const firstTime = ((await firstSlot.locator('b').innerText()).trim())
  await firstSlot.click()
  await page.getByRole('button', { name: /预约 \d{2}:\d{2}/ }).click()
  await page.waitForURL('**/patient/pay/**')

  await page.goto(page.url().replace(/\/patient\/pay\/.*/, '') + '/patient/departments')
  await page.getByRole('button', { name: /全科/ }).click()
  await page.getByRole('button', { name: /张伟/ }).click()
  await page.locator('.dates button').filter({ hasText: '明天' }).click()
  const sameSlot = page.locator('.period .slots button').filter({ hasText: firstTime }).first()
  await sameSlot.click()
  await page.getByRole('button', { name: /预约 \d{2}:\d{2}/ }).click()
  await expectMessage(page, '该就诊人已预约此时段')
  await shot(page, '12-duplicate-booking')

  await page.getByRole('link', { name: '预约' }).click()
  const unpaid = page.locator('article.card').filter({ hasText: '待支付' }).filter({ hasText: firstTime.slice(0, 5) }).first()
  await unpaid.getByRole('button', { name: '改约' }).click()
  const move = page.locator('.el-dialog:visible')
  await expect(move).toContainText('改约')
  const other = move.locator('.slots button:not([disabled])').filter({ hasNotText: firstTime.slice(0, 5) }).first()
  await other.click()
  await move.getByRole('button', { name: '确认改约' }).click()
  await page.waitForURL('**/patient/pay/**')
  await expect(page.getByText('待支付')).toBeVisible()
  await page.getByRole('button', { name: '确认支付' }).click()
  await expect(page.getByRole('heading', { name: '支付成功' })).toBeVisible()
  await shot(page, '13-reschedule-paid')

  await page.getByRole('button', { name: '查看预约' }).click()
  const paid = page.locator('article.card').filter({ hasText: '已预约' }).filter({ hasText: '王小明' }).first()
  const tokenBefore = await tokenOf(page)
  const before = await api(page.request, tokenBefore, 'GET', '/api/patient/messages/unread-count')
  const unreadBefore = before.body.data.count

  await paid.getByRole('button', { name: '取消' }).click()
  const box = page.locator('.el-message-box:visible')
  await box.locator('input').fill('临时有事')
  await box.getByRole('button', { name: '确认取消' }).click()
  await expectMessage(page, '已取消，号源已释放')
  const cancelled = page.locator('article.card').filter({ hasText: '已取消' }).first()
  await expect(cancelled).toContainText('已退款')
  await shot(page, '14-cancel-refund')

  await expect.poll(async () => {
    const latest = await api(page.request, await tokenOf(page), 'GET', '/api/patient/messages/unread-count')
    return latest.body.data.count
  }).toBeGreaterThan(unreadBefore)

  await page.getByRole('link', { name: '消息' }).click()
  const refund = page.locator('article.msg').filter({ hasText: '退款' }).first()
  await expect(refund).toContainText('已模拟退回')
  await expect(page.locator('article.msg').filter({ hasText: followUpDate }).first()).toContainText('复诊')
  const badge = page.locator('.tabbar a[href="/patient/messages"] .el-badge__content')
  const badgeBeforeRead = Number((await badge.innerText()).trim())
  expect(badgeBeforeRead).toBeGreaterThan(0)
  const apiUnread = await api(page.request, await tokenOf(page), 'GET', '/api/patient/messages/unread-count')
  expect(badgeBeforeRead).toBe(apiUnread.body.data.count)
  await refund.click()
  await expect.poll(async () => Number((await badge.innerText()).trim() || '0')).toBeLessThan(badgeBeforeRead)
  await shot(page, '15-messages-unread')
  await logout(page)
})

test('满号提示、未登录和角色隔离', async ({ page }) => {
  const admin = await api(page.request, null, 'POST', '/api/auth/login', { username: 'admin', password: 'admin123' })
  const adminToken = admin.body.data.token
  const doctors = await api(page.request, adminToken, 'GET', '/api/admin/doctors')
  const li = (doctors.body.data || []).find((item) => item.realName === '李娜')
  expect(li).toBeTruthy()
  const schedules = await api(page.request, adminToken, 'GET', `/api/catalog/doctors/${li.id}/schedules?from=${shanghaiDate(1)}&to=${shanghaiDate(1)}`)
  const slot = (schedules.body.data || [])
    .flatMap((row) => row.slots || [])
    .find((item) => !item.expired && item.remaining >= 2)
  expect(slot, '李娜明天没有余量不少于 2 的号源').toBeTruthy()

  const filler = await api(page.request, null, 'POST', '/api/auth/login', { username: 'patient_li', password: 'patient123' })
  const fillerToken = filler.body.data.token
  const visitors = await api(page.request, fillerToken, 'GET', '/api/patient/visitors')
  const people = visitors.body.data || []
  expect(people.length).toBeGreaterThanOrEqual(2)
  for (const visitor of people.slice(0, 2)) {
    const booked = await api(page.request, fillerToken, 'POST', '/api/patient/appointments', {
      slotId: slot.id,
      visitorId: visitor.id,
      symptomText: '',
      tags: []
    })
    expect(booked.body.code, JSON.stringify(booked.body)).toBe(0)
  }

  await login(page, 'patient_wang', 'patient123')
  await page.goto(`/patient/doctors/${li.id}`)
  await page.locator('.dates button').filter({ hasText: '明天' }).click()
  const full = page.locator('.period .slots button').filter({ hasText: slot.startTime.slice(0, 5) }).first()
  await expect(full).toBeDisabled()
  await expect(full).toContainText('已满')
  await full.click({ force: true })
  await expect(page).toHaveURL(new RegExp(`/patient/doctors/${li.id}`))
  await shot(page, '16-slot-full')
  await logout(page)

  await page.goto('/patient/appointments')
  await expect(page).toHaveURL(/\/login/)
  await page.goto('/doctor/queue')
  await expect(page).toHaveURL(/\/login/)
  await page.goto('/admin/dashboard')
  await expect(page).toHaveURL(/\/login/)
  await shot(page, '17-login-guard')

  await login(page, 'patient_wang', 'patient123')
  await page.goto('/admin/doctors')
  await expect(page).toHaveURL(/\/patient\/home/)
  await page.goto('/doctor/queue')
  await expect(page).toHaveURL(/\/patient\/home/)
  await logout(page)

  await login(page, 'doctor_zhang', 'doctor123')
  await page.goto('/patient/appointments')
  await expect(page).toHaveURL(/\/doctor\/queue/)
  await page.goto('/admin/dashboard')
  await expect(page).toHaveURL(/\/doctor\/queue/)
  await logout(page)

  await login(page, 'admin', 'admin123')
  await page.goto('/patient/home')
  await expect(page).toHaveURL(/\/admin\/dashboard/)
  await page.goto('/doctor/queue')
  await expect(page).toHaveURL(/\/admin\/dashboard/)
  await shot(page, '18-role-guard')
  await logout(page)
})

test('手机宽度下患者端没有横向溢出', async ({ browser }) => {
  const context = await browser.newContext({
    locale: 'zh-CN',
    timezoneId: 'Asia/Shanghai',
    viewport: { width: 390, height: 844 }
  })
  const page = await context.newPage()
  await login(page, 'patient_wang', 'patient123')
  const routes = ['/patient/home', '/patient/departments', '/patient/appointments', '/patient/visitors', '/patient/messages', '/patient/triage']
  for (const route of routes) {
    await page.goto(route)
    await page.waitForTimeout(400)
    await assertNoHorizontalOverflow(page)
  }
  await page.goto('/patient/departments')
  await page.getByRole('button', { name: /全科/ }).click()
  await assertNoHorizontalOverflow(page)
  await page.getByRole('button', { name: /张伟/ }).click()
  await assertNoHorizontalOverflow(page)
  await shot(page, '19-mobile-schedule')
  await page.goto('/patient/home')
  await shot(page, '20-mobile-home')
  await context.close()
})

test('统计看板数字和图表与接口一致', async ({ page }) => {
  const pageErrors = []
  page.on('pageerror', (error) => pageErrors.push(String(error)))
  await login(page, 'admin', 'admin123')
  const responsePromise = page.waitForResponse((res) => res.url().includes('/api/admin/stats') && res.status() === 200)
  await page.goto('/admin/dashboard')
  const response = await responsePromise
  const payload = await response.json()
  const stats = payload.data
  expect(stats.slotCapacity).toBeGreaterThan(0)
  expect(stats.bookingCount).toBeGreaterThan(0)
  expect(stats.visitCount).toBeGreaterThan(0)
  expect(stats.daily.length).toBeGreaterThan(0)
  expect(stats.byDepartment.length).toBeGreaterThan(0)
  expect(stats.byDoctor.length).toBeGreaterThan(0)

  await expect(page.locator('.stat').filter({ hasText: '号源使用率' })).toContainText(`${formatNum(stats.slotUsageRate)}%`)
  await expect(page.locator('.stat').filter({ hasText: '就诊量' })).toContainText(String(stats.visitCount))
  await expect(page.locator('.stat').filter({ hasText: '爽约率' })).toContainText(`${formatNum(stats.noShowRate)}%`)
  await expect(page.getByText(`${stats.from} 至 ${stats.to}`)).toBeVisible()
  await expect(page.locator('.chart canvas'), pageErrors.join('\n')).toHaveCount(4, { timeout: 20000 })

  const painted = await page.evaluate(() => {
    return [...document.querySelectorAll('.chart canvas')].map((canvas) => {
      const ctx = canvas.getContext('2d')
      if (!ctx) return 0
      const pixels = ctx.getImageData(0, 0, canvas.width, canvas.height).data
      let ink = 0
      for (let i = 0; i < pixels.length; i += 16) {
        if (pixels[i] < 245 || pixels[i + 1] < 245 || pixels[i + 2] < 245) ink += 1
      }
      return ink
    })
  })
  expect(painted).toHaveLength(4)
  for (const ink of painted) expect(ink).toBeGreaterThan(30)

  const chartSeries = await readNoShowSeries(page)
  const doctorNoShow = stats.byDoctor.map((item) => item.noShow)
  expect(chartSeries, '未能读出图表序列').toBeTruthy()
  expect(chartSeries[0][0]).toEqual(stats.daily.map((item) => item.bookings))
  expect(chartSeries[0][1]).toEqual(stats.daily.map((item) => item.visits))
  expect(chartSeries[0][2]).toEqual(stats.daily.map((item) => item.noShow))
  expect(chartSeries[1][0]).toEqual(stats.daily.map((item) => item.usageRate))
  expect(chartSeries[2][0]).toEqual(stats.byDepartment.map((item) => item.usageRate))
  await shot(page, '21-admin-dashboard')
  const noShowBars = chartSeries[3][0]
  const expectedNoShowRate = stats.byDoctor.map((item) => {
    if (!item.bookings) return 0
    return Math.round((item.noShow / item.bookings) * 1000) / 10
  })
  expect(noShowBars, `爽约率（按医生）与接口不一致。接口没有 noShowRate，医生 noShow=${JSON.stringify(doctorNoShow)}，图上是 ${JSON.stringify(noShowBars)}，按爽约/预约量应为 ${JSON.stringify(expectedNoShowRate)}`).toEqual(expectedNoShowRate)
})

async function bookPaidToday(request) {
  const today = shanghaiDate(0)
  const loginRes = await api(request, null, 'POST', '/api/auth/login', {
    username: 'patient_li',
    password: 'patient123'
  })
  if (loginRes.body.code !== 0) return false
  const token = loginRes.body.data.token
  const depts = await api(request, token, 'GET', '/api/catalog/departments')
  const gp = (depts.body.data || []).find((item) => item.name === '全科')
  if (!gp) return false
  const docs = await api(request, token, 'GET', `/api/catalog/departments/${gp.id}/doctors`)
  const zhang = (docs.body.data || []).find((item) => item.realName === '张伟')
  if (!zhang) return false
  const schedules = await api(request, token, 'GET', `/api/catalog/doctors/${zhang.id}/schedules?from=${today}&to=${today}`)
  const slot = (schedules.body.data || [])
    .flatMap((row) => row.slots || [])
    .find((item) => !item.expired && item.remaining > 0)
  if (!slot) return false
  const visitors = await api(request, token, 'GET', '/api/patient/visitors')
  const self = (visitors.body.data || []).find((item) => item.relationship === '本人') || visitors.body.data?.[0]
  if (!self) return false
  const booked = await api(request, token, 'POST', '/api/patient/appointments', {
    slotId: slot.id,
    visitorId: self.id,
    symptomText: '验收爽约',
    tags: []
  })
  if (booked.body.code !== 0) return false
  const paid = await api(request, token, 'POST', `/api/patient/appointments/${booked.body.data.id}/pay`)
  return paid.body.code === 0
}

function shanghaiDate(offset) {
  const parts = new Intl.DateTimeFormat('en-US', {
    timeZone: 'Asia/Shanghai',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit'
  }).formatToParts(new Date())
  const bag = {}
  for (const part of parts) bag[part.type] = part.value
  const utc = new Date(Date.UTC(Number(bag.year), Number(bag.month) - 1, Number(bag.day) + offset))
  const month = String(utc.getUTCMonth() + 1).padStart(2, '0')
  const day = String(utc.getUTCDate()).padStart(2, '0')
  return `${utc.getUTCFullYear()}-${month}-${day}`
}

function formatNum(value) {
  const number = Number(value)
  if (Number.isInteger(number)) return String(number)
  return String(number)
}

async function readNoShowSeries(page) {
  const urls = await page.evaluate(() => performance.getEntriesByType('resource').map((entry) => entry.name).filter((name) => name.includes('echarts')))
  if (!urls.length) return null
  return page.evaluate(async (src) => {
    const mod = await import(src)
    const echarts = mod.default || mod
    if (!echarts.getInstanceByDom) return null
    const nodes = [...document.querySelectorAll('.chart')]
    return nodes.map((node) => {
      const chart = echarts.getInstanceByDom(node)
      if (!chart) return null
      const option = chart.getOption()
      const series = option.series || []
      return series.map((item) => item.data)
    })
  }, urls[0])
}
