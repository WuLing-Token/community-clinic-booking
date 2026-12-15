# 社区门诊预约系统测试计划

本文覆盖自动化测试的范围、用例和需求的对应关系，以及合入后要做的端到端验收。端到端清单本次不执行。

## 范围

自动化测试放在 `backend/src/test`，使用 JUnit 5、Spring Boot Test、MockMvc（并发场景用 `TestRestTemplate`）和 H2。profile 为 `h2` 加 `test`。时间从可拨动的 `Clock` 注入，起点固定为上海时区 `2026-12-16T08:00`。

不在本轮自动化里的内容：前端页面、Docker Compose 真机启动、完整浏览器走查。这些留在文末验收清单，等后端接口合入后再做。

## 怎么跑

```bash
cd backend
mvn -q test
```

`main` 上业务接口尚未合入时，未实现的用例带 `@Disabled("等待后端实现：...")`，命令应通过。后端分支合入后，去掉对应注解再跑。定时任务直接调用 `releaseExpiredUnpaid()`、`markNoShows()`、`generateReminders()`，不睡眠等待调度。

在当前 `main` 上的一次结果：`Tests run: 39, Failures: 0, Skipped: 27`，通过 12。跳过的 27 条都在等后端接口或定时任务入口。

## 用例和需求

| 用例 | 需求 | main 上 |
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
| 行锁路径：80 个并发预约，成功数等于容量，剩余为 0 | 号源不超挂 | 禁用 |
| 乐观锁路径：并发预约不超挂且 version 推进 | 乐观锁兜底 | 禁用 |
| 同一就诊人同一时段不能重复挂号 | 重复占用 | 禁用 |
| 取消预约后号源回补 | 取消归还号源 | 禁用 |
| 改约后旧号源回补、新号源扣减 | `POST /api/patient/appointments/{id}/reschedule` | 禁用 |
| 号源已满时改约失败，旧号不丢 | 改约失败不释放原号 | 禁用 |
| 按周模板批量生成数量、日期、容量 | 星期 × 上下午 × 时段 × 容量 | 禁用 |
| 重复生成排班幂等 | 已存在的医生+日期+上下午跳过 | 禁用 |
| 发布后患者可见，撤销后不可见 | 只有 `PUBLISHED` 对患者可见 | 禁用 |
| 有未完成挂号时不能撤销发布 | 停挂限制 | 禁用 |
| 超时未支付释放号源 | `releaseExpiredUnpaid()`，默认 10 分钟 | 禁用 |
| 已支付订单不受超时任务影响 | 只处理 `UNPAID` | 禁用 |
| 模拟支付成功后变为已预约 | 预约后先是 `UNPAID` 且已占号，再调支付 | 禁用 |
| 取消已支付预约会退款并回补号源 | `REFUNDED` | 禁用 |
| 合法流转走到就诊完成，并覆盖取消和爽约 | 待支付→已预约→候诊中→就诊中→已完成 | 禁用 |
| 当日无人就诊时 inVisit 为 null | 医生当日列表 | 禁用 |
| 待支付不能直接完成 | 非法流转的接口错误码 | 禁用 |
| 已完成不能再签到 | 同上 | 禁用 |
| 已取消不能再支付 | 同上 | 禁用 |
| 超时未签到自动标记爽约 | `markNoShows()`，宽限默认 30 分钟，不归还号源 | 禁用 |
| 爽约达到 N 次后拒绝预约 | `noshow-limit`、`noshow-window-days` | 禁用 |
| 预约成功和取消写入消息中心 | `BOOKED`、`DAY_BEFORE`、`HOUR_BEFORE`，取消时未发送提醒作废 | 禁用 |
| 到期提醒被发送 | `generateReminders()` | 禁用 |
| 叫号和即将轮到写入消息中心 | `QUEUE_CALL`、`QUEUE_SOON` | 禁用 |
| 未读数只算已发送消息 | `GET /api/patient/messages/unread-count` | 禁用 |
| 慢病患者生成复诊提醒 | 未传复诊日时默认 30 天，`FOLLOW_UP` 待发送 | 禁用 |
| 无 token 或错误 token 不能订阅，正确 token 能收到 ping | `/api/patient/stream?access_token=`、`/api/doctor/stream?access_token=` | 禁用 |

演示账号登录是一个参数化用例，Surefire 计为 3 条。因此启用条数比上表里的「启用」行多 2。

## 端到端验收清单

以下在接口合入 `main` 之后手工做，本轮不跑。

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

## 合入后端之后

后端拉取请求为 [PR #1](https://cursor.com/codebase/hanluts/community-clinic-booking/pull/1)，分支 `cursor/backend-apis-e7cf`。本测试拉取请求的目标仍是 `main`，因此依赖新接口的用例保持禁用，保证在 `main` 上 `mvn -q test` 可以通过。PR #1 合入后，去掉这些 `@Disabled` 再跑。

本地曾把本分支合并到 `cursor/backend-apis-e7cf`（没有推送）并去掉 27 个 `@Disabled`。`mvn -q test` 的结果是 `Tests run: 53, Failures: 0, Errors: 0, Skipped: 0`。这 53 条包含后端分支自带的测试和本骨架的全部用例。改约、80 路并发不超挂、支付超时、爽约限制、提醒、SSE 的 `ping`、当日 `inVisit` 为 null、未读数只算已发送，在该分支上均通过。

预跑先暴露的是用例写法，不是接口缺陷：挂号单响应没有 `slotId`（与契约一致，改为查库核对）；并发线程池小于并发数时，任务会在起跑闩上互等。这两处已改正，在 `main` 上仍保持禁用。
