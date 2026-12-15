# 浏览器端到端验收

验收对象：前端 PR #3（分支 `feat/frontend`，已含最新 `main` 的后端）。本文件只记录验收范围和 2026-12-15 的结果，不改业务代码。

脚本在 `e2e/ui/`。跑之前用 H2 启动后端，时区设为 `Asia/Shanghai`，再启动 `frontend` 的 `npm run dev`。同一后端进程里不要连跑两次，内存库里的号源和当日 3 个挂号名额会被占满。步骤见 `e2e/ui/README.md`。

演示账号：`admin/admin123`、`doctor_zhang/doctor123`、`patient_wang/patient123`。爽约样本用 `patient_li/patient123`。

## 清单

| 条目 | 结果 |
| --- | --- |
| 1. 管理员：科室医生、周模板批量排班并发布、号源列表、统计看板 | 不通过。前三项通过。看板汇总数字，以及就诊量、按日/按科室号源使用率图表与接口一致；「爽约率（按医生）」全是 0，和接口不一致 |
| 2. 患者：注册、就诊人增删改、选科室医生、待支付倒计时、模拟支付、签到、候诊、取消退款、改约、消息未读数 | 通过 |
| 3. 医生工作站：当日列表、叫号、重呼、过号、开始就诊、完成、慢病标识与复诊 | 通过 |
| 4. 两个浏览器上下文：医生叫号后，患者页不刷新就收到提醒，候诊位置更新 | 通过 |
| 5. 满号、重复挂号、未登录跳登录、角色不能进其他端 | 通过 |
| 6. 390×844 下患者端主要页面无横向溢出 | 通过 |
| 7. `frontend` 下 `npm run build`；有 Docker 时再跑 compose | 构建通过（有大包警告）。本环境没有 Docker，compose 未跑 |

Playwright：8 条里 7 条通过，`统计看板数字和图表与接口一致` 在最后一条断言失败。失败信息：医生 `noShow` 为 `[1,0,0,0,0,0,0]`，图上是 `[0,0,0,0,0,0,0]`，按爽约/预约量应为 `[50,0,0,0,0,0,0]`。

## 本次数据核对

管理端默认近 7 日（2026-12-09 至 2026-12-15），卡片与 `GET /api/admin/stats` 一致：

- 号源使用率 2.2%
- 就诊量 1
- 预约量 2
- 爽约率 50%

图表序列（从页面里的 ECharts 实例读出）：

- 就诊量趋势最后一天：预约 2、就诊 1、爽约 1，与 `daily` 一致
- 号源使用率（按日期）最后一天 2.2，与 `daily.usageRate` 一致
- 号源使用率（按科室）全科 14.3，与 `byDepartment` 一致
- 爽约率（按医生）七位医生都是 0

`byDoctor` 里张伟为 `bookings: 2`、`visits: 1`、`noShow: 1`，没有 `noShowRate` 字段。契约见 `docs/api.md` 的统计示例。

## 问题

### 1. 爽约率（按医生）始终为 0

- 严重程度：建议修
- 页面：管理端「统计看板」`/admin/dashboard`
- 操作：
  1. 管理员按周模板批量生成并发布今天起 7 天号源
  2. 患者王小明挂张伟今天的号，支付、签到，医生叫号后完成就诊（慢病，默认 30 天复诊）
  3. 患者李婷再挂张伟今天仍有余量的号并支付，不签到
  4. 医生在当日接诊里对李婷点「标记爽约」
  5. 管理员打开统计看板，不改日期
- 期望：汇总爽约率 50%（1/2）。「爽约率（按医生）」里张伟为 50，其余为 0。至少不能在有爽约时整图为 0
- 实际：四张卡片正确，前三张图和接口一致。第四张图「爽约率（按医生）」柱子全是 0，纵轴只到 1。接口 `byDoctor` 只有 `noShow` 计数，没有 `noShowRate`。`frontend/src/views/admin/Dashboard.vue` 使用 `item.noShowRate ?? 0`，缺字段时画成 0
- 截图：`e2e/ui/artifacts/21-admin-dashboard.png`

未改业务代码。

### 2. 生产包体积警告

- 严重程度：小问题
- `npm run build` 退出码 0。Vite 提示 `echarts` 与主包超过 500 kB。不影响本次功能验收

## 截图

都在 `e2e/ui/artifacts/`：

| 文件 | 内容 |
| --- | --- |
| `01-admin-departments.png` | 科室新增、编辑、停用 |
| `02-admin-doctors.png` | 医生新增、编辑、停用 |
| `03-admin-templates.png` | 周模板 |
| `04-admin-schedules.png` | 批量生成并发布后的号源 |
| `05-patient-register.png` | 新患者注册 |
| `06-patient-visitors.png` | 就诊人编辑，含慢病标记 |
| `07-patient-unpaid.png` | 待支付和倒计时 |
| `08-patient-queue.png` | 签到后的候诊 |
| `09-doctor-today.png` | 当日接诊，慢病复诊 |
| `10-realtime-patient-called.png` | 不刷新收到叫号提醒 |
| `11-doctor-completed.png` | 完成就诊 |
| `12-doctor-noshow.png` | 标记爽约 |
| `12-duplicate-booking.png` | 重复挂号提示 |
| `13-reschedule-paid.png` | 改约后支付成功 |
| `14-cancel-refund.png` | 取消并退款 |
| `15-messages-unread.png` | 消息中心和未读数 |
| `16-slot-full.png` | 满号 |
| `17-login-guard.png` | 未登录到登录页 |
| `18-role-guard.png` | 角色隔离 |
| `19-mobile-schedule.png` | 390×844 选医生 |
| `20-mobile-home.png` | 390×844 患者首页 |
| `21-admin-dashboard.png` | 看板，含错误的爽约率图 |

## 合并建议

不建议现在合并 PR #3。挂号、支付、签到、叫号、实时推送、权限和手机布局都通过了，但验收第 1 条要求爽约率图表和接口一致，这一条没过。把 `noShowRate` 改成用 `noShow / bookings` 计算（或让接口补上比率）后再合。
