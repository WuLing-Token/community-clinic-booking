# 社区门诊预约挂号系统

社区门诊的轻量挂号系统：周模板排班、分时段号源、模拟支付、候诊叫号和慢病复诊提醒。

后端已按 [docs/api.md](docs/api.md) 实现登录、号源目录、周模板排班、预约和模拟支付、签到叫号、慢病复诊提醒、消息中心和管理端统计；前端已实现患者端、医生工作站、管理端三端页面（支持联调与内置 Mock 模式）。

## 技术栈

- 后端：Spring Boot 3.3、Java 17、Spring Security + JWT、Spring Data JPA、H2 / MySQL 8
- 前端：Vue 3、Vite、Element Plus、Axios
- 接口文档：启动后打开 <http://localhost:8080/swagger-ui.html>

## 目录

```
backend/     Spring Boot 后端
frontend/    Vue 3 三端前端（患者 / 医生 / 管理员）
docs/api.md  接口契约
e2e/         后端接口验收脚本（backend-flow.sh）与浏览器端到端验收（e2e/ui/）
```

协作方式见 [CONTRIBUTING.md](CONTRIBUTING.md)。

## H2 快速启动

需要 JDK 17+ 和 Maven。

```bash
cd backend
mvn spring-boot:run
```

另开一个终端：

```bash
cd frontend
npm install
npm run dev
```

浏览器打开 <http://localhost:5173> 。后端在 <http://localhost:8080> 。

后端启动后，可在仓库根目录跑接口验收，默认请求 <http://localhost:8080>：

```bash
./e2e/backend-flow.sh
```

换地址时加上 `BASE_URL`，例如 `BASE_URL=http://localhost:8080 ./e2e/backend-flow.sh`。

浏览器端到端验收见 `e2e/ui/README.md`（Playwright）：

```bash
cd e2e/ui
npm install
npm test
```

## Docker 一键构建部署（推荐，默认国内源加速）

需要安装并启动 Docker Desktop（或 Docker Engine + Compose V2）。脚本内置国内 Docker 镜像加速探测、阿里云 Maven 镜像（`maven.aliyun.com`）与 `npmmirror`（`registry.npmmirror.com`），构建启动就绪后会自动打印本机及局域网访问地址：

**Windows（PowerShell）：**

```powershell
.\deploy.ps1
```

**Linux / macOS / Git Bash：**

```bash
chmod +x deploy.sh && ./deploy.sh
```

常用参数：`.\deploy.ps1 -Pull`（拉取最新代码后部署）、`.\deploy.ps1 -Registry official`（改用 Docker 官方/Daemon 默认源）、`.\deploy.ps1 -Down`（停止服务）、`.\deploy.ps1 -Reset`（停止并清空 MySQL 数据卷）；对应 Linux 参数为 `--pull`、`--registry official`、`--down`、`--reset`。

也可以手动执行原生命令：

```bash
docker compose up -d --build
```

- 前端：<http://localhost:5173>
- 后端：<http://localhost:8080>
- MySQL：`localhost:3306`，库 `clinic`，账号 `root` / `root123`

## 演示账号

| 用户名 | 密码 | 角色 |
| --- | --- | --- |
| admin | admin123 | 管理员 |
| doctor_zhang | doctor123 | 医生（张伟，全科） |
| patient_wang | patient123 | 患者（王小明，含慢病标识） |

其它医生账号 `doctor_li`、`doctor_wang`、`doctor_chen`、`doctor_zhao`、`doctor_zhou`、`doctor_sun`，密码都是 `doctor123`。患者 `patient_li` / `patient123`。

种子数据里有科室、医生、就诊人、周模板和分诊规则。具体日期的号源没有写死，要由管理员按周模板批量生成并发布（`POST /api/admin/schedules/generate`），患者才能在号源目录里挂号。
