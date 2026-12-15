#!/usr/bin/env bash
# 社区门诊预约挂号系统 - Docker 一键构建与部署脚本（国内源加速版）
set -euo pipefail

PULL=0
NO_CACHE=0
ACTION="up"
REGISTRY_ARG=""
FRONTEND_PORT="${FRONTEND_PORT:-5173}"
BACKEND_PORT="${BACKEND_PORT:-8080}"
MYSQL_PORT="${MYSQL_PORT:-3306}"

usage() {
  cat <<'EOF'
用法: ./deploy.sh [选项]

选项:
  --pull                 构建前执行 git pull --ff-only
  --no-cache             不使用 Docker 缓存重新构建镜像
  --registry <prefix>    指定 Docker 基础镜像前缀（如 docker.m.daocloud.io/library/，传 official 表示官方默认源）
  --frontend-port <port> 前端映射端口（默认 5173）
  --backend-port <port>  后端映射端口（默认 8080）
  --mysql-port <port>    MySQL 映射端口（默认 3306）
  --down                 停止并移除容器（保留数据库卷）
  --reset                停止并清空容器及 MySQL 数据卷
  -h, --help             显示帮助信息
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --pull) PULL=1; shift ;;
    --no-cache) NO_CACHE=1; shift ;;
    --down) ACTION="down"; shift ;;
    --reset) ACTION="reset"; shift ;;
    --registry) REGISTRY_ARG="${2:?--registry 需要参数}"; shift 2 ;;
    --frontend-port) FRONTEND_PORT="${2:?--frontend-port 需要参数}"; shift 2 ;;
    --backend-port) BACKEND_PORT="${2:?--backend-port 需要参数}"; shift 2 ;;
    --mysql-port) MYSQL_PORT="${2:?--mysql-port 需要参数}"; shift 2 ;;
    -h|--help) usage; exit 0 ;;
    *) echo "[错误] 未知参数: $1" >&2; usage; exit 1 ;;
  esac
done

step() { printf '\n==> %s\n' "$1"; }
ok()   { printf '[OK] %s\n' "$1"; }
warn() { printf '[提示] %s\n' "$1"; }
fail() { printf '[错误] %s\n' "$1" >&2; exit 1; }

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$PROJECT_ROOT"

step "1/6 检查项目目录与核心文件"
for f in docker-compose.yml backend/pom.xml backend/Dockerfile frontend/package.json frontend/Dockerfile; do
  [[ -f "$f" ]] || fail "缺少必要文件: $f"
done
ok "项目文件完整: $PROJECT_ROOT"

step "2/6 检查 Docker 与 Docker Compose 环境"
command -v docker >/dev/null 2>&1 || fail "未检测到 docker 命令，请先安装 Docker。"
docker info >/dev/null 2>&1 || fail "Docker 服务未启动，请先启动 Docker 后重试。"
docker compose version >/dev/null 2>&1 || fail "当前 Docker 不支持 'docker compose'（Compose V2）。"
ok "Docker 与 Compose V2 就绪"

if [[ "$ACTION" == "reset" ]]; then
  step "停止并清空容器与 MySQL 数据卷"
  docker compose down -v --remove-orphans
  exit 0
fi

if [[ "$ACTION" == "down" ]]; then
  step "停止并移除项目容器"
  docker compose down --remove-orphans
  exit 0
fi

port_in_use() {
  local p="$1"
  if command -v ss >/dev/null 2>&1; then
    ss -ltn 2>/dev/null | awk '{print $4}' | grep -Eq "[:.]$p$"
  elif command -v lsof >/dev/null 2>&1; then
    lsof -iTCP:"$p" -sTCP:LISTEN -Pn >/dev/null 2>&1
  else
    return 1
  fi
}

step "3/6 检查端口占用与代码更新"
if [[ -z "$(docker compose ps -q 2>/dev/null || true)" ]]; then
  for pair in "前端:$FRONTEND_PORT:--frontend-port" "后端:$BACKEND_PORT:--backend-port" "MySQL:$MYSQL_PORT:--mysql-port"; do
    IFS=':' read -r name port flag <<< "$pair"
    if port_in_use "$port"; then
      fail "${name}端口 ${port} 已被占用，请先释放或通过 ${flag} <新端口> 指定其它端口。"
    fi
  done
  ok "端口 $FRONTEND_PORT / $BACKEND_PORT / $MYSQL_PORT 空闲可用"
else
  warn "检测到项目已有容器在运行，将执行平滑重建与更新。"
fi

if [[ "$PULL" -eq 1 ]]; then
  command -v git >/dev/null 2>&1 || fail "指定了 --pull 但未找到 git 命令。"
  if [[ -n "$(git status --porcelain)" ]]; then
    warn "工作区存在未提交改动，已跳过 git pull，直接按当前本地代码构建。"
  else
    echo "正在拉取最新代码 (git pull --ff-only)..."
    git pull --ff-only
  fi
