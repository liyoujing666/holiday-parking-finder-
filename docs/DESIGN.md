# 系统设计说明

## 1. 目标与边界

“姑苏停”面向苏州节假日自驾出行，将日历、余位预测、停车场推荐、现场反馈与运营管理放在一个系统中。设计目标有四条：

1. **分层清楚**：控制器只负责 HTTP 边界，业务规则集中在 Service，持久化由 MyBatis Mapper/XML 完成，实体与传输对象分离。
2. **结果讲得清**：余位给出预测区间与置信度，推荐给出分项得分与理由，助手给出识别条件和默认假设。
3. **数据可闭环**：用户上报经过管理员审核后回写车场实时余位；车场、日历配置修改即时影响查询、预测与推荐。
4. **不越界、不伪装**：演示数据、统计预测与规则助手均在界面和文档中如实说明，不冒充官方数据或大模型。

### 1.1 2026-12-25 界面改版与保障方案

- **视觉**：主色由松绿调整为暖粉、米白和浅玫瑰，按钮使用小圆角与无衬线标题；页头、页脚、品牌标与表格样式统一为轻量业务界面，保留状态成功绿、提醒金和错误红的语义色。
- **首页**：围绕“查哪个目的地、何时到、余位怎样变化”组织为业务工作台：查询表单、实时汇总、24 小时预测、下一休息日与余位清单直接使用现有 REST 接口，首屏不再使用大幅宣传区。
- **智能增强**：新增 `ParkingPlanService` / `POST /api/plans/parking`，由已解释推荐结果取首选与不同车场的备选；在同一首选车场检查所选整点前后两小时，取预测空位增加为正、且不早于当前小时的整点，按增加量降序截取前 3 个错峰建议。返回 `primary`、`backup`、`alternatives`、`bufferSpaces`（首选预测下限）、`protectionLabel`（双点保障 / 重点准备 / 暂无方案）、`headline`、`summary` 与 `actions`。该能力是既有预测和推荐的组合编排，不是新训练模型，也不改变原评分公式。

## 2. 总体架构

```mermaid
flowchart TB
    subgraph Browser["浏览器 · Vue 3 SPA"]
      Views[Views / Layouts]
      Stores[Pinia auth / favorites]
      API[api/index.js · Axios]
      Charts[ECharts 预测图 / 区县地图]
      Views --> Stores
      Views --> API
      Views --> Charts
    end
    API -->|/api · JWT| Security[Spring Security JWT Filter]
    Security --> Controller
    subgraph Backend["Spring Boot 后端"]
      Controller[Controller 层]
      Service[Service 层 · 业务规则与事务]
      Mapper[Mapper 接口]
      XML[MyBatis XML]
      Controller --> Service --> Mapper --> XML
      Service --> Util[ForecastService / RecommendationService<br/>AssistantService / CalendarService]
    end
    XML --> MySQL[(MySQL 8 · holiday_parking)]
```

### 2.1 后端包职责

| 包 | 职责 |
|---|---|
| `controller` | 9 个控制器：`CalendarController`、`DestinationController`、`ParkingLotController`、`RecommendationController`、`AssistantController`、`AuthController`、`FavoriteController`、`ReportController`、`AdminController`。完成路径映射、Bean Validation、从认证主体取用户并调用 Service |
| `service` | `CalendarService`、`DestinationService`、`ForecastService`、`ParkingLotService`、`RecommendationService`、`AssistantService`、`AuthService`、`FavoriteService`、`ReportService`、`AdminService` |
| `mapper` + `resources/mapper/*.xml` | 7 个 Mapper 接口及对应 XML：用户、目的地、停车场、日历、占用率模式、收藏、上报。使用参数化 SQL，无字符串拼接用户输入 |
| `entity` | `User`、`Destination`、`ParkingLot`、`HolidayCalendar`、`OccupancyPattern`、`Favorite`、`ParkingReport` 七个持久化实体 |
| `dto` | 请求对象、响应 VO、分页对象。响应不暴露 `passwordHash` |
| `security` | JWT 生成与解析、`OncePerRequestFilter` 认证过滤器、认证主体 `AuthUser` |
| `config` | `SecurityConfig`、JWT/CORS 属性、统一时间配置 |
| `common` | `ApiResponse<T>`、`PageResult<T>`、`BusinessException`、全局异常处理；业务/校验错误转换为统一错误 JSON |
| `util` | 日期类型与营业时间等纯工具逻辑，可独立单测 |

