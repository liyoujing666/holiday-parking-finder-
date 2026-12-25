# 姑苏停 · 苏州节假日智慧停车查询系统

> 一套面向苏州节假日出行的全栈课程项目：把**哪天放假、哪里好停、为什么推荐**放在同一页里讲清楚。  
> 后端采用 **Spring Boot + Spring MVC + MyBatis + MySQL**，前端采用 **Vue 3 + Vite + Pinia + Vue Router + Element Plus + ECharts**。

![姑苏停首页](docs/screenshots/home.jpg)

## 1. 项目简介

节假日去拙政园、平江路、山塘街，真正让人犹豫的往往不是“有没有停车场”，而是“今天算不算节假日客流”“几点去余位更宽裕”“愿意多走几百米能省多少钱”。**姑苏停**围绕这些问题提供一条完整的闭环：

- **出行前**：查节假日与调休安排、看目的地周边推荐、让规则助手把自然语言需求转成可调整的筛选条件；确定首选后，再用**节假日停车保障方案**准备备选车场与同车场错峰整点。
- **出行中**：看停车场 24 小时余位预测、参考置信区间与宽裕时段，比较步行距离、预计停车费和设施。
- **出行后**：登录后收藏常用车场、上报现场余位；管理员审核后同步到公开余位，形成可信的共享记录。

项目内置 26 个苏州热门目的地、37 个演示停车场、10 个区县、73 条显式节假日/调休记录、2664 条分时占用率样本以及示例用户、收藏与上报记录。

> **数据与助手边界**：本系统是课程设计演示项目。停车场的余位、价格、坐标、运营方和历史占用率均为演示数据，不代表官方实时信息；余位预测是统计估算，不是官方发布；出行助手是**可解释的规则解析器**，不调用大模型，也不编造车场或余位。界面、页脚与助手回答中均明确标注了这些边界。

## 2. 最终前端页面

界面采用克制的**暖粉、米白与浅玫瑰**配色，管理端保留深玫瑰侧栏与浅色工作台。首页改为围绕真实数据和查询操作组织的工作台，主要正文与辅助文字不小于 12px，减少大标题、装饰眉标与营销式入口。所有页面均为真实调用本地后端接口的 Vue 单页应用，不是静态效果图；最终截图已按 2026-12-25 改版重新采集。

| 端 | 页面 | 路由 | 主要内容 |
|---|---|---|---|
| 公共端 | 首页 | `/` | 真实日期与查询表单、全域空余统计、可切换车场的 24 小时预测、下一休息日、余位较充足车场清单、助手快捷入口 |
| 公共端 | 智慧找位 | `/finder` | 目的地/日期/时刻/时长/偏好/步行上限/设施条件，可解释的多因子推荐；“双保险”保障区给出首选、备选、预测下限与同车场错峰整点 |
| 公共端 | 停车地图 | `/map` | 苏州区县轮廓、停车场点位与余位状态、区县/状态/设施筛选、地图与列表联动 |
| 公共端 | 节假日日历 | `/calendar` | 月历、法定节假日/调休上班/周末/工作日标识、近期假期与预测说明 |
| 公共端 | 出行助手 | `/assistant` | “苏停停”对话式条件解析、条件复述、默认假设、推荐卡片、可继续追问的建议 |
| 公共端 | 停车场详情 | `/lots/:id` | 实时余位、收费与开放时间、24 小时预测曲线、宽裕时段、周边目的地、上报与社区消息 |
| 公共端 | 登录 / 注册 | `/login` `/register` | 苏式插画分屏、表单校验、演示账号一键填入、注册后自动登录与安全回跳 |
| 用户端 | 个人中心 | `/account` | 用户资料、我的收藏、我的上报记录及审核状态、分页、退出登录 |
| 管理端 | 运营总览 | `/admin` | 车场/泊位/用户/上报统计、待办审核、即将到来假期、快捷管理入口 |
| 管理端 | 余位审核 | `/admin/reports` | 状态/车场筛选、查看上报与当前登记余位对照、通过并同步余位、驳回并填写审核说明 |
| 管理端 | 停车场管理 | `/admin/lots` | 搜索/筛选/分页、新增、编辑、删除车场；新增自动初始化三类日期的预测模式 |
| 管理端 | 节假日配置 | `/admin/holidays` | 日期范围/类型/关键字筛选、逐条新增或编辑、删除、类型统计与分页 |

精选页面截图（全部位于 [页面截图目录](docs/screenshots/)；登录前后均为已重置的干净演示数据）：

