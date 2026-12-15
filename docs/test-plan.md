# 社区门诊预约系统测试计划

本文覆盖自动化测试的范围、用例和需求的对应关系，以及后端与浏览器端到端验收记录。

## 范围

自动化测试放在 `backend/src/test`，使用 JUnit 5、Spring Boot Test、MockMvc（并发场景用 `TestRestTemplate`）和 H2。profile 为 `h2` 加 `test`。时间从可拨动的 `Clock` 注入，起点固定为上海时区 `2026-12-16T08:00`。

不在本轮自动化里的内容：前端页面、Docker Compose 真机启动、完整浏览器走查。这些留在文末验收清单，等后端接口合入后再做。

## 怎么跑

```bash
cd backend
mvn -q test
```

业务用例已全部启用。定时任务直接调用 `releaseExpiredUnpaid()`、`markNoShows()`、`generateReminders()`，不睡眠等待调度。未知路径的 404 由后端的 `MissingApiTest` 覆盖，这里不重复写。

本分支已变基到包含 PR #1 的 `main`（`1fbccc4`）。全部用例启用，没有 `@Disabled`。变基后 `mvn -q test`：`Tests run: 55, Failures: 0, Errors: 0, Skipped: 0`。

## 用例和需求

| 用例 | 需求 | 状态 |
| --- | --- | --- |
| 应用上下文在 H2 下能够启动 | 骨架能启动 | 启用 |
| 演示账号登录拿到 JWT（admin / doctor_zhang / patient_wang） | 登录返回 token、角色 | 启用 |
| 错误密码与未登录被拒绝 | 认证失败 400 / 401 | 启用 |
| 未登录不能看号源，角色不匹配返回 403 | 角色前缀与鉴权 | 启用 |
| 合法流转全部放行 | 状态机允许的 8 条边，含取消、爽约、过号 | 启用 |
| 关键非法流转返回明确错误码 | 待支付→已完成、已完成→候诊中、已取消→已预约，code 400 | 启用 |
| 契约之外的流转全部拒绝 | 其余状态对一律拒绝 | 启用 |
| 乐观锁冲突映射为「号源繁忙，请重试」 | 全局异常处理 | 启用 |
| 号源行锁查询会带上 FOR UPDATE | `ClinicSlotRepository.lockById` | 启用 |
| 号源版本冲突时后写失败 | `clinic_slot.version` | 启用 |
| 行锁路径：80 个并发预约，成功数等于容量，剩余为 0 | 号源不超挂 | 启用 |
| 乐观锁路径：并发预约不超挂且 version 推进 | 乐观锁兜底 | 启用 |
| 同一就诊人同一时段不能重复挂号 | 重复占用 | 启用 |
| 取消预约后号源回补 | 取消归还号源 | 启用 |
| 改约后旧号源回补、新号源扣减 | `POST /api/patient/appointments/{id}/reschedule` | 启用 |
| 号源已满时改约失败，旧号不丢 | 改约失败不释放原号 | 启用 |
| 按周模板批量生成数量、日期、容量 | 星期 × 上下午 × 时段 × 容量 | 启用 |
| 重复生成排班幂等 | 已存在的医生+日期+上下午跳过 | 启用 |
| 发布后患者可见，撤销后不可见 | 只有 `PUBLISHED` 对患者可见 | 启用 |
| 有未完成挂号时不能撤销发布 | 停挂限制 | 启用 |
| 超时未支付释放号源 | `releaseExpiredUnpaid()`，默认 10 分钟 | 启用 |
| 已支付订单不受超时任务影响 | 只处理 `UNPAID` | 启用 |
| 模拟支付成功后变为已预约 | 预约后先是 `UNPAID` 且已占号，再调支付 | 启用 |
| 取消已支付预约会退款并回补号源 | `REFUNDED` | 启用 |
| 合法流转走到就诊完成，并覆盖取消和爽约 | 待支付→已预约→候诊中→就诊中→已完成 | 启用 |
| 当日无人就诊时 inVisit 为 null | 医生当日列表 | 启用 |
| 待支付不能直接完成 | 非法流转的接口错误码 | 启用 |
| 已完成不能再签到 | 同上 | 启用 |
| 已取消不能再支付 | 同上 | 启用 |
| 超时未签到自动标记爽约 | `markNoShows()`，宽限默认 30 分钟，不归还号源 | 启用 |
| 爽约达到 N 次后拒绝预约 | `noshow-limit`、`noshow-window-days` | 启用 |
| 预约成功和取消写入消息中心 | `BOOKED`、`DAY_BEFORE`、`HOUR_BEFORE`，取消时未发送提醒作废 | 启用 |
| 到期提醒被发送 | `generateReminders()` | 启用 |
| 叫号和即将轮到写入消息中心 | `QUEUE_CALL`、`QUEUE_SOON` | 启用 |
| 未读数只算已发送消息 | `GET /api/patient/messages/unread-count` | 启用 |
| 慢病患者生成复诊提醒 | 未传复诊日时默认 30 天，`FOLLOW_UP` 待发送 | 启用 |
| 无 token 或错误 token 不能订阅，正确 token 能收到 ping | `/api/patient/stream?access_token=`、`/api/doctor/stream?access_token=` | 启用 |