一次受保护请求的主链路为：`JWT 过滤器解析 Bearer Token → SecurityContext → Controller → Service（事务/归属校验）→ Mapper → MySQL → DTO → ApiResponse`。

### 2.2 安全设计

- 密码使用 BCrypt 单向哈希保存，种子账号同样是 BCrypt 哈希；任何接口不返回密码哈希。
- 登录或注册成功签发 HMAC-SHA JWT；Axios 请求拦截器附加 `Authorization: Bearer <token>`，认证失效时清理会话并引导重新登录。
- 公开接口：`POST /api/auth/login`、`POST /api/auth/register`、`GET /api/calendar/**`、`GET /api/destinations/**`、`GET /api/lots/**`、`POST /api/recommendations`、`POST /api/assistant/interpret`。
- `/api/auth/me`、`/api/favorites/**`、`/api/reports/**` 必须登录；`/api/admin/**` 必须是 `ADMIN`。
- 收藏与“我的上报”均以认证用户的 id 为作用域，不接受前端传入其他用户 id；审核状态只允许 `APPROVED`/`REJECTED`。
- 前端路由守卫负责页面体验与管理员入口保护；真正的权限由后端 Security 与 Service 校验决定，绕过前端无法取得管理员接口数据。
- 管理员审核通过在一个 `@Transactional` 操作中检查上报仍为待审核、更新状态与审核信息并同步余位，防止重复处理。

## 3. 数据模型

