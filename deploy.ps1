<#
.SYNOPSIS
    社区门诊预约挂号系统 - Docker 一键构建与部署脚本（国内源加速版）
.DESCRIPTION
    自动检查 Docker / Compose 环境、探测国内 Docker 镜像加速源（并配置阿里云 Maven 与 npmmirror）、
    构建前后端镜像并拉起 MySQL + Spring Boot + Nginx 服务，健康检查通过后输出本机与局域网访问地址。
.EXAMPLE
    .\deploy.ps1
    .\deploy.ps1 -Pull
    .\deploy.ps1 -NoCache
    .\deploy.ps1 -Registry official
    .\deploy.ps1 -FrontendPort 8088 -BackendPort 8081
    .\deploy.ps1 -Down
    .\deploy.ps1 -Reset
#>
[CmdletBinding()]
param(
    [switch]$Pull,
    [switch]$NoCache,
    [switch]$Down,
    [switch]$Reset,
    [string]$Registry,
    [int]$FrontendPort = 5173,
    [int]$BackendPort = 8080,
    [int]$MysqlPort = 3306,
    [switch]$Help
)

$ErrorActionPreference = 'Stop'

if ($Help) {
    Get-Help -Detailed $PSCommandPath
    exit 0
}

function Write-Step([string]$Msg) {
    Write-Host ""
    Write-Host "==> $Msg" -ForegroundColor Cyan
}

function Write-Ok([string]$Msg) {
    Write-Host "[OK] $Msg" -ForegroundColor Green
}

function Write-WarnLine([string]$Msg) {
    Write-Host "[提示] $Msg" -ForegroundColor Yellow
}

function Fail([string]$Msg) {
    Write-Host "[错误] $Msg" -ForegroundColor Red
    exit 1
}

function Test-RegistryHost([string]$HostName) {
    try {
        $req = [System.Net.HttpWebRequest]::Create("https://$HostName/v2/")
        $req.Method = 'GET'
        $req.Timeout = 3000
        $req.ReadWriteTimeout = 3000
        try {
            $resp = $req.GetResponse()
            $resp.Close()
            return $true
        } catch [System.Net.WebException] {
            if ($_.Exception.Response) {
                $_.Exception.Response.Close()
                return $true
            }
            return $false
        }
    } catch {
        return $false
    }
}

function Test-HttpOk([string]$Url) {
    try {
        $resp = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 3
        return ($resp.StatusCode -ge 200 -and $resp.StatusCode -lt 400)
    } catch {
        return $false
    }
}

function Get-LanIPv4 {
    try {
        $interfaces = [System.Net.NetworkInformation.NetworkInterface]::GetAllNetworkInterfaces() |
            Where-Object {
                $_.OperationalStatus -eq [System.Net.NetworkInformation.OperationalStatus]::Up -and
                $_.NetworkInterfaceType -ne [System.Net.NetworkInformation.NetworkInterfaceType]::Loopback
            }
        foreach ($nic in $interfaces) {
            if ($nic.Description -match 'Virtual|Hyper-V|WSL|Loopback|TAP|TUN|VMware|VirtualBox|vEthernet') {
                continue
            }
            foreach ($ua in $nic.GetIPProperties().UnicastAddresses) {
                if ($ua.Address.AddressFamily -eq [System.Net.Sockets.AddressFamily]::InterNetwork) {
                    $ip = $ua.Address.IPAddressToString
                    if ($ip -notlike '127.*' -and $ip -notlike '169.254.*') {
                        return $ip
                    }
                }
            }
        }
    } catch {}
    return $null
}

$ProjectRoot = $PSScriptRoot
Set-Location $ProjectRoot

Write-Step "1/6 检查项目目录与核心文件"
foreach ($f in @('docker-compose.yml', 'backend/pom.xml', 'backend/Dockerfile', 'frontend/package.json', 'frontend/Dockerfile')) {
    if (-not (Test-Path -LiteralPath (Join-Path $ProjectRoot $f))) {
        Fail "缺少必要文件：$f，请在项目根目录运行此脚本。"
    }
}
Write-Ok "项目文件完整：$ProjectRoot"