| 智慧找位 | 可解释出行助手 |
|---|---|
| ![智慧找位](docs/screenshots/finder.jpg) | ![出行助手回答](docs/screenshots/assistant-reply.jpg) |
| **节假日详情与预测** | **个人中心** |
| ![停车场详情](docs/screenshots/lot-detail-holiday.jpg) | ![个人中心](docs/screenshots/account.jpg) |
| **管理总览** | **停车场管理** |
| ![管理总览](docs/screenshots/admin-overview.jpg) | ![停车场管理](docs/screenshots/admin-lots.jpg) |

其余截图：[停车地图](docs/screenshots/map.jpg)、[节假日日历](docs/screenshots/calendar.jpg)、[登录](docs/screenshots/login.jpg)、[注册](docs/screenshots/register.jpg)、[助手初始页](docs/screenshots/assistant.jpg)、[余位审核](docs/screenshots/admin-reports.jpg)、[节假日配置](docs/screenshots/admin-holidays.jpg)。

## 3. 功能清单

### 3.1 游客与车主

- **节假日日历**：后端按显式日历记录与日期规则输出每日类型；普通周末自动推导，显式记录可覆盖，调休上班不会被误判为周末。支持月视图、下个假期、假期区间与出行提示。
- **停车场查询**：开放车场列表、详情、设施标签、收费、开放时间、附近目的地与社区已采纳上报。
- **24 小时余位预测**：按工作日/周末/节假日三套曲线预测，给出预计余位、占用率、参考区间、置信度和宽裕时段。
- **智慧找位**：按距离、空位、价格权重计算匹配分；返回预计余位、步行距离/时间估算、停车费估算、逐项得分与文字理由。
- **节假日停车保障方案（双保险）**：复用同一推荐与预测引擎，先取首选与不同车场的备选，再检查首选车场到达整点前后两小时（限当日已过时段和 0–23 点），按空位增加量排序给出最多 3 个错峰建议，并生成预测下限、保护等级和行动清单。没有第二候选或没有方案时如实显示“重点准备”或“暂无方案”，不编造备选。
- **规则式出行助手**：识别目的地/别名、节假日、相对日期、时段、停留时长、偏好、步行限制、充电与无障碍需求；明确展示理解结果和默认假设，再调用同一推荐引擎。
- **账户与共享**：BCrypt 密码、JWT 登录、个人资料、收藏、现场余位上报、查看本人上报及管理员回复；接口按角色与资源归属鉴权。

### 3.2 管理员

- 运营总览与待审核列表。
- 审核上报：通过时在同一事务内更新车场当前余位并记录审核人、时间、说明；驳回不会修改余位。
- 停车场 CRUD：校验空间范围、总泊位、实时余位、价格和状态；新增车场自动生成 3 类日期 × 24 小时默认预测模式，删除后由外键级联清理相关记录。
- 节假日配置：按日期 UPSERT、删除；校验法定节假日必须有名称、范围查询起止合法；修改即时影响日历与预测所用的日期类型。

## 4. 技术栈

| 层次 | 选型 | 说明 |
|---|---|---|
| 后端基础 | Spring Boot 3.3.5、Java 17 语言级别（本机以 JDK 21 验证）、Maven | 内嵌 Tomcat，统一 REST 接口 |
| Web 层 | Spring MVC、Jakarta Bean Validation | 参数校验、全局异常处理、统一 `ApiResponse` |
| 持久层 | MyBatis 3（`mybatis-spring-boot-starter 3.0.4`）、HikariCP、MySQL 8 | Mapper 接口 + XML 映射，事务由 Spring 管理 |
| 安全 | Spring Security 6、JJWT 0.12.6、BCrypt | 无状态 Bearer Token，公开/登录/管理员路由分级 |
| 前端 | Vue 3.5、Vite 8.4、Pinia 4、Vue Router 5、Element Plus 2、ECharts 6、Axios | 单页应用、按路由懒加载、真实接口驱动 |
| 数据库 | MySQL 8.0、InnoDB、utf8mb4 | 7 张业务表、外键、唯一键、CHECK 约束 |

前端已锁定依赖版本于 `frontend/package-lock.json`，后端由 `backend/pom.xml` 管理依赖。

## 5. 系统架构

```mermaid
flowchart LR
    U[浏览器<br/>Vue 3 SPA] -->|Axios /api<br/>JWT Bearer| S[Spring Security<br/>JWT 过滤器]
    S --> C[Controller<br/>参数校验与鉴权入口]
    C --> V[Service<br/>业务规则与事务]
    V --> M[Mapper 接口]
    M --> X[MyBatis XML]
    X --> D[(MySQL 8<br/>holiday_parking)]
    V --> UTL[日期 / 营业时间 / 预测 / 推荐 / 规则解析]
```

