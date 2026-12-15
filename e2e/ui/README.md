# 浏览器端到端验收

对 `feat/frontend` 的真实页面验收。脚本只操作页面，不改业务代码。

## 前置

1. 后端使用 H2，时区必须是上海，否则「今天」和号源过期会偏掉：

```bash
cd backend
TZ=Asia/Shanghai mvn spring-boot:run -Dspring-boot.run.jvmArguments="-Duser.timezone=Asia/Shanghai"
```

2. 前端开发服务器（代理 `/api` 到 `8080`）：

```bash
cd frontend
npm install
npm run dev -- --host 127.0.0.1 --port 5173
```

H2 是内存库。同一进程里重复跑会把号源和当日 3 个挂号名额占满，重跑前请重启后端。

## 运行

```bash
cd e2e/ui
npm install
npm test
```

默认打开 `http://127.0.0.1:5173`，使用本机 Chrome。换地址时设置 `E2E_BASE_URL`。

关键步骤截图写到 `e2e/ui/artifacts/`。失败时的 trace 在 `e2e/ui/test-results/`。

演示账号：`admin/admin123`、`doctor_zhang/doctor123`、`patient_wang/patient123`。

现已修复 `Dashboard.vue` 中的医生爽约率计算逻辑，当前全部 8 条浏览器端到端验收测试均已通过（`8 passed`）。
