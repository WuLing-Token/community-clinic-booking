# 社区门诊预约挂号系统

社区门诊的轻量挂号系统：周模板排班、分时段号源、模拟支付、候诊叫号和慢病复诊提醒。

当前 `main` 是共享骨架，供后端、前端、测试并行开发。已经能编译、能启动、能登录。预约、叫号、统计等业务接口见 [docs/api.md](docs/api.md)，尚未实现。

## 技术栈

- 后端：Spring Boot 3.3、Java 17、Spring Security + JWT、Spring Data JPA、H2 / MySQL 8
- 前端：Vue 3、Vite、Element Plus、Axios
- 接口文档：启动后打开 <http://localhost:8080/swagger-ui.html>

## 目录

```
backend/     Spring Boot
frontend/    Vue 3 壳子（登录和三个角色的布局）
docs/api.md  接口契约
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

## Docker

需要 Docker Compose。

```bash
docker compose up --build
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

种子数据里有科室、医生、就诊人、周模板和分诊规则。具体日期的号源要用管理端的「按周模板批量生成」（接口见契约，待实现）。