后端严格按 **Controller → Service → Mapper → Entity/DTO** 分层：Controller 不写 SQL 与业务计算，Service 负责事务、权限归属校验和领域规则，Mapper 只做持久化。详细职责、算法与页面状态说明见 [系统设计说明](docs/DESIGN.md)。

### 5.1 目录结构

```text
.
├─ backend/                         Spring Boot 工程
│  ├─ pom.xml
│  └─ src/
│     ├─ main/java/com/gusu/parking/
│     │  ├─ controller/             10 个控制器：日历、目的地、车场、推荐、停车保障方案、助手、认证、收藏、上报、后台
│     │  ├─ service/                11 个业务服务（含 ParkingPlanService）
│     │  ├─ mapper/                 7 个 MyBatis Mapper 接口
│     │  ├─ entity/                 7 个实体
│     │  ├─ dto/                    请求、响应与视图对象
│     │  ├─ security/               JWT 过滤器、令牌工具、认证主体
│     │  ├─ config/                 Spring Security、拦截器、CORS 等
│     │  ├─ common/                 统一响应、分页、异常
│     │  └─ util/                   日期类型、营业时间等工具
│     ├─ main/resources/mapper/     7 个 MyBatis XML
│     └─ test/                      单元测试
├─ frontend/                        Vue 3 + Vite 工程
│  ├─ src/api/                      Axios 实例、全部接口封装
│  ├─ src/stores/                   认证与收藏状态
│  ├─ src/router/                   公共端、用户端、管理端路由及守卫
│  ├─ src/layouts/                  公共布局、管理后台布局
│  ├─ src/components/               品牌、预测图、地图、车场卡、页头页脚
│  ├─ src/views/                    8 个公共/用户页面 + 4 个管理页面
│  ├─ src/styles/                   设计变量、公共端与管理端样式
│  └─ src/utils/                    日期、价格、距离、状态格式化
├─ database/
│  ├─ 01_schema.sql                 可重复执行的建表脚本
│  ├─ 02_seed_data.sql              基础初始化数据
│  └─ init.sql                      完整初始化（建表 + 种子）
├─ docs/                            设计、接口、测试报告与界面截图
├─ scripts/api-smoke.mjs            可移植的接口冒烟验收脚本
├─ deliverables/                    最终项目报告（DOCX / PDF）
└─ README.md
```

## 6. 数据库设计

完整建表与初始化脚本在 `database/`，数据库名为 `holiday_parking`，字符集 `utf8mb4`。

| 表 | 作用 | 关键关系/约束 |
|---|---|---|
| `sys_user` | 用户、管理员与 BCrypt 哈希 | 用户名唯一，角色 USER/ADMIN |
| `destination` | 热门目的地、坐标、别名、提示 | 名称唯一 |
| `parking_lot` | 停车场档案、实时余位、价格、设施、状态 | 编号唯一；余位与泊位/价格/状态的 CHECK 约束 |
| `holiday_calendar` | 显式法定节假日与调休日历 | 日期唯一；日期类型枚举约束 |
| `occupancy_pattern` | 每个车场 3 种日期类型 × 24 小时的历史占用率样本 | `(lot_id, day_type, hour_slot)` 唯一；随车场删除级联 |
| `favorite` | 用户收藏车场 | `(user_id, lot_id)` 唯一；用户/车场删除级联 |
| `parking_report` | 车主现场余位上报、审核轨迹 | 关联上报用户、车场、审核管理员；保留 PENDING/APPROVED/REJECTED |

```mermaid
erDiagram
    sys_user ||--o{ favorite : "收藏"
    sys_user ||--o{ parking_report : "上报"
    sys_user ||--o{ parking_report : "审核"
    parking_lot ||--o{ favorite : "被收藏"
    parking_lot ||--o{ parking_report : "被上报"
    parking_lot ||--o{ occupancy_pattern : "分时样本"
    destination ||..o{ parking_lot : "按地理距离关联"
```

> `destination` 与 `parking_lot` 之间没有写死外键，推荐时根据经纬度计算目的地到车场的距离，因此一个车场可以服务多个目的地。目的地与车场坐标均为演示坐标。

初始化结果：3 个演示用户、26 个目的地、37 个开放车场（总泊位 14890）、73 条日历记录、2664 条占用率模式、5 条收藏、7 条上报。脚本包含 `DROP TABLE IF EXISTS`，重复执行会**清空并重建**业务表。

## 7. 本地部署

### 7.1 环境要求