fi

step "4/6 配置国内构建与镜像加速源"
if [[ -n "$REGISTRY_ARG" ]]; then
  if [[ "$REGISTRY_ARG" == "official" ]]; then
    DOCKER_REGISTRY=""
  else
    DOCKER_REGISTRY="${REGISTRY_ARG%/}/"
  fi
elif [[ -z "${DOCKER_REGISTRY+x}" ]]; then
  DOCKER_REGISTRY=""
  if command -v curl >/dev/null 2>&1; then
    for host in docker.m.daocloud.io docker.1ms.run hub.rat.dev; do
      echo "  探测 Docker 镜像加速源: $host ..."
      if curl -sS -o /dev/null --max-time 3 "https://${host}/v2/" >/dev/null 2>&1; then
        DOCKER_REGISTRY="${host}/library/"
        break
      fi
    done
  fi
  if [[ -z "$DOCKER_REGISTRY" ]]; then
    warn "未探测到可用的第三方 Docker 加速域名，将回退使用 Docker Daemon 默认源。"
  fi
fi

export DOCKER_REGISTRY
export MAVEN_MIRROR="${MAVEN_MIRROR:-https://maven.aliyun.com/repository/public}"
export NPM_REGISTRY="${NPM_REGISTRY:-https://registry.npmmirror.com}"
export FRONTEND_PORT BACKEND_PORT MYSQL_PORT
export DOCKER_BUILDKIT=1

echo "  Docker 基础镜像前缀 : ${DOCKER_REGISTRY:-(Docker Daemon 默认)}"
echo "  Maven 镜像源        : $MAVEN_MIRROR"
echo "  npm 镜像源          : $NPM_REGISTRY"

step "5/6 构建镜像并启动容器（首次构建约需数分钟）"
BUILD_FLAGS=()
if [[ "$NO_CACHE" -eq 1 ]]; then
  BUILD_FLAGS+=(--no-cache)
fi
if ! docker compose build "${BUILD_FLAGS[@]}"; then
  fail "Docker 镜像构建失败。如遇基础镜像拉取超时，可配置 daemon registry-mirrors 后执行：./deploy.sh --registry official"
fi
docker compose up -d --remove-orphans

step "6/6 等待服务健康就绪（最长 180 秒）"
BE_URL="http://127.0.0.1:${BACKEND_PORT}/v3/api-docs"
FE_URL="http://127.0.0.1:${FRONTEND_PORT}/"
READY=0
for i in $(seq 1 90); do
  if curl -fsS -o /dev/null --max-time 3 "$BE_URL" && curl -fsS -o /dev/null --max-time 3 "$FE_URL"; then
    READY=1
    break
  fi
  if (( i % 5 == 0 )); then
    echo "  正在等待 MySQL / 后端初始化与前端就绪... ($((i * 2))s)"
  fi
  sleep 2
done

if [[ "$READY" -ne 1 ]]; then
  warn "等待超时，当前容器状态与最近日志如下："
  docker compose ps || true
  docker compose logs --tail=40 || true
  fail "服务未能按时通过健康检查。"
fi

LAN_IP=""
if command -v hostname >/dev/null 2>&1 && hostname -I >/dev/null 2>&1; then
  LAN_IP="$(hostname -I | awk '{print $1}')"
elif command -v ipconfig >/dev/null 2>&1; then
  LAN_IP="$(ipconfig getifaddr en0 2>/dev/null || ipconfig getifaddr en1 2>/dev/null || true)"
fi

echo ""
echo "============================================================"
echo "  社区门诊预约挂号系统 - Docker 部署成功并已就绪"
echo "============================================================"
echo "  前端入口（本机）  : http://localhost:${FRONTEND_PORT}"
if [[ -n "$LAN_IP" ]]; then
  echo "  前端入口（手机）  : http://${LAN_IP}:${FRONTEND_PORT}  （同一局域网/Wi-Fi）"
fi
echo "  后端 API          : http://localhost:${BACKEND_PORT}"
echo "  Swagger 接口文档  : http://localhost:${BACKEND_PORT}/swagger-ui.html"
echo "  MySQL 数据库      : localhost:${MYSQL_PORT}  (库: clinic, root / root123)"
echo "------------------------------------------------------------"
echo "  演示账号："
echo "    管理员 : admin / admin123"
echo "    医生   : doctor_zhang / doctor123"
echo "    患者   : patient_wang / patient123  |  patient_li / patient123"
echo "  提示：首次使用请先用 admin 登录 -> 排班与号源 -> 批量生成并发布。"
echo "------------------------------------------------------------"
echo "  常用运维命令："
echo "    查看日志 : docker compose logs -f"
echo "    停止服务 : ./deploy.sh --down"
echo "    清空重置 : ./deploy.sh --reset"
echo "============================================================"
