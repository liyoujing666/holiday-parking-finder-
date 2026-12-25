# REST API 参考

基础地址：`http://127.0.0.1:8080`。所有业务接口路径以 `/api` 开头，请求/响应均为 UTF-8 JSON。前端开发服务器通过 Vite 代理访问 `/api`，因此浏览器端只需使用同源相对路径。

## 1. 通用约定

### 1.1 返回结构

```json
{
  "code": 0,
  "message": "success",
  "data": {}
}
```

- 成功：HTTP 2xx，`code = 0`，业务数据放在 `data`；删除等无返回内容的操作 `data` 为 `null`。
- 失败：HTTP 400（参数/业务规则）、401（未登录或令牌无效）、403（权限不足）、404（资源不存在）、409（状态/唯一性冲突）等；响应仍为统一结构，`code` 非 0，`message` 为可展示的中文原因，`data` 为空。
- 分页对象 `PageResult<T>`：`{ "records": [...], "total": 37, "page": 1, "size": 8 }`。`page` 从 1 开始；业务层会规范分页参数并限制单页上限。
- 日期：路径/查询/请求体使用 `yyyy-MM-dd`；日期时间响应通常为 `yyyy-MM-dd HH:mm:ss`（`generatedAt` 等为 ISO 本地时间字符串），时区为 Asia/Shanghai。

### 1.2 鉴权

登录或注册返回 `token`，后续在请求头携带：

```http
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
```

标记说明：**公开** = 无需令牌；**登录** = 任意已认证用户；**ADMIN** = 角色为 ADMIN 的已认证用户。

**跨域与局域网联调：** 默认精确允许 `APP_CORS_ORIGINS`（localhost/127.0.0.1:5173）；同时允许 localhost/127.0.0.1 与 RFC1918 私网（10/8、172.16–172.31/12、192.168/16）来源，可用 `APP_CORS_ORIGIN_PATTERNS` 覆盖。Vite 开发/预览代理转发 `/api` 时移除 `Origin`，因此通过 `http://<本机局域网IP>:5173` 访问时推荐 API 仍视为同源请求。生产环境应显式收紧允许的来源。

### 1.3 快速调用示例

```powershell
# 登录
$login = Invoke-RestMethod -Method Post -Uri http://127.0.0.1:8080/api/auth/login `
  -ContentType 'application/json' -Body '{"username":"demo","password":"Demo@123"}'
$token = $login.data.token

# 我的收藏
Invoke-RestMethod -Uri http://127.0.0.1:8080/api/favorites `
  -Headers @{ Authorization = "Bearer $token" }

# 推荐示例
$body = @{
  destinationId = 1; date = '2026-12-26'; hour = 14; durationHours = 4
  preference = 'BALANCED'; maxWalkMeters = 3000
  requireCharging = $false; requireAccessible = $false; minFreeSpaces = 1; limit = 5
} | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri http://127.0.0.1:8080/api/recommendations `
  -ContentType 'application/json' -Body $body