共 7 张表，详细 DDL 见 [建表脚本](../database/01_schema.sql)，关系图见 [README](../README.md#6-数据库设计)。

- `parking_lot` 存当前登记余位与实时数据，是所有查询、预测残差和上报的目标。
- `occupancy_pattern` 每个车场有 3 种日期类型 × 24 小时共 72 条演示样本，`(lot_id, day_type, hour_slot)` 唯一；类型 `1=节假日、2=周末、3=工作日`。
- `holiday_calendar` 只显式登记法定节假日与调休安排；未登记日期根据星期推导，避免手工维护每个普通周末。
- `favorite` 以用户+车场唯一键防重复收藏。
- `parking_report` 同时保存上报值、备注、状态与审核轨迹；审核人删除时置空，不连带删除上报。
- 外键对收藏、样本与上报使用级联删除，因此删除临时/下线车场不会留下孤儿数据；管理员新增车场在 Service 事务内自动补齐默认预测样本。

初始化脚本结构：`database/01_schema.sql`（可重复执行会重建表）+ `database/02_seed_data.sql`（BCrypt 用户、目的地、车场、日历、模式、示例收藏/上报）→ `database/init.sql`（合并版本）。种子脚本由 `database/tools/generate_seed.py` 生成，全部为课程演示口径。

## 4. 日历、预测、推荐与助手

### 4.1 日类型判定

`DayTypes` 与 `CalendarService` 配合：

1. 若指定日期在 `holiday_calendar` 有显式记录，则采用记录类型：`HOLIDAY`、`ADJUSTED_WORKDAY`、`WEEKEND` 或 `WORKDAY`。
2. 否则按日期推导：周六/周日为 `WEEKEND`，周一至周五为 `WORKDAY`。
3. 预测时映射为数值类型：法定节假日 → 1，周末 → 2，工作日/调休上班 → 3。因此“周日但要上班”的调休日使用工作日曲线。

初始数据覆盖 2026–2027 年的法定放假与调休上班日共 73 条；管理员可以新增、覆盖或删除记录。日历只用于客流模式与出行展示，不构成官方放假通知。

### 4.2 余位预测

实现位于 `backend/src/main/java/com/gusu/parking/service/ForecastService.java`。

- **当前小时、当天**：直接返回当前登记的真实余位与占用率，置信度 1.0，不用预测值冒充实时值。
- **其他小时/日期**：读取当前时刻与目标时刻各自的模式样本。`actualRate = 1 - freeSpaces / totalSpaces`。
  - 实时偏移：`residual = clamp((actualRate - currentBase) × 0.5, -0.15, +0.15)`。
  - 预测占用率：`predictedRate = clamp(targetBase + residual, 0.03, 0.98)`。
  - 预计余位：`round(totalSpaces × (1 - predictedRate))`，并夹在 `[0, totalSpaces]`。
- **缺少样本**：使用内置双峰一般曲线（午后与傍晚峰值，不同日类型幅度不同）；此类目标样本缺失时置信度上限 0.68。
- **参考区间**：以 `1.28 × sqrt(N × p × (1-p)) + 2` 作为余位波动边界，限制在 `[0, N]`，前端渲染为置信带。它表示统计估算的波动范围，不是保证值。
- **置信度**：随样本天数（封顶 30 天）增大而提高，随预测距离（封顶 14 天）增大而降低；无目标样本时有上限。
- **开放时间**：`OpeningHours` 解析 `HH:mm-HH:mm`（支持 `24:00`），判断目标小时是否营业；格式化与边界有 20 项单测。

接口按 24 小时返回 `hourlyForecasts[]`，详情页以 ECharts 绘制预计余位、上下区间、目标时刻标记和宽裕时段按钮。实现在线推断为纯 Java 计算，可重复、可解释，不含“训练好的 AI 模型”之类虚假表述。

### 4.3 多因子停车推荐

实现位于 `backend/src/main/java/com/gusu/parking/service/RecommendationService.java`，入口 `POST /api/recommendations`。

**候选过滤**：仅开放车场；目的地步行距离不超过上限；按需配备充电桩/无障碍车位；目标时刻预测余位不低于最少空位；目标小时营业。目的地、日期、小时、停留时长、偏好等均有默认值并校验。

**评分**（各项先换算为 0–100 分，再按偏好加权）：

- 距离分：`100 × clamp(1 - 步行距离 / 步行上限, 0, 1)`，离目的地越近越高。
- 余位分：`100 × (1 - 预测占用率)`。
- 价格分：`100 × clamp(1 - 预计停车费 / 30.0, 0, 1)`；预计费用按停留时长与小时价计算，并应用日封顶（封顶为 0 表示不封顶）。
- 匹配分：`距离分 × 距离权重 + 余位分 × 余位权重 + 价格分 × 价格权重`。

| 偏好 | 展示名 | 距离 | 空位 | 价格 |
|---|---|---|---|---|
| `BALANCED` | 均衡推荐 | 45% | 30% | 25% |
| `DISTANCE` | 少走路优先 | 60% | 20% | 20% |
| `AVAILABILITY` | 空位充足优先 | 25% | 55% | 20% |
| `PRICE` | 价格实惠优先 | 25% | 20% | 55% |

结果按匹配分降序、同分按距离升序，返回 `evaluatedCount`（评估车场数）、`candidateCount`（符合条件数）、`recommendations[]` 及摘要。每条包含：车场信息、`distanceMeters`、`walkingMinutes`、预计停车费及是否封顶、预测余位/区间/置信度、三项原始分、总分和逐条理由。距离由经纬度按直线/估算公式换算为步行参考，并非地图导航路径。

### 4.4 规则式自然语言助手

`AssistantService` 位于后端，`POST /api/assistant/interpret` 接收不超过 200 字的文本，返回 `AssistantResponse { understood, reply, criteria, recommendation }`。它不调用任何外部模型或生成式 API。

规则包括：

- **目的地**：按名称、别名、常见关键词与 Holidays/景点词识别数据库中的 26 个目的地；未识别时 `understood=false`，回复会请求补充，不猜车场。
- **日期**：今天、明天、后天、周末、下周几、具体月日、元旦/春节/清明/劳动节/端午/中秋/国庆等词，结合当前日期与节假日表解析；未说明日期使用默认并明确标注假设。
- **时刻**：`HH:mm`、`下午两点`、`上午十点半`、中午/晚上等表达，返回归一化小时；过点/默认无明确时刻时使用默认小时并在假设中列出。
- **停留时长**：如“停 3 小时”“玩四个小时”，未说明则默认 4 小时，用于费用估算。
- **偏好**：实惠/便宜 → `PRICE`，少走路/近一点 → `DISTANCE`，空位多/宽裕 → `AVAILABILITY`，否则 `BALANCED`。
- **硬条件**：充电桩、无障碍车位、`不超过 N 米`步行上限等。
- **不支持或未识别的需求**：进入 `unsupportedNeeds` 或提示，不假装理解。

响应的 `criteria` 把结构化条件、中文标签与假设回传给前端，助手气泡逐项展示“我理解到的条件”，再显示与智慧找位相同结构、相同算法的推荐卡片，可用“在智慧找位中查看与调整条件”跳转。后续快捷追问仍然走同一解析与推荐接口。它属于透明的自然语言规则解析与对话式 UI，不宣称通用人工智能。

## 5. 前端设计

### 5.1 技术与状态

- Vue 3 Composition API + `<script setup>`；Vite 构建并按路由懒加载页面；Pinia 中 `auth` 管理登录用户、token、会话恢复与失效事件，`favorites` 管理收藏列表与乐观交互。
- `api/http.js` 封装 Axios baseURL `/api`、超时、请求 token 注入、统一 `{code,message,data}` 解包与错误消息；`api/index.js` 集中导出全部接口，页面不散写 URL。
- Vue Router 使用 history 模式：`meta.requiresAuth` 引导登录并保留安全内部 redirect；`meta.requiresAdmin` 限制后台入口；管理员登录后默认进入 `/admin`，普通用户进入个人中心。
- 组件复用：`BrandMark`（品牌印章/停车图标）、`SiteHeader`、`SiteFooter`、`PageIntro`、`LotCard`、`ForecastChart`、`MapChart`。样式集中在 `main.css` 与 `admin.css` 的设计变量、公共组件和页面局部样式。
- `utils/format.js` 统一日期、时段、人民币、距离、百分比、日类型、状态文案。图表销毁/重绘随组件卸载和窗口变化处理，地图数据来自本地 `suzhou-districts.json` 并在真实 SVG/Canvas 上渲染。

### 5.2 公共端与用户端页面状态

| 页面 | 关键交互与数据 |
|---|---|
| 首页 `/` | 以真实查询表单为入口并行加载目的地、开放车场、日历与预测详情；显示正常开放车场/区县/总泊位/实时空余四项统计；预测面板可切换车场并展示 24 小时曲线、区间和当前/预计最低/最高余位；右侧为下一休息日与实际助手快捷入口，下方为余位相对充裕的 5 行车场清单；无数据时显示空态而不是假曲线 |
| 智慧找位 `/finder` | 左侧条件表单（目的地、日期、时刻、时长、四种偏好单选、步程滑杆、充电/无障碍/最少余位），右侧显示评估/候选数量、首个推荐和其余候选；`POST /api/plans/parking` 的保障面板排在候选前，显示首选与备选路线卡、匹配条件、预测下限/保护等级、错峰整点、文字理由和行动清单；提交推荐时并行刷新保障方案 |
| 停车地图 `/map` | 苏州区县轮廓为底图，车场坐标映射为点，按余位状态着色/大小；支持区县、状态（充足/适中/紧张等）、设施过滤，点击点位查看车场摘要并进入详情 |
| 节假日日历 `/calendar` | 月份切换、今日标记、法定节假日/调休/普通日期区别着色、选中日详情、近期长假/周末提示、假期对预测的意义说明 |
| 出行助手 `/assistant` | 欢迎区、建议问题卡、聊天气泡、用户输入/Enter 发送/Shift+Enter 换行、字数计数、规则解析加载态、自动滚动到最新回复、条件/假设/推荐/后续建议；清空对话；明确说明规则边界 |
| 停车场详情 `/lots/:id` | 深玫瑰页头显示名称、地址、状态、设施；实时余位大字与占用进度；价格/开放时间/运营方；24 小时预测图、区间、宽裕时段按钮、选中时刻说明；周边目的地步行参考；地图定位；登录收藏；登录用户上报表单；管理员已采纳的社区消息 |
| 登录/注册 `/login` `/register` | 玫瑰粉品牌插画侧栏 + 浅色表单；登录/注册切换保留 redirect；前端校验 + 后端错误提示；演示账号一键填入；成功后写入 Pinia/本地存储并跳转 |
| 个人中心 `/account` | 登录后加载 `/api/auth/me`、收藏、我的上报分页（5 条/页）；支持从收藏卡取消收藏、查看详情；显示审核状态、管理员说明、审核时间；退出按钮清会话与收藏并回首页 |

### 5.3 管理端页面状态

`AdminLayout` 为深玫瑰侧栏 + 浅粉白工作区：品牌“姑苏停 · 管理台”、运营工作区导航、待办数量角标、顶部当前管理员、日期、返回前台、个人中心、退出登录；移动端折叠/换行布局。

| 页面 | 关键交互与数据 |
|---|---|
| 运营总览 `/admin` | `getAdminOverview` 返回车场数、开放数、总泊位/余位、用户、收藏、上报统计；空置率/健康度图形；待审核上报列表与审核跳转；即将到来假期；刷新按钮与轻提示 |
| 余位审核 `/admin/reports` | 状态 Tab/筛选、车场关键字、分页；对照车主上报与当前余位；审核弹窗选择通过/驳回并填写说明，校验通过后调用 `reviewReport`；成功刷新统计/公开数据 |
| 停车场管理 `/admin/lots` | 关键字、区县、状态搜索；每页 8 条；新增/编辑共用同一表单弹窗（编号、名称、区县、地址、经纬度、总泊位、当前余位、小时价、封顶价、开放时段、设施、运营方、提示、状态），提交后提示并刷新；删除有确认框并说明级联影响 |
| 节假日配置 `/admin/holidays` | 日期范围、类型下拉、节日名称/说明搜索；每条日期、类型标签、名称、说明、更新时间；新增/编辑弹窗（日期、日类型、节日名称、说明），按日期 UPSERT；删除确认；分页每页 10 条；类型统计与重置 |

### 5.4 可访问性与响应式

- 表单使用明确标签、占位提示与校验文案；可点击元素以真实 `button`、路由链接或 Element Plus 控件实现，图标按钮带 `aria-label`/title。
- 色彩对比以深玫瑰/深灰正文为主，辅以文字标签而非仅靠色块区分状态；成功提示保持绿色并带文字，重要提示有文本说明。2026-12-25 改版后可见文字计算字号不小于 12px。
- 在 1440×1000 桌面宽度逐页实测无横向溢出；CSS 对平板/窄屏提供网格降列、侧栏折叠与表单纵向布局。移动端仍建议在真实设备上进一步走查触摸热区与长表格。

## 6. 页面截图索引

全部截图由本机 Edge 打开真实前端、连接运行中的后端后采集，数据库已重置为初始种子状态。

| 文件 | 页面 |
|---|---|
| `docs/screenshots/home.jpg` | 首页 |
| `docs/screenshots/finder.jpg` | 智慧找位初始状态（默认目的地与条件） |
| `docs/screenshots/map.jpg` | 停车地图 |
| `docs/screenshots/calendar.jpg` | 节假日日历 |
| `docs/screenshots/assistant.jpg` | 出行助手初始状态 |
| `docs/screenshots/assistant-reply.jpg` | 规则助手解析“园林漫游”示例后的条件、假设与推荐 |
| `docs/screenshots/lot-detail-holiday.jpg` | 拙政园停车场元旦 10:00 的实时信息、预测与详情 |
| `docs/screenshots/login.jpg` / `register.jpg` | 登录 / 注册 |
| `docs/screenshots/account.jpg` | 演示车主“小苏”的个人中心（初始数据） |
| `docs/screenshots/admin-overview.jpg` | 管理总览 |
| `docs/screenshots/admin-reports.jpg` | 余位审核（待审核筛选） |
| `docs/screenshots/admin-lots.jpg` | 停车场管理 |
| `docs/screenshots/admin-holidays.jpg` | 节假日配置 |

## 7. 设计取舍与后续扩展

- **为什么用规则助手而不是接大模型**：课程项目需要本地可运行、离线也稳定、结果可核验；停车余位与费用是强事实字段，规则解析可直接调用推荐引擎，避免编造数据，也避免将第三方模型伪装成自研“AI 前端”。
- **为什么同时建 `parking_lot` 与 `destination`**：目的地是用户意图，车场是供给，两者多对多由距离动态关联，比固定外键更符合“一个车场服务多个景点”的现实。
- **为什么余位预测不直接给一个点值**：任何预测都有不确定性，区间与置信度帮助用户理解估算质量，当前小时直接展示实时值则避免误导。
- **可扩展**：接入地图路径 API 替换直线估算；用真实历史数据训练时序模型并由离线评估替换当前统计基线；增加短信/微信通知与审核审计；用 Docker Compose 封装 MySQL/后端/前端一键启动。
