# LLM Eval Hub：跨项目模型评测与调用管理

本项目计划用 Java 和 Spring Boot 汇总多个 AI 应用的评测运行、模型调用用量与人工复核记录。首批接入对象是多用户 RAG 知识库问答系统（项目目录和来源标识为 `qa-system`）与 AI 求职助手：两个项目各自保留业务逻辑，由本项目接收统一格式的结果，便于比较模型或提示词调整前后的表现。

> 当前状态（2026-11-20）：第六阶段已加入隔离 Compose 栈、CI 工作流与端到端冒烟脚本；本机与远端验证范围见[第六阶段说明](docs/第六阶段-隔离集成与演示.md)。两个原项目仍需显式上报，未进行真实模型全链路验收。

## 一眼看懂项目目标

```text
多用户 RAG 知识库问答系统 ─┐
                         ├→ 标准化评测与调用记录 → LLM Eval Hub API → Vue 前端展示（本地版）
AI 求职助手 ──────────────┘                                       ├→ 按项目/版本对比
                                                                 ├→ 用量与费用核算
                                                                 └→ 人工复核与失败归因
```

两个原项目的输出范围不同：知识库问答系统已有小样本真实模型评测报告，AI 求职助手目前主要是虚构案例的离线规则评估。本项目应保留“离线预置输出”“真实模型输出”“人工复核”三种来源标签，不将它们的通过率混为一个指标。

## 阶段索引与当前进度

根目录 README 是项目总入口。后续每完成一阶段，在 `docs/` 新增中文阶段说明，记录文件职责、数据流、接口、测试结果和限制，并同步更新本表。

| 阶段 | 目标 | 验收标准 | 状态 |
| --- | --- | --- | --- |
| 初始工程 | 建立 Java 17 Maven 仓库 | 确认初始骨架可构建 | 已完成：离线打包及主入口运行成功 |
| 第一阶段 | Spring Boot 服务、MySQL 迁移和评测运行基础表 | 服务可启动，空库可迁移，运行记录可写入和查询 | 已实现；验证范围见[阶段说明](docs/第一阶段-服务与评测运行.md) |
| 第二阶段 | 统一结果格式，导入知识库问答系统已有评测报告 | 一份真实报告可导入、去重和追溯来源；测试覆盖重复导入 | 已实现；验证范围见[阶段说明](docs/第二阶段-qa-system报告导入.md) |
| 第三阶段 | 同案例集的版本对比、失败分类、人工复核及首版 Vue 展示 | 可在页面查看运行列表、逐例结果和同口径版本对比，保存审核结论；不混合不同分母的指标 | 已实现本地版；验证范围见[阶段说明](docs/第三阶段-版本对比与前端展示.md) |
| 第四阶段 | 模型调用用量与费用核算 | 有真实 token 用量和价格版本时可核算；缺失数据明确标记 | 已实现手动登记与本地展示；验证范围见[阶段说明](docs/第四阶段-模型调用用量与费用.md) |
| 第五阶段 | 接入 AI 求职助手，并让两个原项目自动上报 | 两个项目各有可追溯记录；重复上报不产生重复数据 | 已实现显式发布与原文件重试；隔离验证见[阶段说明](docs/第五阶段-双项目评测上报.md) |
| 第六阶段 | 隔离集成测试、Docker Compose、CI 和演示流程 | 新环境可按文档启动前后端，端到端验证导入、页面对比和重启恢复 | 本机与首次远端 CI 均通过，见[阶段说明](docs/第六阶段-隔离集成与演示.md) |

每阶段都补充接口、数据流、测试和限制记录。优先接入一个项目的已有真实报告，再扩展为两个项目自动上报；不按计划名称宣称功能已完成。

## 为什么做

现有两个 AI 项目的评测结果分别保存在脚本、JSON 报告或命令行输出中。跨项目查看模型版本、案例集变化、失败原因和调用成本时，需要手工整理；其中费用和人工复核记录仍有明确空缺。本项目围绕这个已经出现的问题建设一个独立的 Java 后端，同时展示 Spring 体系下的接口设计、事务、SQL 和集成测试能力。

## 规划的技术栈与边界

- **当前核心**：Java 17、Spring Boot、Spring MVC、MyBatis、Spring JDBC、MySQL、Flyway 和 JUnit。具体依赖以 `pom.xml` 为准；第六阶段用独立 Compose 栈做实库集成验证，未使用 Testcontainers。
- **当前前端**：仓库根目录的 `frontend/` 使用 Vue 3、TypeScript 和 Vite。前端通过 `/api` 获取真实数据；Maven 构建后端，pnpm 独立构建前端。开发时使用 Vite 代理；Compose 用 Nginx 在本机托管构建后的页面并代理 API。
- **跨项目接入**：约定统一的运行 ID、项目来源、案例集版本、模型标识、指标定义和结果来源。上报接口需处理重复提交与版本兼容，原项目可通过 HTTP 客户端或报告导入接入。
- **费用核算**：只在取得供应商返回的 token 用量和已记录的价格版本时计算；缺少用量或价格时明确标记“无法计算”，不按字符数猜测实际费用。
- **按需扩展**：只有出现缓存、限流或异步批量处理的实测需求，再评估 Redis、任务队列等组件。首版不预设微服务拆分。
- **数据保护**：默认只接收指标、运行元数据和必要的错误分类，不上传真实简历、知识库原文、完整提示词、API Key 或数据库密码。

