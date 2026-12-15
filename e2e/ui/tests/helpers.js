import fs from 'fs'
import path from 'path'
import { fileURLToPath } from 'url'
import { expect } from '@playwright/test'

const artifactsDir = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../artifacts')

export function stamp() {
  return String(Date.now()).slice(-6)
}

export async function shot(page, name) {
  fs.mkdirSync(artifactsDir, { recursive: true })
  const file = path.join(artifactsDir, `${name}.png`)
  await page.screenshot({ path: file, fullPage: true })
  return file
}

export async function login(page, username, password) {
  await page.goto('/login')
  await page.getByPlaceholder('用户名').fill(username)
  await page.getByPlaceholder('密码').fill(password)
  await page.getByRole('button', { name: '登录', exact: true }).click()
  await page.waitForURL((url) => !url.pathname.startsWith('/login'))
}

export async function logout(page) {
  await page.getByRole('button', { name: /退出/ }).click()
  await page.waitForURL('**/login')
}

export async function fillItem(root, label, value) {
  const textbox = root.getByRole('textbox', { name: label, exact: true })
  if (await textbox.count()) {
    await textbox.fill(value)
    return
  }
  await root.getByRole('spinbutton', { name: label, exact: true }).fill(String(value))
}

export async function chooseSelect(page, root, label, optionText) {
  const item = root.getByText(label, { exact: true }).locator('xpath=ancestor::*[contains(@class,"el-form-item")][1]')
  await item.locator('.el-select').click()
  const option = page.locator('.el-select-dropdown:visible .el-select-dropdown__item').filter({
    hasText: new RegExp(`^\\s*${optionText}\\s*$`)
  }).last()
  await option.click()
}

export async function expectMessage(page, text) {
  const message = page.locator('.el-message').filter({ hasText: text }).last()
  await expect(message).toBeVisible()
}

export async function api(request, token, method, urlPath, data) {
  const res = await request.fetch(urlPath, {
    method,
    headers: token ? { Authorization: `Bearer ${token}` } : {},
    data
  })
  const body = await res.json()
  return { status: res.status(), body }
}

export async function tokenOf(page) {
  return page.evaluate(() => localStorage.getItem('token'))
}

export async function assertNoHorizontalOverflow(page) {
  const box = await page.evaluate(() => {
    const root = document.documentElement
    const offenders = []
    for (const node of document.querySelectorAll('body *')) {
      const style = getComputedStyle(node)
      if (style.display === 'none' || style.visibility === 'hidden') continue
      const rect = node.getBoundingClientRect()
      if (rect.width < 8 || rect.height < 8) continue
      if (rect.right > root.clientWidth + 2) {
        offenders.push({
          tag: node.tagName,
          className: String(node.className).slice(0, 100),
          right: Math.round(rect.right),
          width: Math.round(rect.width)
        })
        if (offenders.length >= 6) break
      }
    }
    return {
      scrollWidth: root.scrollWidth,
      clientWidth: root.clientWidth,
      offenders
    }
  })
  expect(box.scrollWidth, JSON.stringify(box)).toBeLessThanOrEqual(box.clientWidth + 1)
}