演示账号登录是一个参数化用例，Surefire 计为 3 条。因此启用条数比上表里的「启用」行多 2。

## 端到端验收清单

后端主路径已在 `main`（`c65a21f`）上用 `e2e/backend-flow.sh` 跑过。取消退款、改约、停挂限制和浏览器点击不在该脚本里。Docker Compose 这次没有实际启动。

### 患者：预约 → 支付 → 签到 → 叫号 → 完成

1. `patient_wang` / `patient123` 登录，响应里有 JWT，`role` 为 `PATIENT`。
2. 管理员已为张伟发布未来某日的号源。患者在目录里能看到该排班，未发布的看不到。
3. 选择王小明（慢病）的一个时段提交预约。状态是 `UNPAID`，号源已占用，`holdExpireAt` 约为当前时间加 10 分钟。
4. 调用模拟支付。状态变为 `BOOKED`，支付状态 `PAID`。消息中心有预约成功，以及仍在未来的前一天、前两小时提醒。
5. 就诊日当天签到，状态 `CHECKED_IN`，并分配排队号。
6. `doctor_zhang` / `doctor123` 打开当日列表。无人就诊时 `inVisit` 为 `null`。叫下一位后，该患者变为 `IN_VISIT`，下一位收到即将轮到。
7. 医生填写诊断并完成。状态 `COMPLETED`。慢病患者未填复诊日时，复诊日为今天加 30 天，并有一条待发送的复诊提醒。
8. 另挂一笔已支付的号再取消，支付状态为 `REFUNDED`，号源可再次挂出。
9. 改约到另一个有余号的时段：旧号源回补，新号源扣减。目标已满时改约失败，原号源和原挂号单不变。
10. 未读数只增加已发送且未读的消息，待发送的不算。

### 管理员：周模板、排班和统计

1. `admin` / `admin123` 登录。
2. 为一名医生建立周模板：星期、上午或下午、起止时间、时段粒度、容量。同一医生同一星期同一上下午只有一条。
3. 按日期区间批量生成。核对生成条数、日期和星期一致、每段容量正确。再生成一次，不出现重复排班。
4. 发布后患者目录可见；撤销发布后不可见，医生仍能看到未发布排班。有待支付、已预约、候诊或就诊中的号时不能停挂。
5. 打开统计，核对号源使用率、预约量、就诊量和爽约率的口径与 `docs/api.md` 一致。

### Docker Compose

1. 安装 Docker Compose 后，在仓库根目录执行 `docker compose up --build`。
2. 前端 <http://localhost:5173>，后端 <http://localhost:8080>，MySQL `localhost:3306`，库 `clinic`，账号 `root` / `root123`。
3. 用三个演示账号分别登录。Swagger 为 <http://localhost:8080/swagger-ui.html>。

### README 运行说明核对

1. 本机 JDK 17+、Maven。`cd backend && mvn spring-boot:run`，默认 H2，不需要先装数据库。
2. `cd frontend && npm install && npm run dev`，浏览器打开 <http://localhost:5173>。开发环境 `/api` 由 Vite 代理到 `8080`。
3. README 中的演示账号、端口和「具体日期的号源要按周模板生成」与上面的步骤一致。

## 先前问题的状态