## 规划的数据与接口

运行元数据、两个项目各自的评测结果、QA 同口径比较、人工复核及调用用量已实现：

1. 已实现保存和查询评测运行元数据：来源项目、运行标签/时间、可空模型和提示词版本、案例集版本、结果来源和状态。
2. 已实现导入知识库问答系统的逐例结果和汇总指标，保存案例 ID、类别、检查值、分母、指标定义版本与来源哈希；第三阶段加入规则失败分类和追加式人工审核记录。
3. 已实现保存调用用量：请求关联 ID、耗时、输入/输出 token、价格版本和可核算费用；缺少字段时明确标记不可核算。两个原项目可显式发布并关联返回的运行 ID；默认不连接 Hub。
4. 已实现按项目、案例集版本、模型筛选运行，并在同一案例集、结果来源、指标定义及分母一致时对比两次已导入报告，显示指标差值与新增失败分类。

同名指标也可能使用不同样本或分母；比较接口会核对来源、案例集、题目集合、`k`、指标定义和分母。各阶段接口及表见[第一阶段](docs/第一阶段-服务与评测运行.md)、[第二阶段](docs/第二阶段-qa-system报告导入.md)、[第三阶段](docs/第三阶段-版本对比与前端展示.md)及[第四阶段说明](docs/第四阶段-模型调用用量与费用.md)。

## 前端展示

首版 Vue 页面已在第三阶段实现：运行列表支持按来源项目、案例集和模型标识筛选；运行详情展示逐例结果、失败分类和结果来源；对比页只展示后端确认同口径的两次运行，并标出新增或已消失的失败分类；人工复核页保存审核结论及历史。页面区分真实模型输出、离线预置输出和人工复核，对缺失的用量或费用显示“暂无数据”。

第四阶段已在运行详情加入用量和费用展示；第五阶段加入 AI 求职助手逐例规则结果展示；第六阶段增加可复现的本地 Compose 页面和浏览器冒烟验证。运行列表可按项目筛选，但两项目指标不合并比较。旧报告没有落盘 token 和价格，因此显示缺失状态。`frontend/node_modules/` 和构建产物被忽略，锁文件留在仓库中。当前无公网部署或登录鉴权，不应把本机 API 直接暴露公网。

## 当前目录与运行方式

```text
pom.xml                                  Java 17 Spring Boot Maven 配置
src/main/java/dev/llmevalhub/Main.java  Web 服务主入口
src/main/java/dev/llmevalhub/run/        评测运行 API、事务与 MyBatis Mapper
src/main/java/dev/llmevalhub/importer/   知识库问答系统报告解析、导入、查询与 Spring JDBC 持久化
src/main/java/dev/llmevalhub/comparison/ 同口径比较与自动失败分类
src/main/java/dev/llmevalhub/review/     人工审核历史接口
src/main/java/dev/llmevalhub/usage/      模型调用记录、价格版本和费用核算
src/main/java/dev/llmevalhub/job/        求职助手规则报告导入、去重与查询
src/main/resources/db/migration/         Flyway 数据库迁移
src/test/resources/qa-system/             五题真实评分报告的测试副本
frontend/                                Vue 3 + TypeScript + Vite 本地页面
compose.yaml、Dockerfile、frontend/Dockerfile 本地 MySQL、后端与 Nginx 页面栈
scripts/smoke.py、scripts/check-page.mjs     导入、对比、重启及浏览器冒烟
.github/workflows/ci.yml                   Maven、Vue 与 Compose CI 流程
.gitignore                               IDE、构建产物和本地环境文件忽略规则
docs/初始工程与现有评测调研.md            两个原项目的只读文件调研
docs/第一阶段-服务与评测运行.md           第一阶段接口、配置、测试与限制
docs/第二阶段-qa-system报告导入.md         第二阶段数据映射、导入用法、验证与限制
docs/第三阶段-版本对比与前端展示.md        第三阶段比较口径、复核、前端及验证
docs/第四阶段-模型调用用量与费用.md        第四阶段调用、价格、费用口径与验证
docs/第五阶段-双项目评测上报.md           第五阶段双项目发布、数据口径与验证
docs/第六阶段-隔离集成与演示.md           第六阶段 Compose、CI、演示与验证
```

### Docker Compose 运行