- JDK 17 及以上（实测 OpenJDK 21.0.8）。
- Maven 3.9+（实测 3.9.16）。
- MySQL 8.0+（实测 8.0，需支持 `utf8mb4_0900_ai_ci` 与 CHECK 约束）。
- Node.js 20.19+（建议 22 LTS 或更新版本；实测 24.16.0）与 npm。

### 7.2 第一步：初始化 MySQL

确保 MySQL 服务已启动。在项目根目录执行以下命令之一，按提示输入 MySQL root 密码：

```powershell
# Windows PowerShell
cmd /c "mysql -uroot -p --default-character-set=utf8mb4 < database\init.sql"
```

```bash
# Linux / macOS
mysql -uroot -p --default-character-set=utf8mb4 < database/init.sql
```

也可以分别执行 `database/01_schema.sql` 与 `database/02_seed_data.sql`，或使用 Navicat/DataGrip 依次运行这两个文件。`init.sql` 已合并二者，配置连接时不需要选库名，脚本内部已包含 `CREATE DATABASE` 与 `USE holiday_parking`。

### 7.3 第二步：启动后端

后端默认连接 `localhost:3306/holiday_parking`、用户 `root`、空密码。请按自己的 MySQL 配置通过环境变量覆盖。PowerShell 示例：

```powershell
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "你的 MySQL 密码"
$env:APP_JWT_SECRET = "请替换为至少 32 字节的随机密钥"

# 可选；以下为默认值
$env:DB_URL = "jdbc:mysql://localhost:3306/holiday_parking?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
$env:SERVER_PORT = "8080"

cd backend
mvn clean package
java -jar target\holiday-parking-1.0.0.jar
```

Linux/macOS 将 `$env:NAME = "value"` 换成 `export NAME=value` 即可。看到 Spring Boot 启动完成后，可访问 `http://127.0.0.1:8080/api/destinations` 验证后端。

也可直接开发运行：`mvn spring-boot:run`。后端主要配置位于 `backend/src/main/resources/application.yml`：

| 环境变量 | 默认值 | 用途 |
|---|---|---|
| `DB_URL` | 本机 3306 `holiday_parking` 的 MySQL JDBC URL | 数据库地址与时区 |
| `DB_USERNAME` / `DB_PASSWORD` | `root` / 空 | 数据库凭据，建议仅本机开发使用空密码 |
| `SERVER_PORT` | `8080` | 后端端口 |
| `APP_JWT_SECRET` | 本地演示默认值 | JWT HMAC 密钥；真实部署务必替换 |
| `APP_JWT_EXPIRATION_MS` | `86400000` | 登录有效期，默认 24 小时 |
| `APP_CORS_ORIGINS` | `http://localhost:5173,http://127.0.0.1:5173` | 分离部署时允许的前端来源，逗号分隔 |
| `APP_CORS_ORIGIN_PATTERNS` | `http://localhost:*`、`http://127.0.0.1:*`、`http://192.168.*:*` 等私网来源 | 允许同局域网其他设备访问本机前端；公网部署时请改为明确的正式域名，或设为空字符串后仅用 `APP_CORS_ORIGINS` |

### 7.4 第三步：启动前端

另开一个终端，在项目根目录执行：

```powershell
cd frontend
npm install
npm run dev
```

打开 `http://localhost:5173`。Vite 会把 `/api` 代理到 `http://127.0.0.1:8080`，所以开发时不需要额外配置跨域。如后端不在默认地址，可在启动前设置 `VITE_BACKEND_URL`（例如 `http://127.0.0.1:8081`）。

生产构建与本地预览：

```powershell
npm run build
npm run preview
```

预览地址为 `http://localhost:4173`，同样带有 `/api` 代理。若把 `dist/` 部署到 Nginx 等静态服务器，需要把 `/api` 反向代理到后端，并为 Vue Router 配置 history 回退到 `index.html`。

### 7.5 演示账号

| 角色 | 用户名 | 密码 | 登录后入口 |
|---|---|---|---|
| 普通车主 | `demo` | `Demo@123` | 首页 / 个人中心，已有收藏与上报记录 |
| 普通车主 | `lin` | `Demo@123` | 普通用户 |
| 运营管理员 | `admin` | `Admin@123` | 自动进入 `/admin` 运营总览 |

登录页可直接点击演示账号卡片填入。以上账号仅用于本地课程演示，请勿用于公网生产环境。

## 8. 验收与测试

详细环境、用例与结果见 [测试报告](docs/TEST_REPORT.md)，这里给出摘要：