```

## 2. 公开查询接口

| 方法 | 路径 | 权限 | 参数 | 返回 `data` |
|---|---|---|---|---|
| GET | `/api/destinations` | 公开 | 可选 `keyword`：名称/地址/别名等关键字 | `Destination[]`：`id,name,district,address,longitude,latitude,category,aliases,description,sortOrder,createdAt` |
| GET | `/api/lots` | 公开 | 无 | 当前开放（`OPEN`）的 `ParkingLot[]`；未开放的由管理员后台管理接口查询。前端在客户端做进一步筛选 |
| GET | `/api/lots/{id}` | 公开 | 路径 `id`；可选 `date=yyyy-MM-dd`，默认当天 | `LotDetailVO`，含车场、日历类型与 24 小时预测，见下 |
| GET | `/api/calendar?year=2026&month=12` | 公开 | 可选 `year`、`month`，缺省为当前年月；非法月份报 400 | `CalendarMonthVO`：`year,month,monthLabel,today,yearOptions?` 与 `days[]`；每日含 `date,dayOfMonth,weekdayLabel,dayType,dayTypeLabel,holidayName,description,isToday` |
| GET | `/api/calendar/next-holiday?from=2026-12-20` | 公开 | 可选 `from=yyyy-MM-dd`，默认今天 | `HolidayInfoVO`：下一段法定假期的名称、起止日期、天数、距离天数、说明等；无后续假期时为对应空/提示结果 |

### 2.1 停车场详情结构

`GET /api/lots/1?date=2027-01-01` 的 `data`：

```json
{
  "lot": {
    "id": 1, "code": "SZ-GS-001", "name": "拙政园停车场",
    "district": "姑苏区", "address": "东北街178号东侧",
    "longitude": 120.6292, "latitude": 31.3241,
    "totalSpaces": 120, "freeSpaces": 18,
    "pricePerHour": 8.00, "dailyCap": 60.00,
    "openHours": "07:00-22:00",
    "hasCharging": false, "hasAccessible": true, "hasGuard": true,
    "operator": "拙政园片区停车服务点（演示）", "status": "OPEN",
    "dataSource": "项目初始化演示数据", "notice": "…"
  },
  "date": "2027-01-01", "weekdayLabel": "周五",
  "dayType": "HOLIDAY", "dayTypeLabel": "法定节假日",
  "holidayName": "元旦", "description": "…",
  "hourlyForecasts": [
    {
      "hour": 0, "label": "00:00", "predictedFreeSpaces": 96,
      "occupancyRate": 0.20, "freeRangeLow": 85, "freeRangeHigh": 107,
      "confidence": 0.9, "open": false
    }
  ],
  "nearbyDestinations": [
    { "destination": "拙政园", "distanceMeters": 280, "walkingMinutes": 4 }
  ],
  "recentReports": [
    { "id": 3, "reportedFree": 20, "remark": "…", "nickname": "小苏", "createdAt": "2026-12-18 10:30:00" }
  ]
}
```

说明：上例数值为字段结构示意，实际以当前数据库与预测算法为准；`hourlyForecasts` 固定 24 项（小时 0–23）。`recentReports` 仅包含审核通过的上报。`dayType` 为 `HOLIDAY / WEEKEND / WORKDAY / ADJUSTED_WORKDAY`，预测内部按三套占用率曲线处理。

## 3. 推荐与助手

### 3.1 可解释推荐 `POST /api/recommendations`

权限：公开。请求体（`RecommendationRequest`）：

| 字段 | 类型 | 必填/默认 | 校验与含义 |
|---|---|---|---|
| `destinationId` | number | 必填 | 必须是存在的目的地 |
| `date` | string | 可选，默认今天 | `yyyy-MM-dd`；用于日类型与假期提示 |
| `hour` | number | 可选，默认 10 | 到达小时 0–23 |
| `durationHours` | number | 可选，默认 3 | 预计停留 1–24 小时，用于费用估算 |
| `preference` | string | 可选，默认 `BALANCED` | `BALANCED / DISTANCE / AVAILABILITY / PRICE` |
| `maxWalkMeters` | number | 可选，默认 1500 | 300–10000 米 |
| `requireCharging` | boolean | 可选，默认 false | 仅保留有充电车位 |
| `requireAccessible` | boolean | 可选，默认 false | 仅保留有无障碍车位 |
| `minFreeSpaces` | number | 可选，默认 1 | 0–5000；目标时刻预计余位下限 |
| `limit` | number | 可选，默认 5 | 返回推荐上限 1–10 |

成功返回 `RecommendationResponse`：

```json
{
  "destination": { "id": 1, "name": "拙政园" },
  "date": "2026-12-26", "weekdayLabel": "周六",
  "dayType": "WEEKEND", "dayTypeLabel": "周末休息日",
  "holidayName": "", "description": "…", "hour": 14, "hourLabel": "14:00",
  "durationHours": 4, "generatedAt": "2026-12-20T10:30:00",
  "preference": "BALANCED", "preferenceLabel": "均衡推荐",
  "preferenceDescription": "距离 45% · 空位 30% · 价格 25%",
  "maxWalkMeters": 1500, "requireCharging": false, "requireAccessible": false,
  "minFreeSpaces": 1, "priceWeight": 0.25, "availabilityWeight": 0.30, "distanceWeight": 0.45,
  "evaluatedCount": 12, "candidateCount": 3,
  "recommendations": [
    {
      "lot": { "id": 12, "name": "…" },
      "distanceMeters": 999, "walkingMinutes": 13,
      "estimatedParkingFee": 16.00, "capApplied": false,
      "forecast": { "hour": 14, "predictedFreeSpaces": 100, "occupancyRate": 0.6, "freeRangeLow": 80, "freeRangeHigh": 120, "confidence": 0.9 },
      "distanceScore": 20.0, "availabilityScore": 40.0, "priceScore": 46.7,
      "matchScore": 43.5, "reasons": ["距拙政园约 999 米…", "预计 14:00 有…", "…"]
    }
  ],
  "summary": "…"
}
```

`evaluatedCount` 为评估的开放车场总数；`candidateCount` 为过滤后符合数量；`recommendations` 最多 `limit` 条并按匹配分降序。得分、费用以实际响应字段为准。

### 3.2 节假日停车保障方案 `POST /api/plans/parking`

权限：公开。请求体与 `/api/recommendations` 的 `RecommendationRequest` 相同（`destinationId`、`date`、`hour`、`durationHours`、`preference`、`maxWalkMeters`、`requireCharging`、`requireAccessible`、`minFreeSpaces`）；其中 `limit` 只影响推荐展示上限，保障方案内部会获取足够候选，不改变原推荐接口行为。成功返回 `data` 为 `ParkingPlanVO`：

| 字段 | 类型 | 含义 |
|---|---|---|
| `primary` / `backup` | object / null | 首选和不同车场的第二选择，结构与推荐列表项一致；无合适车场时为 null |
| `alternatives` | array | 最多 3 个首选车场的错峰整点：`hour`、`hourLabel`、`direction`（提前/延后 N 小时）、`primaryFreeSpaces`、`primaryFreeRangeLow`、`confidence`、`gainSpaces`、`hint`；只保留较所选整点增加空位的候选 |
| `bufferSpaces` | number | 首选预测区间下限 `primary.forecast.freeRangeLow`；无首选时为 0 |
| `protectionLabel` | string | `双点保障`（有不同备选）、`重点准备`（只有首选）或 `暂无方案`（无候选） |
| `headline` / `summary` / `actions` | string / string / string[] | 方案标题、带数值的说明与可执行行动清单；均来自同一推荐、预测响应 |
| 其余 | — | `destination`、`date`、`weekdayLabel`、`dayType`、`dayTypeLabel`、`holidayName`、`hour`、`hourLabel`、`durationHours`、`preference`、`preferenceLabel`、`evaluatedCount`、`candidateCount`、`generatedAt` |

`alternatives` 按 `gainSpaces` 降序、同时段距离再按小时排序；当日只考虑不早于 `generatedAt` 小时的整点。请求合法性错误沿用统一异常响应：非法 `hour` 等返回 400，目的地不存在返回 404。

### 3.3 规则助手 `POST /api/assistant/interpret`

权限：公开。请求体：

```json
{ "message": "周六下午两点去拙政园，想找有充电桩、步行不超过500米的车位，最好便宜一点。" }
```

`message` 必填、最大 200 字符（前端输入框限制 300 并展示计数，后端最终以 200 校验为准）。响应 `AssistantResponse`：

```json
{
  "understood": true,
  "reply": "已理解：…",
  "criteria": {
    "originalText": "…", "destination": "拙政园", "date": "2026-12-26",
    "dateLabel": "12月26日（周六，2026-12-26）", "dateAssumed": false,
    "hour": 14, "hourLabel": "14:00", "hourAssumed": false,
    "durationHours": 4, "durationAssumed": true,
    "preference": "PRICE", "preferenceLabel": "价格实惠优先",
    "maxWalkMeters": 500, "requireCharging": true, "requireAccessible": false,
    "recognizedNeeds": ["…"], "unsupportedNeeds": [],
    "assumptions": ["未说明停留时长，先按 4 小时估算停车费"],
    "interpretation": "…"
  },
  "recommendation": { "…": "与 /api/recommendations 相同结构的推荐结果；未能解析目的地时为 null" }
}
```

无法理解目的地时 `understood=false`、`recommendation=null`，`reply` 提示如何补充；不会调用生成式模型或编造车场。

## 4. 认证与个人信息

| 方法 | 路径 | 权限 | 请求体 | 返回 `data` |
|---|---|---|---|---|
| POST | `/api/auth/register` | 公开 | `{username,nickname,password}`；用户名 `^[A-Za-z0-9_]{4,20}$`，昵称 ≤32，密码 6–32 位且同时含字母和数字 | `{token,user}`；自动登录，默认 USER 角色 |
| POST | `/api/auth/login` | 公开 | `{username,password}` | `{token,user}`；停用用户不可登录 |
| GET | `/api/auth/me` | 登录 | 无 | `UserVO`：`id,username,nickname,phone,role,createdAt`，不含密码哈希 |
| GET | `/api/favorites` | 登录 | 无 | 当前用户收藏的 `FavoriteVO[]`，含车场信息与收藏时间 |
| POST | `/api/favorites/{lotId}` | 登录 | 无 | 新增收藏 `FavoriteVO`；重复收藏按业务规则拒绝或幂等处理 |
| DELETE | `/api/favorites/{lotId}` | 登录 | 无 | 取消本人收藏；不存在/不属于本人返回业务错误 |

## 5. 车主余位上报

| 方法 | 路径 | 权限 | 请求/查询 | 返回 `data` |
|---|---|---|---|---|
| POST | `/api/reports` | 登录 | `{lotId:number, reportedFree:number, remark?:string}`；`reportedFree` 0–20000，`remark` ≤200 | 新建上报的数值 id（`Long`，不是对象）；初始状态 `PENDING` |
| GET | `/api/reports/mine?page=1&size=5` | 登录 | 可选页码/每页数 | `PageResult<ReportVO>`：`id,lotId,lotName,lotDistrict,reportedFree,remark,status,reviewNote,createdAt,reviewedAt`；只返回当前用户 |

状态：`PENDING` 待审核、`APPROVED` 已采纳、`REJECTED` 未采纳。只有管理员批准才会更新公开车场余位；审核前不影响实时值。

## 6. 管理后台接口（全部需要 ADMIN）

所有路径前缀 `/api/admin`，请求头必须携带管理员 JWT。普通用户访问返回 403，未认证返回 401。

### 6.1 统计与上报审核

| 方法 | 路径 | 参数/请求体 | 返回/作用 |
|---|---|---|---|
| GET | `/overview` | 无 | `AdminOverviewVO`：`destinationCount,lotCount,openLotCount,userCount,totalSpaces,totalFreeSpaces,pendingReportCount,approvedReportCount,favoriteCount,pendingReports[],upcomingHolidays[]` |
| GET | `/reports?status=PENDING&page=1&size=10` | 可选 `status`（PENDING/APPROVED/REJECTED）、`page`、`size` | `PageResult<AdminReportVO>`，包含上报、车场当前余位与上报人信息等，用于对照审核 |
| POST | `/reports/{id}/review` | `{status:"APPROVED"|"REJECTED", reviewNote?:string≤200}` | `null`；仅可审核 PENDING 记录；APPROVED 在同一事务内将车场 `freeSpaces` 更新为 `reportedFree`，记录审核人、时间、说明；REJECTED 不改余位 |

### 6.2 停车场管理

| 方法 | 路径 | 参数/请求体 | 返回/作用 |
|---|---|---|---|
| GET | `/lots?keyword=&district=&status=&page=1&size=8` | 均可选；关键字匹配名称/编号/地址，可过滤区县、运营状态 | `PageResult<ParkingLot>`，包含开放、维护、关闭的全部状态 |
| GET | `/lots/{id}` | 路径 id | `ParkingLot`，用于编辑回显（不存在 404） |
| POST | `/lots` | `AdminLotRequest`，见下 | 新建 `ParkingLot`；车场编号唯一；同时自动生成 72 条默认占用率样本 |
| PUT | `/lots/{id}` | `AdminLotRequest` | 更新后的 `ParkingLot`；同样校验编号冲突、余位≤总泊位、价格、开放时段、状态等 |
| DELETE | `/lots/{id}` | 路径 id | `null`；删除车场，外键级联清理其占用率样本、收藏与上报 |

`AdminLotRequest` 字段：

| 字段 | 校验/说明 |
|---|---|
| `code` | 必填，2–30 位字母、数字、下划线或短横线；唯一 |
| `name` / `district` / `address` | 必填；分别 ≤80 / ≤32 / ≤160 字符 |
| `longitude` / `latitude` | 必填；经度 73–136、纬度 3–54 |
| `totalSpaces` | 必填，1–20000 |
| `freeSpaces` | 必填，0–20000 且不能超过总泊位（后端业务校验） |
| `pricePerHour` / `dailyCap` | 必填，0–999.99；`dailyCap=0` 表示不封顶 |
| `openHours` | 必填，如 `07:00-22:00`，支持跨到 `24:00`；格式与起止先后校验 |
| `hasCharging` / `hasAccessible` / `hasGuard` | 可选布尔，缺省 false |
| `operator` / `dataSource` / `notice` | 可选，分别 ≤80 / ≤120 / ≤240 |
| `status` | 可选 `OPEN / MAINTENANCE / CLOSED`，默认 OPEN |

### 6.3 节假日配置

| 方法 | 路径 | 参数/请求体 | 返回/作用 |
|---|---|---|---|
| GET | `/holidays?from=2026-01-01&to=2027-12-31` | 均可选；`from` 不能晚于 `to` | `HolidayCalendar[]`（`id,calendarDate,holidayName,dayType,description,createdAt,updatedAt`）；缺省为全部显式登记记录 |
| POST | `/holidays` | `HolidayUpsertRequest`，见下 | 按 `date` UPSERT 后的 `HolidayCalendar`；已存在则更新，不重复插入 |
| DELETE | `/holidays/{date}` | 路径日期 `yyyy-MM-dd` | `null`；删除显式记录后该日期回退到星期推导；不存在返回 404 |

`HolidayUpsertRequest`：

- `date`：必填 `yyyy-MM-dd`。
- `dayType`：必填 `HOLIDAY / WEEKEND / WORKDAY / ADJUSTED_WORKDAY`；`HOLIDAY`（或调整上班日展示需要）时节日名称必填，后端会校验法定节假日名称；其他说明长度限制：`holidayName` ≤40、`description` ≤100（以前端表单校验为准）。
- `holidayName`、`description`：可选的展示与说明字段。

## 7. 错误场景速查

| 场景 | HTTP/业务结果 |
|---|---|
| 参数缺失、月份 13、非法偏好/日期类型、余位超总泊位、重复编号 | 400，统一错误 `message` |
| 未携带/伪造/过期 JWT 访问受保护接口 | 401 |
| 普通用户访问 `/api/admin/**` | 403 |
| 不存在或已删除的资源（详情、审核、删除） | 404 |
| 重复审核已处理上报、重复用户名/收藏等冲突 | 409 或对应业务错误码，前端显示提示 |

完整可执行断言见 [接口冒烟脚本](../scripts/api-smoke.mjs)。该脚本需要后端运行在默认 8080 端口并基于干净种子数据执行。
