# 协作约定

这是社区门诊预约挂号系统的共享骨架。业务功能分头做，都从 `main` 拉分支，用拉取请求合回去。

## 目录

| 目录 | 谁改 |
| --- | --- |
| `backend/` | 后端。Spring Boot 接口、定时任务、号源扣减 |
| `frontend/` | 前端。页面和交互 |
| `backend/src/test` | 后端测试 |
| `frontend` 内不另起测试框架；接口测试放后端 | 测试 |
| `docs/api.md` | 接口契约。要改字段先改文档再改代码 |
| `docker-compose.yml` | 需要一起跑 MySQL 时再改 |

不要跨目录大改。后端的提交只动 `backend/`（以及必要时的 `docs/api.md`），前端只动 `frontend/`。

## 分支

每人从最新的 `main` 开自己的分支，例如 `backend/booking`、`frontend/patient`、`test/concurrency`。不要直接往 `main` 推功能。一个分支对应一个拉取请求。

## 已经定下来的规则

- 就诊状态只能按 `docs/api.md` 的状态机走，判断放在 `VisitStateMachine`。
- 号源扣减必须锁 `clinic_slot` 行，并保留 `version` 乐观锁。取消和未支付超时要归还号源。
- 登录态用现成的 JWT。从 `SecurityUtils.current()` 取当前用户，不要再写一套过滤器。
- 症状分诊的打分在 `TriageEngine`，规则读 `triage_rule` 表。
- 前端文案用简体中文。接口基址走 `/api`，开发时由 Vite 代理到 `8080`。

## 本地运行

见根目录 `README.md`。骨架默认用 H2，不需要先装数据库。