启动 Docker Desktop 后，在仓库根目录执行以下命令。首次构建需要 Java 17、Maven、Node.js 24 和 pnpm 11：当前 Dockerfile 将宿主机预先构建的后端 jar 和前端 `dist/` 打包进镜像。MySQL 在独立容器中运行，无需在 Windows 上安装 MySQL。

```powershell
cd D:\llm-eval-hub # 换成自己的项目目录
mvn -B package
cd frontend
pnpm install --frozen-lockfile
pnpm build
cd ..
```

首次运行时，在项目根目录创建被 Git 忽略的 `.env`，供 Compose 读取数据库密码：

```powershell
if (-not (Test-Path .env)) {
    $hubPassword = [guid]::NewGuid().ToString('N')
    Set-Content -Path .env -Value "HUB_DB_PASSWORD=$hubPassword" -Encoding ascii
}
docker compose up -d --build
docker compose ps
```

已有 `.env` 时保留原密码：MySQL 数据卷初始化后，单独修改 `.env` 不会自动更改数据库账号密码。打开 [http://127.0.0.1:5173/](http://127.0.0.1:5173/)；后端 API 地址为 `http://127.0.0.1:18080/`。默认端口仅对本机开放。

日常启动已构建的镜像使用 `docker compose up -d`；查看日志使用 `docker compose logs -f`；停止服务使用 `docker compose down`。停止后数据保留在 Docker 的 MySQL 数据卷中，不会自动同步到另一台电脑。**`docker compose down -v` 会删除该数据卷及其中的数据。**修改代码后需要重新执行相应的 Maven 或前端构建，再执行 `docker compose up -d --build`。完整演示和排查见[第六阶段说明](docs/第六阶段-隔离集成与演示.md)。

### 本机直接运行

此方式的后端运行在 Windows 上，默认连接本机 `127.0.0.1:3306`，不会自动使用 Compose 容器内的 MySQL 或其数据。安装 JDK 17、Maven 3.9.16 和 MySQL 8，创建空库和专用账号，并在 PowerShell 中从仓库根目录设置 `DB_URL`、`DB_USER`、`DB_PASSWORD`。具体权限和示例见[第一阶段说明](docs/第一阶段-服务与评测运行.md)。运行：

```powershell
mvn -B package
java -jar target\llm-eval-hub-0.1.0-SNAPSHOT.jar
```

应用默认监听 `127.0.0.1:8080`，提供运行、两项目报告导入与结果、QA 比较、分类、人工复核及调用用量 API；求职助手导入与两项目发布方式见[第五阶段说明](docs/第五阶段-双项目评测上报.md)。数据库迁移在启动时执行。仓库没有真实密码；本地 Compose 启动方式见[第六阶段说明](docs/第六阶段-隔离集成与演示.md)。

前端使用 Node.js 24 与 pnpm 11，从独立终端启动：

```powershell
cd frontend
pnpm install --frozen-lockfile
pnpm dev
```

打开 `http://127.0.0.1:5173/`。开发代理将 `/api` 请求转发到本机后端 `8080`；`pnpm build` 会先检查 TypeScript，再生成静态构建产物。启动与限制详见[第三阶段说明](docs/第三阶段-版本对比与前端展示.md)。

本机默认 `java` 启动器没有正常返回；实际验证显式选择 `E:\java17`，使用以下命令（其他机器将路径换为自己的 JDK 17 安装位置）：

```powershell
$env:JAVA_HOME = 'E:\java17'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
mvn -version
mvn -B package
java -jar target\llm-eval-hub-0.1.0-SNAPSHOT.jar
```

本机 JDK 为 Oracle 17.0.12，Maven 为 3.9.16。各阶段具体构建、测试与数据库验证结果见对应[第一阶段](docs/第一阶段-服务与评测运行.md)、[第二阶段](docs/第二阶段-qa-system报告导入.md)、[第三阶段](docs/第三阶段-版本对比与前端展示.md)、[第四阶段](docs/第四阶段-模型调用用量与费用.md)、[第五阶段](docs/第五阶段-双项目评测上报.md)和[第六阶段说明](docs/第六阶段-隔离集成与演示.md)；上面的环境变量路径仅适用于本机。

## 现有项目调研索引

两个原项目初始案例、脚本、报告字段、模型客户端和当时的验证范围见[初始工程与现有评测调研](docs/初始工程与现有评测调研.md)。该文档是历史快照；当前接入能力和限制以[第五阶段说明](docs/第五阶段-双项目评测上报.md)为准。求职助手已有 20 个虚构案例的离线规则结果；真实模型评估和真人语义复核仍未完成。

## 验证范围与下一步

第六阶段的本地 Compose、演示命令、CI 工作流及验证限制见[阶段说明](docs/第六阶段-隔离集成与演示.md)。仓库内报告与合成规则结果的导入、浏览器对比和整栈重启恢复已在本机及首次远端 CI 验证；没有运行真实模型，也不从旧报告推断 token 或真实费用。