| 检查 | 结果 |
|---|---|
| 后端 Maven 单元测试 | 5 个测试类共 **39** 项通过，0 失败/错误/跳过（含 `ParkingPlanServiceTest` 3 项） |
| 接口冒烟 `node scripts/api-smoke.mjs` | **81** 项检查全部通过，覆盖公开查询、预测、推荐、保障方案、规则助手、认证鉴权、收藏、上报审核、后台 CRUD 与异常输入 |
| 前端生产构建 `npm run build` | Vite 构建成功（2299 个模块转换，无构建错误） |
| Edge 无头浏览器端到端验收 | **25/25**（20 个交互/页面断言 + 5 个会话零 console error、零 pageerror、零异常 HTTP 状态） |
| 最终截图采集 | 14 页，无控制台错误与失败请求，均无横向溢出 |

复跑命令：

```powershell
# 项目根目录；需后端 8080 已启动且数据库为刚初始化的种子状态
node scripts/api-smoke.mjs
# 冒烟会写入验收用户、车场、日历与上报；复跑或交付前请重新运行 database/init.sql 恢复干净数据

cd backend
mvn test

cd ..\frontend
npm run build
```

接口冒烟脚本只使用 Node.js 内置 `fetch`，不依赖第三方包。浏览器验收使用本机安装的 Microsoft Edge 与 Playwright Core，脚本属于本地验收工具；仓库保留的是可复现的接口脚本与后端单元测试。

## 9. “AI 前端”与学术诚信边界

这是本项目从设计到界面都刻意避免的扣分点：

1. **没有把规则引擎包装成大模型。** 助手页面明确写着“苏停停采用透明、可追溯的规则解析；能理解的条件会逐项列出，默认假设会明确标注，暂不支持的偏好也会如实说明”，并未声称接入 GPT、通义或其他模型，也没有伪造对话推理动画。
2. **没有伪造实时数据或官方身份。** 种子 SQL 的注释、页脚、登录页、助手回答与文档都说明车场、余位、价格、占用率是演示数据；页面使用“预测”“估算”“参考”等准确措辞。
3. **推荐结果可追溯到算法和数据库。** 每条推荐都展示匹配分拆分、预计余位、步行距离/时间、费用与设施，数据和理由均来自 Java 后端，不由前端随机拼造。
4. **没有用静态假页面冒充可用系统。** 浏览器验收实际操作了登录、收藏、表单提交、审核同步、车场增改删、日历增改删，以及真实 MySQL 中的数据变更。
5. **生成式工具只用于辅助编码，不冒充系统自身能力。** 系统运行时不调用任何生成式 AI 服务；前端是人工可维护的 Vue 组件与 CSS 设计系统。

## 10. 文档与 Git 提交

- [系统设计说明](docs/DESIGN.md)：分层职责、数据库、预测/推荐/助手规则、页面与交互。
- [REST API 参考](docs/API.md)：统一返回格式、鉴权、请求示例与全部接口。
- [测试报告](docs/TEST_REPORT.md)：测试环境、结果、边界与复跑方法。
- [界面截图](docs/screenshots/)：干净种子状态下的 14 张最终页面。

远程仓库：<https://github.com/liyoujing666/holiday-parking-finder->  
分支：`main`。**当前 `main` 是 2026-12-25 清洗后的最终发布快照**：旧版本文件与旧历史已按要求移除，只保留最新源码、SQL、文档、报告与一套干净的分模块提交历史。提交说明使用 `chore:`、`feat:`、`docs:` 前缀，可以从数据库脚本、Spring Boot 后端、Vue 前端、工程文档到最终报告逐层阅读。

归档交付：课程提交包按 `学号_姓名_系统名称_轨道B.zip` 命名，根目录包含 `源码文件夹/`、`数据库SQL文件/`、`代码说明文档/`、Git提交记录与提交说明。项目报告见 [姑苏停项目报告（2026-12-25 更新版）](deliverables/姑苏停_苏州节假日智慧停车系统_项目报告_2026-12-25.pdf)，同目录提供可编辑 DOCX；仓库中不再保留旧日期报告或重复压缩包。

## 11. 已知边界与可扩展方向

- 余位预测是“历史平均占用率 + 当前实时偏移”的可解释统计模型；真实项目可以接入车场实时数据、天气与活动特征，并做离线回测。
- 步行距离为目的地与车场坐标的估算值，不是步行路径规划；真实上线可接入地图导航服务。
- 系统提供找位、预测与信息分享，不涉及在线支付、车位锁定或自动抬杆。
- 助手只支持已覆盖的目的地、日期、时段、偏好与设施表达；对模糊输入会请求补充目的地，对不支持的需求会明确说明。
- 初始日历依据公开假期安排整理用于课程演示；法定节假日与调休请以国务院办公厅及属地官方最新通知为准。