Write-Step "2/6 检查 Docker 与 Docker Compose 环境"
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    Fail "未检测到 docker 命令。请先安装 Docker Desktop（Windows）：https://www.docker.com/products/docker-desktop/"
}
& docker info *> $null
if ($LASTEXITCODE -ne 0) {
    Fail "Docker 引擎未启动，请先打开 Docker Desktop 并等待左下角变为 Running 后再重试。"
}
& docker compose version *> $null
if ($LASTEXITCODE -ne 0) {
    Fail "当前 Docker 不支持 'docker compose'（Compose V2），请升级 Docker Desktop。"
}
Write-Ok "Docker 与 Compose V2 就绪"

if ($Reset) {
    Write-Step "停止并清空容器与 MySQL 数据卷"
    & docker compose down -v --remove-orphans
    exit $LASTEXITCODE
}

if ($Down) {
    Write-Step "停止并移除项目容器"
    & docker compose down --remove-orphans
    exit $LASTEXITCODE
}

Write-Step "3/6 检查端口占用与代码更新"
$existingContainers = & docker compose ps -q 2>$null
if ([string]::IsNullOrWhiteSpace(($existingContainers -join ''))) {
    $activeListeners = [System.Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
    $listeningPorts = @($activeListeners | ForEach-Object { $_.Port })
    foreach ($checkPort in @(
        @{ Name = '前端'; Port = $FrontendPort; Flag = '-FrontendPort' },
        @{ Name = '后端'; Port = $BackendPort; Flag = '-BackendPort' },
        @{ Name = 'MySQL'; Port = $MysqlPort; Flag = '-MysqlPort' }
    )) {
        if ($listeningPorts -contains $checkPort.Port) {
            Fail "$($checkPort.Name)端口 $($checkPort.Port) 已被占用。请先释放端口或使用 $($checkPort.Flag) <新端口> 指定其它端口。"
        }
    }
    Write-Ok "端口 $FrontendPort / $BackendPort / $MysqlPort 空闲可用"
} else {
    Write-WarnLine "检测到项目已有容器在运行，将执行平滑重建与更新。"
}

if ($Pull) {
    if (-not (Get-Command git -ErrorAction SilentlyContinue)) {
        Fail "指定了 -Pull 但未找到 git 命令。"
    }
    $dirty = & git status --porcelain
    if ($dirty) {
        Write-WarnLine "工作区存在未提交改动，已跳过 git pull，直接按当前本地代码构建。"
    } else {
        Write-Host "正在拉取最新代码 (git pull --ff-only)..."
        & git pull --ff-only
        if ($LASTEXITCODE -ne 0) {
            Fail "git pull 失败，请检查网络或分支状态。"
        }
    }
}

Write-Step "4/6 配置国内构建与镜像加速源"
$selectedRegistry = ''
if ($PSBoundParameters.ContainsKey('Registry')) {
    if ($Registry -eq 'official' -or [string]::IsNullOrWhiteSpace($Registry)) {
        $selectedRegistry = ''
    } else {
        $selectedRegistry = if ($Registry.EndsWith('/')) { $Registry } else { "$Registry/" }
    }
} elseif ($null -ne [Environment]::GetEnvironmentVariable('DOCKER_REGISTRY')) {
    $selectedRegistry = [Environment]::GetEnvironmentVariable('DOCKER_REGISTRY')
} else {
    foreach ($mirrorHost in @('docker.m.daocloud.io', 'docker.1ms.run', 'hub.rat.dev')) {
        Write-Host "  探测 Docker 镜像加速源: $mirrorHost ..."
        if (Test-RegistryHost $mirrorHost) {
            $selectedRegistry = "$mirrorHost/library/"
            break
        }
    }
    if (-not $selectedRegistry) {
        Write-WarnLine "未探测到可用的第三方 Docker 加速域名，将回退使用 Docker Daemon 默认源。"
    }
}

$env:DOCKER_REGISTRY = $selectedRegistry
if (-not $env:MAVEN_MIRROR) { $env:MAVEN_MIRROR = 'https://maven.aliyun.com/repository/public' }
if (-not $env:NPM_REGISTRY) { $env:NPM_REGISTRY = 'https://registry.npmmirror.com' }
$env:FRONTEND_PORT = [string]$FrontendPort
$env:BACKEND_PORT = [string]$BackendPort
$env:MYSQL_PORT = [string]$MysqlPort
$env:DOCKER_BUILDKIT = '1'

Write-Host ("  Docker 基础镜像前缀 : {0}" -f ($(if ($env:DOCKER_REGISTRY) { $env:DOCKER_REGISTRY } else { '(Docker Daemon 默认)' })))
Write-Host "  Maven 镜像源        : $($env:MAVEN_MIRROR)"
Write-Host "  npm 镜像源          : $($env:NPM_REGISTRY)"

Write-Step "5/6 构建镜像并启动容器（首次构建约需数分钟）"
$buildArgs = @('compose', 'build')
if ($NoCache) { $buildArgs += '--no-cache' }
& docker @buildArgs
if ($LASTEXITCODE -ne 0) {
    Fail "Docker 镜像构建失败。如遇基础镜像拉取超时，可尝试在 Docker Desktop 设置 registry-mirrors 后执行：.\deploy.ps1 -Registry official"
}

& docker compose up -d --remove-orphans
if ($LASTEXITCODE -ne 0) {
    Fail "容器启动失败，请执行 docker compose logs 查看详情。"
}

Write-Step "6/6 等待服务健康就绪（最长 180 秒）"
$beUrl = "http://127.0.0.1:$BackendPort/v3/api-docs"
$feUrl = "http://127.0.0.1:$FrontendPort/"
$ready = $false
for ($i = 1; $i -le 90; $i++) {
    if ((Test-HttpOk $beUrl) -and (Test-HttpOk $feUrl)) {
        $ready = $true
        break
    }
    if ($i % 5 -eq 0) {
        Write-Host "  正在等待 MySQL / 后端初始化与前端就绪... ($($i * 2)s)"
    }
    Start-Sleep -Seconds 2
}

if (-not $ready) {
    Write-Host ""
    Write-WarnLine "等待超时，当前容器状态与最近日志如下："
    & docker compose ps
    & docker compose logs --tail=40
    Fail "服务未能按时通过健康检查。"
}

$lanIp = Get-LanIPv4

Write-Host ""
Write-Host "============================================================" -ForegroundColor Green
Write-Host "  社区门诊预约挂号系统 - Docker 部署成功并已就绪" -ForegroundColor Green
Write-Host "============================================================" -ForegroundColor Green
Write-Host "  前端入口（本机）  : http://localhost:$FrontendPort"
if ($lanIp) {
    Write-Host "  前端入口（手机）  : http://${lanIp}:$FrontendPort  （同一局域网/Wi-Fi）"
}
Write-Host "  后端 API          : http://localhost:$BackendPort"
Write-Host "  Swagger 接口文档  : http://localhost:$BackendPort/swagger-ui.html"
Write-Host "  MySQL 数据库      : localhost:$MysqlPort  (库: clinic, root / root123)"
Write-Host "------------------------------------------------------------"
Write-Host "  演示账号："
Write-Host "    管理员 : admin / admin123"
Write-Host "    医生   : doctor_zhang / doctor123"
Write-Host "    患者   : patient_wang / patient123  |  patient_li / patient123"
Write-Host "  提示：首次使用请先用 admin 登录 -> 排班与号源 -> 批量生成并发布。"
Write-Host "------------------------------------------------------------"
Write-Host "  常用运维命令："
Write-Host "    查看日志 : docker compose logs -f"
Write-Host "    停止服务 : .\deploy.ps1 -Down"
Write-Host "    清空重置 : .\deploy.ps1 -Reset"
Write-Host "============================================================" -ForegroundColor Green