这三处已随 [PR #1](https://cursor.com/codebase/hanluts/community-clinic-booking/pull/1) 合入 `main`（`1fbccc4`）。

| 问题 | 状态 |
| --- | --- |
| 不存在的接口被收成 500「系统繁忙」 | 已修复。现在返回 404「接口不存在」，由后端 `MissingApiTest` 覆盖 |
| `lockById` 在事务外调用失败 | 已修复。仓库方法已加 `@Transactional` |
| 401/403 文案和文档不一致 | 已修复。文档与代码统一为「未登录或登录已过期」「没有权限」 |

## 2026-12-15 后端与部署验收

环境：仓库根目录按 README「H2 快速启动」执行，后端 `mvn spring-boot:run` 在 8080 启动成功。再从仓库根目录执行 `cd frontend && npm install && npm run dev`，Vite 在 5173 返回 200。演示账号、端口与 README 一致。`/swagger-ui.html` 先 302 到 `/swagger-ui/index.html`，跟随跳转后为 200。

README 开头和结尾原先写预约、叫号、统计「尚未实现 / 待实现」。现已改成与当前接口一致，并补充了 `./e2e/backend-flow.sh` 的运行说明。

`BASE_URL=http://localhost:8080 ./e2e/backend-flow.sh` 连续跑了两遍，都通过。覆盖：管理员使用张伟的周模板生成并发布当天号源、王小明预约为 `UNPAID`、模拟支付、签到、叫号前 `inVisit` 为 null、叫号后为 `IN_VISIT`、慢病完成且复诊日为今天加 30 天、消息中心里有预约成功、叫号、就诊完成和待发送的慢病复诊、未读数只等于已发送未读条数、统计的就诊量/预约量/占用号源各加 1，使用率和爽约率与口径一致。患者 SSE（`curl -N`，查询参数 `access_token`）在叫号时收到 `ping`、`queue`、`message`。

本机没有 `docker` 命令，没有执行 `docker compose up`，也跑不了 `docker compose config`。对照 `docker-compose.yml`：前端 `5173:80`、后端 `8080:8080`、MySQL `3306` 与库 `clinic`、账号 `root` / `root123` 和 README 一致；后端环境变量为 `SPRING_PROFILES_ACTIVE=mysql` 以及对应的数据源账号；MySQL 有 `mysqladmin ping` 健康检查，后端 `depends_on` 等待它健康。Compose 没有挂载 SQL 初始化脚本，表和种子由 `application-mysql.yml` 的 `schema.sql` / `data.sql` 在后端启动时导入。后端和 MySQL 设置了 `TZ=Asia/Shanghai`。后端容器用镜像里的 `curl` 请求无需登录的 `/v3/api-docs` 做健康检查（项目没有 Actuator）。前端 `depends_on` 后端 `condition: service_healthy`。上游 `eclipse-temurin:17-jre` 的 Dockerfile 安装了 `curl` 和 `wget`，因此没有改 `backend/Dockerfile`。

新问题：不设置 `TZ` 时，按 README 启动 H2，种子里的 `08:00:00`–`11:30:00` 被读成 `00:00:00`–`03:30:00`。复现见拉取请求说明。通过接口新建的周模板时间可以原样读回，问题出在 SQL 种子时间的读取。Docker 配置了上海时区，这次没有实际跑容器，所以不能确认容器里是否还会错。

## 浏览器端到端验收（2026-12-15 PR #3 初轮验收记录）

验收对象：前端 PR #3（分支 `feat/frontend`，已含最新 `main` 的后端）。本节记录 2026-12-15 合并前的验收范围和初始结果。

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
| `21-admin-dashboard.png` | 看板（已修复医生爽约率图） |

## 合并建议

不建议现在合并 PR #3。挂号、支付、签到、叫号、实时推送、权限和手机布局都通过了，但验收第 1 条要求爽约率图表和接口一致，这一条没过。把 `noShowRate` 改成用 `noShow / bookings` 计算（或让接口补上比率）后再合。

## 2026-12-15 修复与复验

1. **修复管理端医生爽约率图表**：在 `frontend/src/views/admin/Dashboard.vue` 中，为 `byDoctor` 图表补充兜底计算 `item.noShowRate ?? (item.bookings ? Math.round((item.noShow / item.bookings) * 1000) / 10 : 0)`，与 `docs/api.md` 及后端 `StatsService.rate` 口径保持一致。
2. **补充下午演示排班模板**：在 `backend/src/main/resources/data.sql` 中为 `doctor_zhang`（张伟）补充周一至周六 `14:00:00`–`17:00:00` 的下午周模板，确保下午时段同样可直接生成与预约当天号源。
3. **复验结果**：
   - 后端测试与打包：`mvn package -Dmaven.test.skip=false` 通过（常规测试 55/55 + UTC 时区专项测试 `SeedTimeZoneUtcTest` 1/1 全部通过）。
   - 前端构建：`npm run build` 退出码 0（保留原有的 ECharts 分包体积提示）。
   - 浏览器端到端验收：`e2e/ui` 下 `npm test` 全部通过（`8 passed (45.0s)`，包含「统计看板数字和图表与接口一致」），并更新 `e2e/ui/artifacts/*.png` 截图。
