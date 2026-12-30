# Garage Bird Backend V7 开发规范

Java 17 · Spring Boot 3.4.1 · JPA · PostgreSQL · Flyway。V7 是业务契约版本，HTTP 前缀沿用 `/api/v1`。仅面向全新开发库。

> **报价版本与快照**　V7 共 18 张表、42 个接口。新增 `quote_revision`，每次正式发布只写一份不可变快照。十张业务表继续以 `deleted_at` 独立管理删除。旧实现缺陷与回归用例见 [Request / Quote CRUD 审查](GarageBirdBackend-Request-Quote-CRUD-Review.md)。

## 1. 变更与统计

| 项目 | V6 重构前工作区 | V7 |
|---|---:|---:|
| HTTP 方法与路径组合 | 44 | 42 |
| 顶层 DTO | 22 | 24 |
| 嵌套 record | 7 | 16 |
| DTO 合计 | 29 | 40 |
| Java enum 类型 | 23 | 20 |
| Controller | 9 | 8 |
| 业务 Service | 4 | 4 |
| 数据表（含字典与审计） | 14 | 18 |

V7 接口与 DTO 按下文的目标接口清单和字段字典统计，枚举按 enums 包的类型统计。V6 标题写作 32 个顶层 DTO 和 8 个子结构，与重构前源码不符。停业和车辆客户关联从独立 DTO 移入聚合，减少顶层类型，新增工单搜索与车辆字典结构。删除 RequestAction，保留能表达重发链接等非状态操作的 QuoteAction。

| 业务 | 接口变化 | 前端使用方式 |
|---|---|---|
| Garage | 6 → 3 | 设置页一次读写基本资料、营业时间和停业日期。可用性按日期查询 |
| Customer | 4 → 4 | 分页匹配，详情编辑，支持受限删除 |
| Vehicle | 7 → 5 | 车辆详情含客户关系，新增品牌车型字典查询，支持受限删除 |
| Garage Service | 4 → 4 | 目录列表已返回完整字段，直接编辑选中项，删除单项 GET，支持受限删除 |
| Request | 4 → 5 | 录入、分页、详情、备注与关闭，支持受限删除 |
| Quotation | 5 → 6 | 当前报价、增量编辑、发布与决定、按版本读取历史详情、受限删除 |
| Booking / Job | 7 → 9 | 资料与明细共用 PATCH，改期与阶段变更分别校验，支持受限删除 |
| Dashboard | 1 → 1 | 保留一次读取，合并到 GarageController |
| Portal | 6 → 5 | 接受和拒绝统一为一次决策操作 |
| Invoice / User | 0 → 0 | 延续 V6 范围，工单保存最终价，员工身份由 CurrentUser 提供 |

## 2. HTTP 契约

员工路径以 `/api/v1/garages/{garageId}` 开始，设置需要管理员，其余需要员工。软删除另须有当前车行的删除权限，权限不足返回 403。公开路径以 `/api/v1/public` 开始。各表按业务分组，列出完整路径、作用和使用场景。无请求体用 — 表示。分页从 0 开始，默认每页 20 条，允许 1 至 100。日期采用 ISO 本地日期，时间点采用 ISO Instant。400 表示参数错误，404 表示资源缺失或不属于该车行，409 表示业务或数据冲突。公开接口按来源地址每实例每分钟 60 次，超限 429。

**开发环境限制**　AccessAspect 当前放行，CurrentUser 固定为 test 且具管理员权限。业务查询按车行隔离，跨表使用租户复合外键。上线前必须补齐真实身份和车行授权校验。

员工请求来源 source 默认 APP，可指定 PHONE 或 WALK_IN。公开提交固定 WEBSITE。可用性必须给出 from 和 to，含两端最多 90 天。工单 date 与 from/to 互斥，stage 支持多值。公开报价决定必须传 accept=true 或 false。直接建单须带 Idempotency-Key 请求头，关联请求建单可省略。

### 2.1 客户

| 方法 | 路径 | 作用 | 使用场景 | Query | Request DTO | Response DTO | 成功码 |
|---|---|---|---|---|---|---|---|
| GET | `/api/v1/garages/{garageId}/customers` | 分页搜索客户，按删除状态筛选 | 默认只查有效客户。删除管理显式传 `deleted=true`。 | search, deleted, page, size | `—` | `PageDTO<CustomerDTO>` | 200 |
| GET | `/api/v1/garages/{garageId}/customers/{id}` | 读取单个客户的完整资料 | 读取联系方式、偏好和内部备注。关联车辆通过车辆列表的 `customerId` 查询，维修历史通过工单列表的 `customerId` 查询。 | — | `—` | `CustomerDTO` | 200 |
| PUT | `/api/v1/garages/{garageId}/customers/{id}` | 更新客户资料 | 仅编辑未删除的客户，不接受删除或恢复标记。 | — | `CustomerDTO` | `CustomerDTO` | 200 |

### 2.2 车行设置、可用性与看板

| 方法 | 路径 | 作用 | 使用场景 | Query | Request DTO | Response DTO | 成功码 |
|---|---|---|---|---|---|---|---|
| GET | `/api/v1/garages/{garageId}/dashboard` | 汇总待办请求、接车安排和维修进度 | 首页加载或刷新时，一次获取待报价、待确认预约、等客户答复、接受后待预约、今日/明日预约总量、截至今日未到店总数、今日待到店、逾期未到店、维修中和待取车计数。统计口径见 6.4。 | — | `—` | `DashboardDTO` | 200 |
| GET | `/api/v1/garages/{garageId}/settings` | 读取车行资料、营业时段和停业日期 | 管理员打开设置页时，加载每周分段营业时间和节假日安排。 | — | `—` | `GarageSettingsDTO` | 200 |
| PUT | `/api/v1/garages/{garageId}/settings` | 保存设置并校验现有预约 | 管理员调整容量或增加假期。提交停业列表时需包含要保留的记录，若影响已有预约则整次更新回滚。 | — | `GarageSettingsDTO` | `GarageSettingsDTO` | 200 |
| GET | `/api/v1/garages/{garageId}/availability` | 查询指定日期范围内的剩余容量和可选时段 | 员工代客预约或改期前，在日历中查看哪些日期和时段可选。 | from, to | `—` | `List<AvailabilityDTO>` | 200 |

### 2.3 服务目录

| 方法 | 路径 | 作用 | 使用场景 | Query | Request DTO | Response DTO | 成功码 |
|---|---|---|---|---|---|---|---|
| GET | `/api/v1/garages/{garageId}/services` | 按关键词、类别和启用状态查询完整服务目录 | 在价目表中筛选服务，直接用选中行的数据打开编辑页。 | search, category, active | `—` | `List<ServiceDTO>` | 200 |
| POST | `/api/v1/garages/{garageId}/services` | 新增车行自定义服务 | 车行推出新的保养套餐时，设置定价方式、税率和线上预约选项。 | — | `ServiceDTO` | `ServiceDTO` | 201 |
| PUT | `/api/v1/garages/{garageId}/services/{id}` | 更新服务的价格、展示和预约设置 | 调整工时费或暂停线上预约，保留历史报价和工单中的原有明细。 | — | `ServiceDTO` | `ServiceDTO` | 200 |

### 2.4 预约与工单

| 方法 | 路径 | 作用 | 使用场景 | Query | Request DTO | Response DTO | 成功码 |
|---|---|---|---|---|---|---|---|
| GET | `/api/v1/garages/{garageId}/jobs/board` | 单日排程看板，不分页 | JobBoardDTO 的 booked（BOOKED）、inProgress（IN_PROGRESS）、ready（READY）、collected（COLLECTED）均为 JobDTO 数组，保留原阶段，空列返回 []。dailyCounts 为时间轴中心前后各 10 天（含中心）四列合计，按日期映射到数量，缺省为 0。 | date 必填，timelineCenter 默认 date，均为 YYYY-MM-DD | `—` | `JobBoardDTO` | 200 |
| GET | `/api/v1/garages/{garageId}/jobs` | 分页查询工单，支持日期、阶段、客户和车辆筛选 | 跨日搜索工单，车辆档案按 `vehicleId` 查询维修历史。 | date, from, to, stage, customerId, vehicleId, search, page, size | `—` | `PageDTO<JobDTO>` | 200 |
| GET | `/api/v1/garages/{garageId}/jobs/{id}` | 读取工单快照、维修项目、金额和阶段记录 | 打开工单详情，核对维修进度、未定价项目和状态变更时间。 | — | `—` | `JobDTO` | 200 |
| GET | `/api/v1/garages/{garageId}/jobs/lookup` | 建单搜索 | 按姓名、电话或车牌查找可建单档案，仅返回当前车行的有效档案，含嵌套候选。匹配规则见 §5.2.3。 | type, q 均必填 | — | `JobLookupDTO` | 200 |
| POST | `/api/v1/garages/{garageId}/jobs` | 创建预约工单或到店工单 | 电话预约用 `BOOKING`，现场直接接车用 `WALK_IN`。从请求转单时带上请求 ID，已有接受报价时还需指定该报价 ID。先按 §5.2.3 确定客户并更新资料，再按 §5.2.1 处理 `linkVehicle` 和 `relationship`。 | — | `CreateJobDTO` | `JobDTO` | 201/200 |
| PATCH | `/api/v1/garages/{garageId}/jobs/{id}` | 修改工单资料或同步完整项目列表 | 一次更新里程、预计工时、备注及明细，返回含最新计价的完整工单。 | — | `JobDTO` | `JobDTO` | 200 |
| POST | `/api/v1/garages/{garageId}/jobs/{id}/reschedule` | 修改已预约工单的日期和时段 | 客户要求改期时，为 `BOOKED` 工单选择新时段，由服务端重新校验容量。 | — | `JobScheduleDTO` | `JobDTO` | 200 |
| POST | `/api/v1/garages/{garageId}/jobs/{id}/stage` | 变更工单阶段并记录操作 | 取消时填写原因，完工后转为待取车。 | — | `JobStageDTO` | `JobDTO` | 200 |

### 2.5 公开门户

| 方法 | 路径 | 作用 | 使用场景 | Query | Request DTO | Response DTO | 成功码 |
|---|---|---|---|---|---|---|---|
| GET | `/api/v1/public/garages/{publicGarage}` | 读取车行公开资料、营业时间和对外服务 | 客户打开车行主页，查看地址、服务价格及哪些项目可在线预约。 | — | `—` | `PublicGarageDTO` | 200 |
| GET | `/api/v1/public/garages/{publicGarage}/availability` | 查询客户可选的日期和时段 | 客户填写预约表单时，按日历显示范围加载可选时段。 | from, to | `—` | `List<AvailabilityDTO>` | 200 |
| POST | `/api/v1/public/garages/{publicGarage}/requests` | 提交在线询价或预约请求并返回回执 | 客户提交车辆信息和需求后，页面提示已收到申请，等待车行确认预约。 | — | `RequestDTO` | `PublicRequestReceiptDTO` | 201 |
| GET | `/api/v1/public/quotes/{token}` | 通过分享令牌读取公开报价 | 客户打开报价链接，核对项目、含税总价和有效期。 | — | `—` | `PublicQuoteDTO` | 200 |
| POST | `/api/v1/public/quotes/{token}/decision` | 记录客户对报价的决定 | 客户点击接受时传 `accept=true`，拒绝时传 `accept=false`。接受后仍需车行建单。 | accept | `—` | `PublicQuoteDTO` | 200 |

### 2.6 报价

| 方法 | 路径 | 作用 | 使用场景 | Query | Request DTO | Response DTO | 成功码 |
|---|---|---|---|---|---|---|---|
| GET | `/api/v1/garages/{garageId}/quotes` | 按请求或报价状态分页查询报价 | 报价列表筛选已发布报价，或按 `requestId` 查询该请求的唯一报价。可按创建时间筛选，createdFrom 含起点，createdBefore 不含终点，均为 ISO 8601 Instant，在分页前生效。 | requestId, status, createdFrom, createdBefore, page, size | `—` | `PageDTO<QuoteDTO>` | 200 |
| GET | `/api/v1/garages/{garageId}/quotes/{id}` | 读取当前报价或指定发布版本 | 不传参数查看当前内容和决定，指定版本查看当时的报价。 | revision 可选，正整数 | `—` | `QuoteDTO` | 200 |
| POST | `/api/v1/garages/{garageId}/requests/{requestId}/quotes` | 创建请求的唯一未删除报价 | 创建时保存完整快照，可同事务发布。重复创建返回 409。 | publish=false | `QuoteDTO` | `QuoteDTO` | 201 |
| PUT | `/api/v1/garages/{garageId}/quotes/{id}` | 修改原报价并重算金额 | 调整服务、数量、单价、备注或有效期，提交完整列表，已有行带 id，按行增量同步。可同时重新发布。 | publish=false | `QuoteDTO` | `QuoteDTO` | 200 |
| POST | `/api/v1/garages/{garageId}/quotes/{id}/actions` | 发布报价、代录接受或拒绝、取消报价或重发链接 | 客户电话答复时记录联系渠道和备注。原链接需要更换时执行 `REISSUE_LINK`。 | — | `QuoteActionDTO` | `QuoteDTO` | 200 |

#### 2.6.1 版本查询与访问边界

报价详情始终返回 `QuoteDTO`，明细沿用 `QuoteDTO.QuoteItemDTO`。版本号直接对应 ER 中的 `quote.revision` 和 `quote_revision.revision`。不提供独立的版本列表或版本详情路由。

| 员工端请求（省略车行前缀） | 数据来源及含义 |
|---|---|
| `GET /quotes/101` | 读取当前 quote 和有效 quote_item，可包含正在编辑的草稿。revision 表示最近正式发布的版本号，0 表示从未发布。 |
| `GET /quotes/101?revision=1` | 读取本车行该报价的第 1 版 quote_snapshot。即使版本号等于当前 revision，也始终读取正式发布快照。 |

- 两种查询均校验员工权限、车行归属、请求和报价可见性。无权限返回 403，跨车行、不可见单据或版本不存在返回 404。版本号为 0、负数或非整数返回 400。
- 历史响应保留报价 ID、请求 ID、创建时间及首次发布时间。status 为发布时的 PUBLISHED，publishedAt 为该版发布时间。金额、币种、有效期、客户备注、车行、客户、车辆及有序明细来自该版快照。后续决定、取消原因、操作链接及内部信息不返回。
- 前端可按 1 到当前 revision 选择正式版本。需要比较价格时，读取两版 `pricing.totalCents` 后按同一币种计算差额。服务端不增加比较字段。
- 公开链接只显示当前有效令牌对应的已发布版本，不接受客户端选择旧版。

### 2.7 请求

| 方法 | 路径 | 作用 | 使用场景 | Query | Request DTO | Response DTO | 成功码 |
|---|---|---|---|---|---|---|---|
| GET | `/api/v1/garages/{garageId}/requests` | 按类型、持久状态和展示状态分页查询请求 | 收件箱用 `displayStatus=AWAITING_BOOKING` 找出已接受报价但尚未建单的请求。可按创建时间筛选，createdFrom 含起点，createdBefore 不含终点，均为 ISO 8601 Instant，在分页前生效。 | search, type, status, displayStatus, createdFrom, createdBefore, page, size | `—` | `PageDTO<RequestDTO>` | 200 |
| GET | `/api/v1/garages/{garageId}/requests/{id}` | 读取请求的联系信息、车辆快照、需求明细和内部备注 | 员工打开请求详情，在起草报价或安排预约前核对客户原始需求。 | — | `—` | `RequestDTO` | 200 |
| POST | `/api/v1/garages/{garageId}/requests` | 由员工代录询价或预约请求 | 客户来电或到店咨询时，用 `source=PHONE` 或 `WALK_IN` 记录来源，留待后续处理。 | source | `RequestDTO` | `RequestDTO` | 201 |
| PATCH | `/api/v1/garages/{garageId}/requests/{id}` | 关闭请求或单独更新内部备注 | 标记垃圾请求时同时提交 `status=CLOSED` 和 `closedReason=SPAM`。 | — | `RequestUpdateDTO` | `RequestDTO` | 200 |

### 2.8 车辆

| 方法 | 路径 | 作用 | 使用场景 | Query | Request DTO | Response DTO | 成功码 |
|---|---|---|---|---|---|---|---|
| GET | `/api/v1/garages/{garageId}/vehicles/catalog` | 读取全局字典 | 员工建单时加载品牌、图标、别名与车型。 | — | — | `VehicleCatalogDTO` | 200 |
| GET | `/api/v1/garages/{garageId}/vehicles` | 分页搜索车辆，可按关联客户筛选 | 接车时按车牌查找已有车辆，或按 `customerId` 列出当前有效关联的车辆。删除筛选见 §5.2.2。 | search, customerId, deleted, page, size | `—` | `PageDTO<VehicleDTO>` | 200 |
| GET | `/api/v1/garages/{garageId}/vehicles/{id}` | 读取车辆档案和当前客户关系 | 打开车辆详情，核对车主、驾驶人及最近一次登记的里程。 | — | `—` | `VehicleDTO` | 200 |
| PUT | `/api/v1/garages/{garageId}/vehicles/{id}` | 更新车辆资料及客户关系 | 车辆过户时提交完整的新关系列表。省略 `customers` 保留原关系，传空数组结束全部关系。 | — | `VehicleDTO` | `VehicleDTO` | 200 |

### 2.9 受限软删除

删除字段均由服务端维护。员工端下列实体 DTO 的 `deleted` 由 `deletedAt != null` 派生，不接受通过 POST、PUT 或 PATCH 直接设置删除标记。

单条与批量共用集合路径，使用重复的查询参数 `ids`，成功返回 204。只写入 `deleted_at` 和审计日志，保留主键、外键、快照与业务状态。资格见 §5.2.4。关闭、取消、停用和解除关联仍走业务接口。

| 方法 | 路径 | 作用 | 使用场景 | Query | Request DTO | Response DTO | 成功码 |
|---|---|---|---|---|---|---|---|
| DELETE | `/api/v1/garages/{garageId}/customers` | 删除客户 | 无业务引用的误建客户 | ids | — | — | 204 |
| DELETE | `/api/v1/garages/{garageId}/vehicles` | 删除车辆 | 无业务引用的误建车辆 | ids | — | — | 204 |
| DELETE | `/api/v1/garages/{garageId}/requests` | 删除请求 | 垃圾、重复或误建请求，关联草稿随父记录隐藏 | ids | — | — | 204 |
| DELETE | `/api/v1/garages/{garageId}/quotes` | 删除报价草稿 | 从未发布的草稿，保留原请求 | ids | — | — | 204 |
| DELETE | `/api/v1/garages/{garageId}/jobs` | 删除误建预约 | 直接创建且从未开展业务的预约 | ids | — | — | 204 |
| DELETE | `/api/v1/garages/{garageId}/services` | 删除自定义服务 | 未被任何明细使用的目录项 | ids | — | — | 204 |

```http
DELETE /api/v1/garages/1/customers?ids=101
DELETE /api/v1/garages/1/quotes?ids=201&ids=202
```

- 必须显式指定 1–100 个互不重复的正整数 ID。缺失、空值、重复、格式错误或超限返回 400。禁止按空条件或搜索条件直接清空列表。
- 单次请求在同一事务内完成。校验权限后锁定车行，按 ID 升序锁定记录，检查全部目标和引用后再写入。任一 ID 不存在或不属于该车行，统一返回 404，不披露其他车行数据。成功后再次删除同一 ID 也返回 404。
- 任一记录不满足删除条件或并发产生引用时返回 409，整批回滚。错误响应附加 `code` 和 `conflicts`，仅列出本车行的冲突记录。例如：

```json
{
  "status": 409,
  "code": "DELETE_CONFLICT",
  "detail": "Some customers have business history.",
  "conflicts": [{"id": 101, "reason": "HAS_JOBS"}]
}
```

## 3. DTO 字段字典

所有表均用 `id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY`。JPA 实体使用 `@Id`、`@GeneratedValue(strategy = GenerationType.IDENTITY)` 和 `Long id`。员工端表示单条实体记录的 DTO 也要返回自己的 `Long id`，包括嵌套记录。新建时 ID 由数据库分配，已有报价行和工单行的 ID 仅供定位原记录。外键不能代替记录自身的 ID。

分页、查询分组、操作参数、快照和统计不额外生成 ID。公开接口沿用原字段。报价历史继续使用报价 ID 和 revision，历史响应的 id 始终为报价主键，不公开版本表内部主键。审计记录留在内部。

字段使用 Java 类型和 JSON 名称。RO 表示共享 DTO 中的服务端只读字段。仅作响应的 PageDTO、DashboardDTO、AvailabilityDTO、Public 系列和时间线整体只读。未提供值的字段可省略，列表视图可省略内部备注、明细、车辆关联和时间线。嵌套类型用外层名称限定，公开营业时间复用 GarageSettingsDTO.BusinessHours，序列化时省略员工端的 id。

| 类型 | 字段 |
|---|---|
| `JobLookupDTO` | `List<CustomerMatch> customers` · `List<VehicleMatch> vehicles` |
| `JobLookupDTO.CustomerMatch` | `CustomerDTO customer` · `List<VehicleDTO> vehicles` |
| `JobLookupDTO.VehicleMatch` | `VehicleDTO vehicle` · `List<CustomerDTO> customers` |
| `VehicleCatalogDTO` | `List<Make> makes` |
| `VehicleCatalogDTO.Make` | `Long id` RO · `String name` · `String icon`（可空） · `List<String> aliases` · `List<Model> models` |
| `VehicleCatalogDTO.Model` | `Long id` RO · `String name` RO |
| `ContactDTO` | `String name` · `String phone` · `String email` |
| `PageDTO<T>` | `List<T> items` · `int page` · `int size` · `long totalElements` · `int totalPages` |
| `VehicleIdentityDTO` | `String regNumber` · `String regCountry` · `String make` · `String model` · `String variant` · `String vin` · `Integer year` · `Integer engineSizeCc` · `FuelType fuelType` · `Transmission transmission` |
| `CustomerDTO` | `Long id` RO · `String name` · `String phone` · `String email` · `String internalNote` · `ContactChannel preferredContact` · `Boolean deleted` RO · `Instant deletedAt` RO |
| `DashboardDTO` | `int pendingBookingCount` · `int pendingQuoteCount` · `int awaitingCustomerCount` · `int awaitingBookingCount` · `int todayBookingCount` · `int tomorrowBookingCount` · `int notCheckedInCount` · `int todayExpectedArrivalCount` · `int overdueArrivalCount` · `int inProgressCount` · `int readyCount` |
| `GarageSettingsDTO` | `Long id` RO · `String name` · `String phone` · `String email` · `String addressLine1` · `String addressLine2` · `String city` · `String county` · `String eircode` · `String timezone` · `String currency` · `Long labourRateCents` · `BigDecimal latitude` · `BigDecimal longitude` · `Integer maxDailyCapacity` · `Integer leadTimeHours` · `Boolean active` · `List<BusinessHours> businessHours` · `List<Closure> closures` · `Boolean deleted` RO · `Instant deletedAt` RO |
| `GarageSettingsDTO.Closure` | `Long id` RO · `LocalDate startDate` · `LocalDate endDate` · `String reason` |
| `GarageSettingsDTO.BusinessHours` | `Long id` RO · `Integer dayOfWeek` · `LocalTime openTime` · `LocalTime closeTime` |
| `CreateJobDTO` | `JobCreateMode mode` · `Long requestId` · `Long acceptedQuoteId` · `Long customerId` · `Long vehicleId` · `CustomerDTO newCustomer` · `Boolean confirmNewCustomer` · `VehicleDTO newVehicle` · `Boolean linkVehicle` · `VehicleRelationship relationship` · `ContactDTO customerChanges` · `LocalDate scheduledDate` · `BookingBucket scheduledBucket` · `List<JobItemDTO> items` · `Integer estimatedMinutes` · `Integer odometerValue` · `OdometerUnit odometerUnit` · `String customerNote` · `String internalNote` · `String overCapacityReason` · `Boolean allowOverCapacity` |
| `PricingDTO` | `Long subtotalCents` RO · `Long vatTotalCents` RO · `Long totalCents` RO · `Long pricedItemsTotalCents` RO · `boolean priceIncomplete` RO · `List<VatBreakdownDTO> vatBreakdown` RO |
| `PricingDTO.VatBreakdownDTO` | `int vatRateBp` RO · `long netCents` RO · `long vatCents` RO · `long grossCents` RO |
| `JobBoardDTO` | 只读 · `List<JobDTO> booked` · `List<JobDTO> inProgress` · `List<JobDTO> ready` · `List<JobDTO> collected` · `Map<LocalDate, Long> dailyCounts` |
| `JobDTO` | `Long id` RO · `Long requestId` RO · `Long quoteId` RO · `Long customerId` RO · `Long vehicleId` RO · `PricingDTO pricing` RO · `Long finalPriceCents` RO · `String jobNumber` RO · `String serviceSummary` RO · `String currency` RO · `String customerNote` · `String internalNote` · `String cancellationReason` RO · `ContactDTO customer` RO · `VehicleIdentityDTO vehicle` RO · `JobStage stage` RO · `LocalDate scheduledDate` RO · `BookingBucket scheduledBucket` RO · `Integer estimatedMinutes` · `Integer odometerValue` · `OdometerUnit odometerUnit` · `Long itemsVersion` · `List<JobItemDTO> items` · `List<JobStatusChangeDTO> timeline` RO · `Boolean deleted` RO · `Instant deletedAt` RO · `Integer quotedRevision` RO |
| `JobDTO.JobItemDTO` | `Long id` · `Long serviceId` · `ServiceDTO.ServiceSnapshot serviceSnapshot` RO · `Long unitPriceCents` · `Long lineTotalCents` RO · `Long lineVatCents` RO · `String description` · `String note` · `JobItemType itemType` · `Integer quantityHundredths` · `Integer vatRateBp` · `ItemUnit unit` · `JobItemStatus status` · `Boolean deleted` RO · `Instant deletedAt` RO |
| `JobDTO.JobStatusChangeDTO` | `Long id` RO · `JobStage fromStage` · `JobStage toStage` · `Instant changedAt` · `String changedBy` · `String note` |
| `JobScheduleDTO` | `LocalDate scheduledDate` · `BookingBucket scheduledBucket` · `Boolean allowOverCapacity` · `String overCapacityReason` |
| `JobStageDTO` | `JobStage targetStage` · `String reason` · `String overCapacityReason` · `Boolean allowOverCapacity` |
| `AvailabilityDTO` | `LocalDate date` · `boolean available` · `int remainingCapacity` · `List<BookingBucket> availableBuckets` |
| `PublicGarageDTO` | `String name` · `String phone` · `String addressLine1` · `String addressLine2` · `String city` · `String county` · `String eircode` · `String timezone` · `String currency` · `List<BusinessHours> businessHours` · `List<PublicServiceDTO> services` |
| `PublicGarageDTO.PublicServiceDTO` | `Long id` · `Long defaultPriceCents` · `String name` · `String description` · `PricingType pricingType` · `ItemUnit unit` · `boolean bookableOnline` |
| `PublicQuoteDTO` | `String quoteNumber` · `String vehicleDisplay` · `String currency` · `String customerNote` · `QuoteStatus status` · `List<PublicQuoteItemDTO> items` · `PricingDTO pricing` · `Instant validUntil` · `Integer revision` RO · `QuoteDTO.GarageSnapshot garage` RO |
| `PublicQuoteDTO.PublicQuoteItemDTO` | `String description` · `Integer quantityHundredths` · `ItemUnit unit` · `Long unitPriceCents` · `Long lineTotalCents` · `Integer vatRateBp` · `Long lineVatCents` |
| `PublicRequestReceiptDTO` | `boolean accepted` · `Instant submittedAt` |
| `QuoteActionDTO` | `QuoteAction action` · `ContactChannel contactChannel` · `String reason` · `String note` |
| `QuoteDTO` | `Long id` RO · `Long requestId` RO · `PricingDTO pricing` RO · `String quoteNumber` RO · `String currency` RO · `String customerNote` · `String decisionActor` RO · `String decisionNote` RO · `String cancellationReason` RO · `String shareUrl` RO · `QuoteStatus status` RO · `List<QuoteItemDTO> items` · `Instant validUntil` · `Instant createdAt` RO · `Instant publishedAt` RO · `Instant firstPublishedAt` RO · `Instant acceptedAt` RO · `Instant declinedAt` RO · `ContactChannel decisionChannel` RO · `Boolean deleted` RO · `Instant deletedAt` RO · `Integer revision` RO · `GarageSnapshot garage` RO · `ContactDTO customer` RO · `VehicleIdentityDTO vehicle` RO |
| `QuoteDTO.QuoteItemDTO` | `Long id`（仅 PUT 识别原行） · `Long serviceId` · `Long unitPriceCents` · `Long lineTotalCents` RO · `Long lineVatCents` RO · `String description` · `Integer quantityHundredths` · `Integer vatRateBp` · `ItemUnit unit` · `Boolean deleted` RO · `Instant deletedAt` RO · `ServiceDTO.ServiceSnapshot serviceSnapshot` RO |
| `QuoteDTO.GarageSnapshot` | 只读 · `String name` · `String phone` · `String email` · `String addressLine1` · `String addressLine2` · `String city` · `String county` · `String eircode` |
| `RequestDTO` | `Long id` RO · `Long customerId` RO · `Long vehicleId` RO · `Long latestQuoteId` RO · `Long latestQuoteTotalCents` RO · `String requestNumber` RO · `String displayStatus` RO · `String customerNote` · `String internalNote` RO · `RequestType type` · `RequestStatus status` RO · `RequestSource source` RO · `ContactChannel contactChannel` · `ContactDTO customer` · `VehicleIdentityDTO vehicle` · `List<RequestItemDTO> items` · `LocalDate preferredDate` · `BookingBucket preferredBucket` · `QuoteStatus latestQuoteStatus` RO · `Instant latestQuoteValidUntil` RO · `Instant createdAt` RO · `RequestClosedReason closedReason` RO · `Boolean deleted` RO · `Instant deletedAt` RO |
| `RequestDTO.RequestItemDTO` | `Long id` RO（数据库自增，提交时忽略） · `Long serviceId` · `String description` · `String note` · `Integer quantityHundredths` · `Integer defaultVatRateBp` RO · `Boolean deleted` RO · `Instant deletedAt` RO · `ServiceDTO.ServiceSnapshot serviceSnapshot` RO · `ItemUnit unit` RO |
| `RequestUpdateDTO` | `RequestStatus status` · `RequestClosedReason closedReason` · `String internalNote` |
| `ServiceDTO.ServiceSnapshot` | 只读 · `int schemaVersion` · `Instant snapshotAt` · `String name` · `ServiceCategory category` · `PricingType pricingType` · `Integer estimatedMinutes`（可空） |
| `ServiceDTO` | `Long id` RO · `Long defaultPriceCents` · `String name` · `String description` · `ServiceCategory category` · `ServiceOrigin origin` RO · `PricingType pricingType` · `ItemUnit unit` · `Integer defaultVatRateBp` · `Integer estimatedMinutes` · `Integer sortOrder` · `Boolean active` · `Boolean visibleOnline` · `Boolean bookableOnline` · `Boolean deleted` RO · `Instant deletedAt` RO |
| `VehicleDTO` | `Long id` RO · `String regNumber` · `String regCountry` · `String vin` · `String make` · `String model` · `String variant` · `String color` · `String internalNote` · `Integer year` · `Integer engineSizeCc` · `Integer lastOdometerValue` RO · `FuelType fuelType` · `Transmission transmission` · `OdometerUnit lastOdometerUnit` RO · `LocalDate nctDueDate` · `LocalDate lastServiceDate` · `List<CustomerLink> customers` · `Boolean deleted` RO · `Instant deletedAt` RO |
| `VehicleDTO.CustomerLink` | `Long id` RO · `Long customerId` · `VehicleRelationship relationship` |


## 4. 枚举

持久化枚举使用字符串。JobCreateMode 和 QuoteAction 用于输入命令。

| 类型 | 值 |
|---|---|
| BookingBucket | MORNING, AFTERNOON, ANYTIME |
| ContactChannel | PHONE, EMAIL, WHATSAPP |
| FuelType | PETROL, DIESEL, MHEV, HYBRID, PHEV, ELECTRIC, LPG, OTHER |
| ItemUnit | JOB, ITEM, SET, TYRE, HOUR, LITRE, OTHER |
| JobCreateMode | BOOKING, WALK_IN |
| JobItemStatus | PENDING, IN_PROGRESS, COMPLETED, CANCELLED |
| JobItemType | SERVICE, LABOUR, PART, OTHER |
| JobStage | BOOKED, IN_PROGRESS, READY, COLLECTED, CANCELLED |
| OdometerUnit | KM, MI |
| PricingType | FIXED, FROM, QUOTE_REQUIRED, FREE |
| QuoteAction | PUBLISH, ACCEPT, DECLINE, CANCEL, REISSUE_LINK |
| QuoteStatus | DRAFT, PUBLISHED, ACCEPTED, DECLINED, EXPIRED, CANCELLED |
| RequestClosedReason | DECLINED, EXPIRED, CANCELLED, DUPLICATE, SPAM, OTHER |
| RequestSource | PHONE, WALK_IN, APP, WEBSITE |
| RequestStatus | PENDING, AWAITING_CUSTOMER, CONVERTED, CLOSED |
| RequestType | QUOTE, BOOKING |
| ServiceCategory | SERVICING, INSPECTION, BRAKES, TYRES, DIAGNOSTICS, ENGINE, ELECTRICAL, PARTS, OTHER |
| ServiceOrigin | SYSTEM_PRESET, GARAGE_CUSTOM |
| Transmission | MANUAL, AUTOMATIC, OTHER |
| VehicleRelationship | OWNER, DRIVER, OTHER, UNKNOWN |
## 5. 聚合与写入规则

### 5.1 设置与预约窗口

GET settings 返回按星期和开始时间排序的全部营业区间，以及按起止日期排序的全部停业记录。PUT 在同一个事务内锁定 garage，更新可写属性，替换传入的集合，再检查每个 BOOKED 工单。省略或传 null 保留原值，空数组清空该集合。员工端返回每条营业时段和停业记录的自增 id。PUT 忽略传入的子项 id，仍按集合替换，替换后请使用响应中的新 ID。示例仅替换营业时间和停业日期。

```json
{
  "businessHours": [
    {"dayOfWeek": 1, "openTime": "08:00", "closeTime": "12:00"},
    {"dayOfWeek": 1, "openTime": "13:00", "closeTime": "17:00"}
  ],
  "closures": [{"startDate": "2026-12-25", "endDate": "2026-12-26", "reason": "Christmas"}]
}
```

- 周一至周日为 1 至 7。同日可分段，起点早于终点，区间不能重叠。无区间的日期关闭。停业含首尾两天，优先于每周营业时间。
- 坐标成对，时区必须可解析，币种为三位大写字母。已有报价或工单时不能切换币种。已有预约时不能切换时区。停用、停业、调整营业时间导致预约失去窗口或降低容量导致无法容纳预约，返回 409 并整体回滚，不取消或改期。既有预约不重新应用提前量。
- 当地 12 点分隔上午和下午。新预约按当前时间加 leadTimeHours 检查时段起点，ANYTIME 可使用剩余窗口。按天共享容量，排除 CANCELLED，改期排除自身。管理员显式允许且填写原因才可超容量，仍需营业窗口。请求和报价不占容量。

### 5.2 客户、车辆、服务

- 建单搜索 `type=NAME|PHONE|REG_NUMBER`。q 标准化后长度 1–160，姓名忽略大小写，手机号按数字匹配并处理本地前导 0，车牌忽略大小写、空格及连字符。精确匹配优先，最多 10 个主结果。姓名和手机号返回 customers，车牌返回 vehicles，另一数组为空。仅限当前车行，排除删除客户和删除车辆，不返回内部备注。车辆含 VIN（如有）。关联列表合并有效关系和历史工单，按最近建单时间排序去重，不限制建单组合。
- 客户与车辆随 POST jobs 在同一事务内建档。customerId 与 newCustomer 二选一，vehicleId 与 newVehicle 二选一。禁止传 newVehicle.customers。客户选择、复用和更新见 §5.2.3。重复车牌或 VIN 返回 409。
- `GET /vehicles/catalog` 的品牌和车型均返回各自的数据库 ID。原 models 字符串数组改为对象数组，例如 `{"id":7,"name":"Volkswagen","aliases":["VW"],"models":[{"id":42,"name":"Golf"}]}`。无车型的品牌返回空数组。客户端使用 `model.name` 填充车辆文本字段。
- 字典为输入建议，vehicle 保存文本，不关联字典。别名如 vw 映射 Volkswagen。品牌 SVG 或 PNG 放入 `src/main/resources/static/vehicle-makes/`，文件名见 vehicle_make.icon，API 在资源存在时返回相对路径，缺图时返回 null，界面使用通用图标。图标取自 [VehicleSpecs](https://github.com/vehiclespecs/brand-logos/tree/3f0929e70e0a9a2a502063edc4b3e5c0146cba74)，仅用于识别车辆品牌。文件名移除原有的 `-logo` 后缀。为兼容 Flutter，Volkswagen 的单分支 switch 改为 g，Land Rover、McLaren、Mercedes-Benz 的 CSS 类改用内联样式。仓库 MIT 许可不覆盖图标，详见[商标声明](src/main/resources/static/vehicle-makes/LICENSE.txt)。初始化数据来自 [DfT VEH0120 UK](https://www.gov.uk/government/statistical-data-sets/vehicle-licensing-statistics-data-files) 2026 Q2，按在用乘用车及轻型商用车的通用车型聚合，保留至少 200 辆的条目并补充 Opel 等车型。排量用非负整数 cc，纯电动留空。VIN 最长 17，注册国家最长 2，车牌最长 32，品牌、车型及版本最长 80，颜色最长 50。

- 客户姓名、电话、邮箱至少一项有效。电话可共享。新建时 `deleted_at` 为空，由服务端维护。已删除客户不能用于新工单。
- 车辆至少有标准化车牌、VIN 或品牌与车型组合之一。按车行检查国家与标准化车牌组合和 VIN 唯一性。车辆详情返回当前 customers。每项的 id 是 customer_vehicle 关系记录的自增主键，customerId 才是客户档案主键。提交该列表时按 customerId 同步，不允许重复、越租户或新增已删除客户。移除的关系写 ended_at，省略或 null 保留，空数组结束全部。工单联系人不自动成为车主。
- 服务目录的 FIXED 和 FROM 需要价格，FREE 按零处理。允许在线预约必须启用并对外显示。新建来源固定 GARAGE_CUSTOM。请求、报价和实际维修条目各自保存历史，不回写目录。

#### 5.2.1 客户、车辆与建单关联

客户和车辆各自独立建档。一个客户可关联多辆车，一辆车也可关联多个客户。不同查询按以下规则取数。

| 业务问题 | 数据来源与规则 |
|---|---|
| 现在关联了谁或哪些车？ | `customer_vehicle` 中同车行且 `ended_at IS NULL` 的关系。车辆详情的 `customers` 返回当前关联，反向查询使用 `GET /vehicles?customerId=…`。 |
| 这次维修由谁送来哪辆车？ | `job.customer_id` 与 `job.vehicle_id` 分别必填，直接引用同一车行的两份档案。工单不保存 `customer_vehicle_id`，有效关系不是建单前提。 |
| 谁曾送修过这辆车？ | 按 `vehicleId` 查询工单，按 `customerId` 分组。客户的维修车辆可反向查询。历史联系人包含仅本次送修者，排除已取消工单。实际完成次数只统计 `COLLECTED`。 |
| 建单时推荐哪些对象？ | 合并当前关系和历史工单后去重。推荐结果不代表所有权，也不自动恢复已解除关系。 |

直接预约、到店建单、请求转单和已接受报价转单共用以下规则。服务端先解析客户和车辆，再以同一车行下这两个 ID 检查关系记录。字段省略或传 `null` 均按默认处理。

| 当前关系 | 省略 `linkVehicle` | `true` | `false` |
|---|---|---|---|
| 已有有效关联 | 复用 | 复用 | 保留已有关系 |
| 从未关联 | 新建 | 新建 | 仅记录本次工单 |
| 只有已结束的关联 | 仅记录本次工单 | 新建一条关系，保留旧记录的结束时间 | 仅记录本次工单 |

- 新增关系时使用 `relationship`，省略时为 `UNKNOWN`。只有员工明确指定时才写入 `OWNER` 或 `DRIVER`。例如朋友代送可提交 `{"linkVehicle":false}`，确认重新关联可提交 `{"linkVehicle":true,"relationship":"DRIVER"}`。示例仅列关联字段。
- `linkVehicle=false` 同时指定关系类型，或在已解除关系上仅提交类型而未明确重新关联，返回 400。已有有效关系时保留原类型，传入不同类型返回 409。修改类型或解除关系统一通过车辆 PUT 完成。
- 解析幂等重试优先于写入，建单指纹包含客户选择、资料变更、确认新建标志和两个关联选项。重试命中原工单时直接返回，之后人工解除的关联也不会被重建。建单与车辆 PUT 按相同车行锁顺序串行校验，部分唯一索引 `uq_customer_vehicle_active` 保证同一对档案至多一条有效关系。
- 客户及车辆建档、资料修改、关系写入、工单及快照、项目、阶段日志和请求转换在一个事务内完成。任一步失败整体回滚。取消工单不会解除长期关系。
- 提交请求、起草或接受报价本身不触发自动建档或长期关联。只有实际转成工单时才执行上述建单规则。

#### 5.2.2 软删除、解除关联与业务状态

| 对象 | 员工操作 | 约束与历史保留 |
|---|---|---|
| Customer、Vehicle | 通过 §2.9 受限软删除 | 资格见 §5.2.4。已删除档案禁止用于新工单或新增关系。 |
| CustomerVehicle | 通过车辆 PUT 解除或重新关联 | 解除时由服务端填写 `ended_at`。再次关联创建新行，历史工单仍指向原客户和车辆。 |
| Request | 按 §6.1 关闭并记录原因 | 已转换请求保留与工单的关联。重复、垃圾或误建请求使用对应关闭原因。 |
| Quote | 按 §6.2 取消 | 已发布或已有下游引用的报价保留。历史上发布过的报价即使回到草稿，也须保留。 |
| Job | 按 §6.3 取消或恢复 | 保留客户、车辆、来源请求与报价、快照和阶段日志。恢复前重新校验档案可用性。 |

客户和车辆列表默认仅查未删除档案，`deleted=false` 同默认值。`deleted=true` 仅供有删除管理权限的员工查看已删除档案。已删除车辆仍占用车牌与 VIN 唯一键，重复建档提示恢复。

软删除保留关系和快照。普通关联展示与建单候选隐藏已删除档案。同步车辆联系人时，不因隐藏记录未回传而结束对应关系。恢复后仍有效的关系重新可见。

业务状态决定是否允许删除。删除本身不触发阶段转换、不写关闭或取消原因、不生成阶段日志。恢复仅清空删除标记，不重置业务状态或修改原有启用标记。

#### 5.2.3 建单时识别和更新客户

直接建单、请求转单及已接受报价转单共用以下规则。先处理幂等重试，再由服务端在建单事务内确定唯一的工单客户。员工无需执行 Merge，系统也不合并两份已有档案或迁移其历史记录。

**已选客户。** 提交 `customerId` 后，该 ID 决定本次工单的客户。前端编辑姓名、电话或邮箱时保留 ID，将改动放入 `customerChanges`。后端按车行和 ID 校验并更新原档案。即使新电话与另一位客户相同，仍更新所选客户，不触发重新匹配、切换客户或新建档案。编辑其他档案字段使用 `PUT /customers/{id}`。

- `customerChanges` 仅与 `customerId` 一起使用。字段省略或传 `null` 保留原值，空串清空。姓名、电话、邮箱最长分别为 160、32、254 个字符，更新后至少保留一项有效信息。非法组合或无有效信息返回 400。
- 找不到该 ID 或客户属于其他车行时返回 404。员工选中后客户被删除，提交时返回 409，提示重新选择可用客户。禁止自动恢复、静默改用其他 ID 或自行建档。
- 先更新档案，再用更新后的资料生成本次 Job 快照。建单失败时回滚此次更新。历史工单及原请求快照保持原值。

例如，以下建单请求片段将客户 101 的电话更新为新号码，保留其姓名和邮箱。

```json
{
  "customerId": 101,
  "customerChanges": { "phone": "0879999999" }
}
```

**未选客户。** 提交 `newCustomer` 时，服务端仅在当前车行的 `deleted_at IS NULL` 客户中匹配。搜索建议可模糊匹配，自动复用只接受标准化后的精确匹配。姓名去首尾空格、合并连续空白并忽略大小写，电话沿用建单搜索的号码标准化规则，邮箱去首尾空格并忽略大小写。空值不参与匹配。

| 有效客户匹配结果 | 处理 |
|---|---|
| 完整姓名和电话或完整姓名和邮箱同时一致，唯一命中，其他已提供信息无冲突 | 复用已有 ID。只补充档案中缺失的姓名、电话或邮箱。 |
| 仅电话或邮箱相同、多个候选、不同联系方式指向不同客户，或已有资料与输入冲突 | 展示候选供员工选择。保存时仍未明确选择则返回 409，错误码 `CUSTOMER_MATCH_REQUIRED`，`candidateIds` 只包含本车行的有效客户 ID。 |
| 仅姓名相同 | 提供搜索建议，允许新建。同名本身不足以自动复用。 |
| 没有有效匹配，包括仅命中已删除客户 | 直接创建新客户。允许使用与已删除档案相同的姓名、电话和邮箱。 |

员工确认同号或同邮箱的是不同客户时，可随 `newCustomer` 提交 `confirmNewCustomer=true` 明确新建，默认值为 `false`。与 `customerId` 同时提交该标志返回 400。若选择已有客户，改用 `customerId` 提交修改。服务端在同一车行写锁内复查候选并建档，避免并发提交绕过匹配。电话和邮箱均不设置单字段唯一约束。

**已删除客户。** 普通搜索、车牌反查、历史联系人推荐和重复检查均排除已删除客户。新档案使用新 ID，恢复时不自动合并。车辆仍按 §5.2.2 校验车牌与 VIN。

#### 5.2.4 软删除条件与事务边界

| 目标 | 必须同时满足的条件 | 同一事务内的处理 |
|---|---|---|
| Customer、Vehicle | 无请求或工单引用，含已关闭、取消或软删除的记录。无已结束的关系历史，仅允许误建的有效关联 | 只标记目标档案，保留另一侧档案和关系。 |
| Request | 无工单、未转换，属于误录的 PENDING 请求，或已因 SPAM、DUPLICATE 关闭。若有报价，必须满足下一行所有条件 | 仅标记请求。关联草稿及明细随请求隐藏，保留原删除标记。 |
| Quote | 当前为 DRAFT，`first_published_at IS NULL`、`revision = 0` 且无正式版本记录，无工单、来源明细或其他下游引用，且可确认从未发布 | 仅标记报价，保留明细。原请求状态不变，忽略已删除报价，允许按规则重新报价。 |
| Job | 仅限直接误建的 BOOKED 预约，来源请求和报价 ID 均为空，阶段日志只有初始 BOOKED，所有明细均为 PENDING，无实际工时、领料、收款、开票或其他履约记录 | 仅标记工单，保留明细、阶段日志和幂等键。释放预约容量。 |
| Service | 车行自定义，未被任何请求、报价或工单明细引用 | 仅标记服务，不修改启用及展示设置。已使用服务仍可停用，历史单据保留。 |

- 批量操作校验所有引用后统一写入删除时间。主表删除或恢复都不改子表的 `deleted_at`。恢复前校验权限、父记录可见性、唯一键、下游引用及预约容量，有冲突返回 409。本文不增加恢复端点。
- 409 冲突原因按实际情况返回 `HAS_REQUESTS`、`HAS_JOBS`、`HAS_LINK_HISTORY`、`QUOTE_PUBLISHED`、`INVALID_STATE`、`WORK_STARTED` 或 `RESOURCE_IN_USE`。不能确认从未发布或从未履约时拒绝删除。
- 幂等检查必须包含已删除工单，命中已删除记录优先返回 409 `JOB_DELETED`。保留工单号、创建指纹和原幂等键唯一索引，不回收编号。

## 6. 状态转换

### 6.1 Request

请求只有四个持久状态。实线表示业务操作，虚线表示页面展示值。

```mermaid
flowchart TD
    Start([提交询价或预约]) --> P["PENDING · 待处理"]
    P -->|发布报价| A["AWAITING_CUSTOMER · 等待客户"]
    A -->|修改并重新发布| A
    A -->|修改并保存草稿| P
    P -->|直接转工单| J["CONVERTED · 已转工单"]
    A -->|创建关联工单| J
    P -->|填写原因并关闭| C["CLOSED · 已关闭"]
    A -->|无已接受报价时关闭| C
    A -.->|存在已接受报价且无工单| B["displayStatus = AWAITING_BOOKING · 待预约"]
```

客户接受报价后，页面显示“待预约”，请求的 `status` 仍为 `AWAITING_CUSTOMER`。员工用 `acceptedQuoteId` 建单成功后，请求才转为 `CONVERTED`。

| 起点 | 操作 | 结果与前置条件 |
|---|---|---|
| 未创建 | 提交 | PENDING。需要电话或邮箱、车辆及条目或需求文字。BOOKING 另需期望日期和时段 |
| PENDING、AWAITING_CUSTOMER | 发布报价 | AWAITING_CUSTOMER，仅服务端设置 |
| 同上 | 保存报价草稿 | PENDING，撤销原链接 |
| 同上 | 创建关联工单 | CONVERTED，回填客户与车辆 ID，仅服务端设置 |
| 同上 | PATCH status=CLOSED | CLOSED，必须同时提交 closedReason，记录 closedAt |
| 任意 | 仅提交 internalNote | 保持状态，空白清空备注 |
| CLOSED、CONVERTED | 再次请求状态转换 | 禁止重开和重复转换 |

客户端 PATCH 仅允许将状态改为 CLOSED，单独更新内部备注时省略 status。不能单独提交关闭原因。垃圾请求示例为 `{"status":"CLOSED","closedReason":"SPAM"}`。关闭事务内取消 DRAFT、PUBLISHED 并撤销链接。若存在 ACCEPTED，返回 409，员工须先显式取消报价并说明原因。

**AWAITING_BOOKING** 只用于展示。请求处于 AWAITING_CUSTOMER、报价为 ACCEPTED且该请求没有任何工单时显示。latestQuote 系列字段描述该请求的唯一未删除报价。status 按持久状态查，displayStatus 按展示值查，二者取交集。拒绝、过期或取消报价不会自动关闭请求，仍可重报或人工关闭。

### 6.2 Quotation

每个请求同时最多一份未删除报价。无未删除报价时 POST，修改时 PUT 原 ID，编号保持不变。`revision` 是最近正式发布的版本号。创建为 0，编辑草稿不递增。`firstPublishedAt` 仅首次成功发布时填写。取消、拒绝、过期、重发链接和退回草稿均保留版本号与首次发布时间。

```mermaid
flowchart LR
    D["DRAFT · 草稿"] -->|发布| P["PUBLISHED · 已发布"]
    P -->|接受| A["ACCEPTED · 已接受"]
    P -->|拒绝| R["DECLINED · 已拒绝"]
    P -.->|到期，仅展示| E["EXPIRED · 已过期"]
    D & P -->|取消| C["CANCELLED · 已取消"]
    A -->|建单前取消| C
    P & R & E & C -->|修改| D
```

- POST 和 PUT 默认保存草稿。加 `?publish=true` 在一次事务内保存并发布。发布要求非空明细和未来有效期。发布失败则整个写入回滚。
- PUT 仅限开放且未建单的请求。提交完整 items，服务端重算含税金额和税额。保存会撤销旧链接并清空旧决定，重新发布后客户需重新确认。已接受报价直接修改返回 409，须先取消。
| 对象 | 写入来源 | 更新规则 |
|---|---|---|
| `quote.customer_snapshot` | 复制同车行 Request 的 `customer_snapshot` | 客户未建档也可创建。原请求和客户档案后续变动不回写报价。 |
| `quote.vehicle_snapshot` | 复制同车行 Request 的 `vehicle_snapshot` | 不依赖车辆 ID，不从当前车辆档案补值。 |
| `quote.garage_snapshot` 及币种 | 创建时锁定的 Garage | 固定当时的地址、联系方式和币种。公开端仅投影 GarageSnapshot 允许的字段。 |
| `quote_item.service_snapshot` | 新行有 `serviceId` 时读取本车行未删除目录，保存名称、分类、计价方式、预计分钟数。手工行无目录属性。 | 不按服务 ID 猜测关联哪条 request_item。交易描述、单位、数量、单价和税率来自报价输入。保留行 ID 时不刷新目录，换服务或单位须另建行。 |
| `quote_revision.quote_snapshot` | 发布时将当前报价、有效行及服务端计价结果按展示顺序一次性保存 | 数组下标表达行顺序。每次正式发布只追加一版，公开读取当前版本，历史查询按指定版本读取。 |

首次 INSERT 前一次性写入三份主表快照，`snapshot_at` 记录报价创建时刻，Request 保留自己的提交时间。编辑、发布、重发和客户决定均不刷新三份主表快照。MVP 不提供手动修正这些快照的 API。所有快照字段只读，客户端传入的同名内容不生效。

- 新建先写入三份主表快照和币种，再保存明细及金额。POST 不接受已有行 ID。PUT 按完整列表增量同步：同一报价的未删除 ID 保留原行和目录快照，可编辑描述、数量、单价、税率和排序。无 ID 表示新增，遗漏原 ID 表示软删除。更换服务或单位须移除旧行并新增，原 ID 更改这两项返回 400。重复 ID 返回 400，不属于该报价或已删除的 ID 返回 404。禁止覆盖只读快照。仅修改备注时回传原行 ID 和原内容，不产生新行。
- 正式发布在同一事务内按车行、请求、报价顺序锁定，验证可发布状态、三份快照、有效期及完整计价。取下一版号，按顺序复制有效行及已确认的价格，写入一条 `quote_revision`，同步主表版本、发布时间、请求状态和链接。发布不刷新目录、客户或车行，也不改动已保存价格。任何一步失败全部回滚。
- 对当前 PUBLISHED 重复执行 PUBLISH 不新增版本。修改后再次正式发布即使仅备注、有效期改变或总价不变，也新增版本。只重发链接不增版。发布序号不承担草稿编辑并发控制。
- 客户决定在锁内复核链接和当前版本。接受、拒绝、取消及代录在审计事件中附上版本号、渠道和必要的决定信息，历史发布内容保持不变。
- 有效 PUBLISHED 可转 ACCEPTED 或 DECLINED。同一决定重试不重复记录，反向决定冲突。员工代录要提供 contactChannel 和 note，操作者由当前用户提供。门户决定记录 PORTAL。接受不创建工单。到期未决定的 PUBLISHED 查询时按 EXPIRED 展示和筛选，读取不写库。已接受的价格不会随链接到期失效。
- 客户链接可选。`GARAGEBIRD_PORTAL_ORIGIN` 配置为有效 HTTPS 源（例如 `https://portal.example.com`）时，发布返回 `shareUrl`。未配置或配置无效时，发布仍成功，不生成令牌和链接，员工可代录接受或拒绝。此时 `REISSUE_LINK` 返回 409。
- 无工单时员工可提供 reason 将草稿、已发布或已接受报价 CANCEL。发布及 REISSUE_LINK 使用随机令牌，数据库仅存 SHA-256 摘要和截止时间，重发使旧链接失效。公开报价接口只返回公开字段，响应禁止缓存。

### 6.3 Booking、Job 与维修项目

#### 6.3.1 工单阶段（JobStage）

预约和直接到店共用一套工单阶段。下图展示常用操作。后端允许任意两个不同阶段之间跳转或回退，前提是满足目标阶段的校验条件。

```mermaid
flowchart TD
    B([BOOKING · 预约建单]) --> S["BOOKED · 已预约"]
    W([WALK_IN · 到店建单]) --> P["IN_PROGRESS · 维修中"]
    S -->|改期| S
    S -->|记录取消原因| C["CANCELLED · 已取消"]
    S -->|开始维修| P
    P -->|取消| C
    R -->|取消| C
    P -->|维修完成，费用可待定| R["READY · 待取车"]
    R -->|确认明细和费用后取车| F["COLLECTED · 已取车"]
```

- 工单号 jobNumber 由服务端按车行独立递增生成，从 J-0001 开始，超过四位后继续递增。创建时持有车行写锁，先校验已删除工单的幂等键，再在事务内递增 `garage.last_job_sequence` 生成编号。初始化或导入样例时将计数器设为至少等于该车行已有最大数字序号。取消或删除不回收编号。旧 UUID 工单号保留且不参与序号计算。
- BOOKING 初始 BOOKED，要求日期、时段及容量校验。WALK_IN 初始 IN_PROGRESS，不携带请求、报价或预约字段。客户和车辆各自选择已有 ID 或新建资料，关联写入遵循 §5.2.1。请求转化复制已接受的报价项目，否则复制请求需求；已有已接受的报价时必须指定对应 acceptedQuoteId。直接建单要求非空项目。建单同时取消尚未接受的草稿或已发布报价，保存车行、客户和车辆快照及初始阶段日志。
- 同一车行内按请求 ID 或幂等键防重，输入指纹相同重试返回已有工单，冲突返回 409。已取消的工单仍保留请求关联。仅 BOOKED 可以改期，改期不生成阶段日志。
- 沿用工作区的看板规则，任意不同阶段可跳转或回退，按目标阶段校验。同阶段重试无新日志。常规路径为 BOOKED → IN_PROGRESS → READY → COLLECTED。每次实际变更与操作者日志同事务。
- 创建工单或 PATCH 工单资料时可成对提交 odometerValue 和 odometerUnit，同时更新工单及车辆。缺一项或里程为负返回 400，里程倒退或单位变化返回 409。阶段切换不修改里程。
- 切回 BOOKED 必须已有预约日期和时段，保留原排期。带预约日期的工单从 CANCELLED 恢复到任意其他阶段都重查容量，满额时需管理员显式允许超额并填写原因。无预约日期的到店工单不占容量。
- CANCELLED 需非空 reason，保留历史并释放预约容量，从看板和日期计数中移除。恢复时清空当前取消原因。BOOKED、IN_PROGRESS、READY、CANCELLED 均同步清空 finalPriceCents、数据库未税总额和税额。
- READY 只表示可取车，允许价格和税率待定，可继续修改服务、配件及人工费。
- 从任何阶段进入 COLLECTED 时至少要有一个有效项目，所有有效项目都要完成并有单价和税率，否则返回 409。仅取车时按最新工单明细确认最终价，取车不代表已付款。COLLECTED 禁止普通资料编辑。含保养项目的工单以首次取车的车行当地日期更新车辆最近保养日，已记录的日期不会因回退或取消而倒退。
- `PATCH /api/v1/garages/{garageId}/jobs/{id}` 接受 JobDTO 的可写字段。资料与所有明细操作在同一事务提交，任一失败则全部回滚。未传或为 null 的可选字段保持原值，备注可传空字符串清空。里程和单位必须成对提交。阶段、排期、最终价和计价汇总由服务端管理。
- 省略 `items` 或传 null 不修改明细。传数组时按提交顺序同步。遗漏的误录 PENDING 项目写入 `deleted_at`，不改状态。已取消行继续保留。遗漏已开工、已完成或有履约记录的有效项目返回 409 并回滚。`[]` 也遵守这些规则。业务取消必须显式提交 `status=CANCELLED`。已删除 ID 不可通过 PATCH 恢复。
- `itemsVersion` 由服务端维护。每次成功同步列表后递增，单独编辑备注不会改变版本。Flutter 从工单详情读取版本并随列表提交。提交过期版本返回 409，需重新加载；省略版本会跳过版本检查。
- 下例保留项目 12 并修改单价，保留项目 14 的取消记录，新增一个配件，软删除其他可删除的误录项目。

```json
{
  "internalNote": "Customer approved additional work",
  "itemsVersion": 3,
  "items": [
    {"id": 12, "unitPriceCents": 7500},
    {"id": 14, "status": "CANCELLED", "note": "No longer required"},
    {"itemType": "PART", "description": "Valve", "unitPriceCents": 500, "vatRateBp": 2300}
  ]
}
```

#### 6.3.2 维修项目状态（JobItemStatus）

```mermaid
flowchart TD
    Add([新增项目]) --> P["PENDING · 待开始"]
    P <--> I["IN_PROGRESS · 进行中"]
    I <--> D["COMPLETED · 已完成"]
    P <--> D
    P --> C["CANCELLED · 已取消"]
    I --> C
    D --> C
```

- COLLECTED 工单只读，CANCELLED 工单禁止明细修改。未带 id 的项目新增并默认为 PENDING。重复 id 返回 400，非当前车行或非本工单的 id 返回 404。
- 已有项目保留 id、创建时间、报价关联和未提交字段。可修改 description、quantityHundredths、unitPriceCents、vatRateBp、note、status。单价和 VAT 可为 0。已取消的明细不计费，保留时不可编辑或恢复。
- serviceId、itemType 和 unit 不可变更。按小时计费的人工项目保留已记录的时薪，修改收费工时请提交 quantityHundredths。

### 6.4 Dashboard

看板用于处理咨询、报价、预约、接车、维修和交车，不统计财务预算或员工绩效。所有计数仅限当前车行，无匹配记录时返回 0；今日、明日及逾期判断均使用车行时区的本地日期。

| 字段 | 页面含义 | 统计条件 |
|---|---|---|
| `pendingBookingCount` | 待确认预约申请 | Request.type = BOOKING 且 status = PENDING |
| `pendingQuoteCount` | 待报价申请 | Request.type = QUOTE 且 status = PENDING，包含尚未发布的报价草稿对应请求 |
| `awaitingCustomerCount` | 等客户答复 | Request.status = AWAITING_CUSTOMER，无关联工单，报价仍为有效 PUBLISHED；已过期、已拒绝或已取消报价不计入 |
| `awaitingBookingCount` | 接受后待安排预约 | Request.status = AWAITING_CUSTOMER，报价为 ACCEPTED，且无任何关联工单，等同 6.1 的 AWAITING_BOOKING；已接受报价不因有效期过去而失效 |
| `todayBookingCount` | 今日预约总量 | scheduledDate = 今天，排除 CANCELLED；维修中、完工和已取车仍计入 |
| `tomorrowBookingCount` | 明日预约总量 | scheduledDate = 明天，排除 CANCELLED；不限定为 BOOKED |
| `notCheckedInCount` | 截至今日未到店总数 | Job.stage = BOOKED 且 scheduledDate <= 今天，包含今日待到店和逾期未到店，不含未来预约 |
| `todayExpectedArrivalCount` | 今日待到店 | Job.stage = BOOKED 且 scheduledDate = 今天 |
| `overdueArrivalCount` | 逾期未到店，待确认 | Job.stage = BOOKED 且 scheduledDate < 今天；不含今天 |
| `inProgressCount` | 维修中 | Job.stage = IN_PROGRESS |
| `readyCount` | 已完工待取车 | Job.stage = READY |

保留 todayBookingCount、tomorrowBookingCount、notCheckedInCount 的原统计口径。预约总量不会因接车、维修、完工或取车而减少；取消后不再计入。未到店计数只包含仍为 BOOKED 且有预约日期的工单，并满足 `notCheckedInCount = todayExpectedArrivalCount + overdueArrivalCount`。例如今天预约 10 辆、其中 6 辆已接车，另有昨天预约的 2 辆仍未到店，则今日预约总量为 10、今日待到店为 4、逾期未到店为 2、截至今日未到店总数为 6。

维修进度两项按当前阶段统计，不受预约日期限制，因此也包含直接到店工单。COLLECTED、CANCELLED 不计入未到店或维修进度；其中 COLLECTED 仍计入对应预约日期的预约总量。

DashboardDTO 只返回汇总数字，详情复用请求、报价和工单查询接口。例如今日待到店使用 `jobs?date=今天&stage=BOOKED`，逾期未到店使用 `jobs?to=昨天&stage=BOOKED`，截至今日未到店使用 `jobs?to=今天&stage=BOOKED`。今日/明日预约总量的详情按对应 date 查询，同时使用多值 stage 筛选 BOOKED、IN_PROGRESS、READY、COLLECTED。

## 7. 计价

GarageSettingsDTO.labourRateCents 为车行当前币种每小时含税人工费（分，非负，未配置为 null，更新时省略保持不变）。新增独立 LABOUR + HOUR 明细时按车行费率快照，已配置时传入不同费率返回 409。quantityHundredths 表示显式计费小时的百分之一，不能从预计时间推算。调整费率不重算历史明细。请求明细 defaultVatRateBp 提供当前服务目录的默认税率，已保存报价按各自的明细税率计算。


工单、员工报价和公开报价共用只读 `pricing`。金额以分表示，税率以基点表示。服务端通过 `PricingCalculator` 计算，提交时忽略客户端提供的汇总金额和行税额。报价总额取保存时的快照，工单的 `finalPriceCents` 仅保留取车时确认的金额快照。

- `lineTotalCents` 为单行含税金额，`lineVatCents` 为其中的 VAT。逐行 HALF_UP 舍入后，按税率降序返回 `pricing.vatBreakdown`，包括 0% 组。已删除行不返回，取消项目不计入任何合计。列表和看板摘要省略分组。
- 工单无有效项目、缺单价或缺税率时，`priceIncomplete` 为 true，省略 `subtotalCents`、`vatTotalCents` 和 `totalCents`。`pricedItemsTotalCents` 保留所有已知含税金额，分组仅统计单价和税率均已知的行。
- `subtotalCents` 为未税小计，`vatTotalCents` 为已含税额，二者之和为 `totalCents`。以下示例包含两档税率。

```json
{
  "pricing": {
    "subtotalCents": 20000,
    "vatTotalCents": 3650,
    "totalCents": 23650,
    "pricedItemsTotalCents": 23650,
    "priceIncomplete": false,
    "vatBreakdown": [
      {"vatRateBp": 2300, "netCents": 10000, "vatCents": 2300, "grossCents": 12300},
      {"vatRateBp": 1350, "netCents": 10000, "vatCents": 1350, "grossCents": 11350}
    ]
  }
}
```

直接建单、无报价请求转单及追加工单项目时，提供 `serviceId` 会关联当前车行的启用服务。直接建单示例为 `"items": [{"serviceId": 4, "quantityHundredths": 100}]`。单位取目录值，缺省描述、税率分别取服务名称与默认 VAT。未指定单价时 FIXED 取默认价、FREE 取零，FROM 起步价仅作参考，和 QUOTE_REQUIRED 一样待确认。缺少税率或价格时工单仍未完成定价。无 serviceId 的自定义项目须填写描述。

已接受报价转单保留报价快照。目录修改不追溯历史工单。已有项目保留原 serviceId，更换服务时按原因软删除误录行或显式取消业务行，再新增项目。预计时长不计入人工费用。


含税单价以分为单位，数量以百分之一为单位，税率以基点为单位。逐行 HALF_UP 舍入。含税额为单价乘数量除以 100，净额为含税额乘 10000 除以（10000 加税率），税额为含税额减净额。报价总计按行求和。未定价保留 null，已知小计和完整总价分别返回。

## 8. 快照与数据库

请求保存提交时的联系方式和车辆描述。工单保存建单时的联系人和车辆快照。数据库快照列统一以 `_snapshot` 结尾，包括 `customer_snapshot`、`vehicle_snapshot`、`garage_snapshot`、`service_snapshot`、`user_snapshot` 及 `quote_revision.quote_snapshot`。JSONB 使用 snake_case，含 schema_version 与 snapshot_at。历史不随档案修改，API 映射为限定字段的 DTO。

- Request 的客户和车辆外键可以为空。转单回填 ID，保留提交时的两份快照。Quote 通过必填的 `request_id` 获取原始资料。创建时独立复制请求客户和车辆快照，并保存当时的车行快照。三份均必填，编辑、发布和重发链接不得隐式刷新。客户或车辆尚未建档时按已确认的提交资料生成快照。公开展示只映射允许公开的字段。
- Job 在应用本次档案修改后独立生成车行、客户、车辆三份快照。历史展示取当时的快照，跨工单检索使用稳定的档案 ID。删除、恢复、过户及解除关联都不重写快照。
- 跨表引用使用含 `garage_id` 的复合外键。下列核心外键沿用 PostgreSQL 默认的 `NO ACTION`。快照不能替代外键，删除也不会清除快照中的个人资料。

### 8.1 软删除与历史统计

- 车行、目录服务、客户、车辆、请求、报价、工单及三类单据明细统一使用可空的 `deleted_at`。NULL 表示未删除。车行删除限平台管理，不开放普通员工入口。营业时段、停业设置和字典可按外键约束物理清理。客户车辆关系用 `ended_at` 结束，阶段日志与审计日志保留。
- 普通查询、公开链接、写入、容量、看板、计价与统计均排除已删除记录和被删除父单据下的记录。按车行隔离，校验车行未删除。查报价同时检查请求，查明细同时检查所属单据。历史单据按快照展示，不因引用的目录服务停用或主数据删除而消失。
- Request Item 提交后保留，不开放独立删除。报价编辑移除的行写入删除时间，已发布历史由 §8.2 的版本记录独立保留。工单明细按 §6 的 PATCH 规则处理。同步后仅用未删除且参与计价的明细重算，校验明细版本。恢复父单不会恢复独立删除的行。
- 删除与恢复分别记录 DELETE、RESTORE，保存时间变化和操作人。统计示例：误建后删除的预约不占容量也不进取消率分母，正常取消且未删除的预约计入取消统计。
- request_item、quote_item、job_item 各使用一个 `service_snapshot` JSONB 列。目录行在首次选择服务时生成快照，手工行的 service_id 和 service_snapshot 均为空。请求转工单沿用请求行快照，已接受报价转工单沿用正式发布版本的行快照，保留原始采集时间。直接建单或新增项目时采集当时的目录值。原行编辑、目录改名、停用和删除均不刷新快照。
- 员工端三个明细 DTO 共用只读 `serviceSnapshot`，客户端传入该字段不生效。原有平铺字段 serviceName、serviceCategory、pricingType、estimatedMinutes 移入嵌套结构，名称和分类分别为 name 和 category。实际 description、quantityHundredths、unit 及报价和工单的 unitPriceCents、vatRateBp 仍独立保存。RequestItemDTO.defaultVatRateBp 仅作当前建议税率。job.estimated_minutes 继续用于整单排期。
- 历史分类统计及保养日期判定使用 `service_snapshot->>'category'`。按车行和稳定的 service_id 跟踪同一服务。下面为数据库及报价版本内的存储示例，HTTP 响应采用 camelCase。

```json
{
  "service_snapshot": {
    "schema_version": 1,
    "snapshot_at": "2026-12-30T10:00:00Z",
    "name": "Full Service",
    "category": "SERVICING",
    "pricing_type": "FIXED",
    "estimated_minutes": 90
  }
}
```
- 已接受报价转单时复制来源行的服务快照、数量、单位、单价和税率，保留 `quote_item_id`。目录删除不阻止复制。编辑无关字段不得刷新历史快照。 已接受报价转单时，将 `quote_id` 和 `quoted_revision` 同时写入工单，按该版本快照中的原行 ID 关联并复制。若版本不存在、未接受或与当前报价不符返回 409。无报价时两列均空。
- 工单进入 COLLECTED 时按 §7 同时保存未税额、VAT 和含税最终价。已删除行和取消行不参与汇总。阶段时间从 `job_status_change.changed_at` 读取。

### 8.2 操作审计

- 业务写入与审计记录共用事务。按车行校验实体归属，以 `entity_type` 和 `entity_id` 标识对象。日志只追加，业务实体删除后仍保留审计记录，不建立多态外键。
- 阶段变更同时写入阶段日志，保留必填的 `changed_by`。两类日志统一使用 `actor_type`。USER 从已验证的 Token 读取 `sub` 写入 `user_id`，并按可用声明保存姓名、角色及快照元数据。SYSTEM、无账号的 CUSTOMER 可不填用户 ID 和快照。不引入用户表，不接受客户端指定操作人。
- 正式版本是报价历史的唯一数据源。通用 audit_log 保存操作人、动作、版本号和必要变更，不再通过 REVISE 复制整单。版本无普通更新、删除或恢复接口。应用运行角色对版本表只授予 SELECT、INSERT 及必要的序列权限。
- `quote_snapshot` 使用 snake_case，保存 schema_version、snapshot_at、quote_number、revision、garage、customer、vehicle、customer_note、valid_until、currency、pricing 和有序 items。每行含原行 ID、服务 ID 和目录快照、描述、数量、单位、单价、税率、逐行税额、含税金额和顺序。pricing 含总额及 VAT 分组，与版本表金额列来自同一份计算结果。禁止保存内部备注及链接凭证。发布人身份独立保存，来自 CurrentUser 经 AuditContext 绑定的事务身份。当前开发环境仍使用 test 员工，接入令牌后由身份层提供真实员工标识。

### 8.3 目标数据库结构

开发阶段直接维护 [Flyway V1 初始化脚本](src/main/resources/db/migration/V1__init_schema.sql)，不维护旧库升级脚本。空库初始化可使用 Flyway 或[独立 PostgreSQL 脚本](GarageBirdBackend-V7.sql)，二选一。本节是全新开发库的目标 DDL，共 18 张表。两份初始化脚本均包含版本约束、禁止修改和删除的触发器及四份样例版本。同步样例时先补齐报价快照，先插入发布版本再写关联工单。未发布草稿版本为 0，历史发布记录须有可核实的版本数据，不得将未知历史补成草稿。

```sql
CREATE TABLE garage (
  last_job_sequence bigint NOT NULL DEFAULT 0 CHECK (last_job_sequence >= 0),
  id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  name varchar(160) NOT NULL,
  phone varchar(32),
  email varchar(254),
  address_line1 varchar(200),
  address_line2 varchar(200),
  city varchar(100),
  county varchar(100),
  eircode varchar(16),
  latitude numeric(9,6),
  longitude numeric(9,6),
  timezone varchar(64) NOT NULL DEFAULT 'Europe/Dublin',
  currency varchar(3) NOT NULL DEFAULT 'EUR',
  labour_rate_cents bigint CONSTRAINT ck_garage_labour_rate_nonneg CHECK (labour_rate_cents >= 0),
  max_daily_capacity integer NOT NULL DEFAULT 6,
  lead_time_hours integer NOT NULL DEFAULT 2,
  is_active boolean NOT NULL DEFAULT true,
  deleted_at timestamptz,
  created_at timestamptz NOT NULL,
  updated_at timestamptz NOT NULL
);

ALTER TABLE garage ADD CONSTRAINT ck_garage_capacity CHECK (max_daily_capacity >= 0 AND lead_time_hours >= 0);
ALTER TABLE garage ADD CONSTRAINT ck_garage_coords CHECK (
  (latitude IS NULL AND longitude IS NULL)
  OR (latitude BETWEEN -90 AND 90 AND longitude BETWEEN -180 AND 180));

CREATE TABLE garage_business_hours (
  id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  garage_id bigint NOT NULL,
  day_of_week integer NOT NULL,
  open_time time NOT NULL,
  close_time time NOT NULL,
  CONSTRAINT uq_garage_business_hours_tenant_id UNIQUE (garage_id, id),
  CONSTRAINT fk_garage_business_hours_garage FOREIGN KEY (garage_id) REFERENCES garage (id)
);

ALTER TABLE garage_business_hours ADD CONSTRAINT uq_garage_business_hours UNIQUE (garage_id, day_of_week, open_time);
ALTER TABLE garage_business_hours ADD CONSTRAINT ck_garage_business_hours CHECK (day_of_week BETWEEN 1 AND 7 AND open_time < close_time);

CREATE TABLE garage_closure (
  id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  garage_id bigint NOT NULL,
  start_date date NOT NULL,
  end_date date NOT NULL,
  reason varchar(255),
  created_at timestamptz NOT NULL,
  CONSTRAINT uq_garage_closure_tenant_id UNIQUE (garage_id, id),
  CONSTRAINT fk_garage_closure_garage FOREIGN KEY (garage_id) REFERENCES garage (id)
);

ALTER TABLE garage_closure ADD CONSTRAINT ck_garage_closure_dates CHECK (start_date <= end_date);
CREATE INDEX ix_garage_closure_dates ON garage_closure (garage_id, start_date, end_date);

CREATE TABLE garage_service (
  id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  garage_id bigint NOT NULL,
  name varchar(160) NOT NULL,
  description text,
  category varchar(40) NOT NULL DEFAULT 'OTHER',
  origin varchar(40) NOT NULL DEFAULT 'GARAGE_CUSTOM',
  pricing_type varchar(40) NOT NULL DEFAULT 'QUOTE_REQUIRED',
  default_price_cents bigint,
  default_vat_rate_bp integer,
  unit varchar(40) NOT NULL DEFAULT 'JOB',
  estimated_minutes integer,
  is_active boolean NOT NULL DEFAULT true,
  deleted_at timestamptz,
  is_visible_online boolean NOT NULL DEFAULT false,
  is_bookable_online boolean NOT NULL DEFAULT false,
  sort_order integer NOT NULL DEFAULT 0,
  created_at timestamptz NOT NULL,
  updated_at timestamptz NOT NULL,
  CONSTRAINT uq_garage_service_tenant_id UNIQUE (garage_id, id),
  CONSTRAINT fk_garage_service_garage FOREIGN KEY (garage_id) REFERENCES garage (id),
  CONSTRAINT ck_garage_service_default_price_cents_nonneg CHECK (default_price_cents >= 0),
  CONSTRAINT ck_garage_service_default_vat_rate_bp_nonneg CHECK (default_vat_rate_bp >= 0),
  CONSTRAINT ck_garage_service_estimated_minutes_nonneg CHECK (estimated_minutes >= 0)
);

ALTER TABLE garage_service ADD CONSTRAINT ck_garage_service_pricing CHECK (
  (pricing_type NOT IN ('FIXED', 'FROM') OR default_price_cents IS NOT NULL)
  AND (pricing_type <> 'FREE' OR COALESCE(default_price_cents, 0) = 0));
ALTER TABLE garage_service ADD CONSTRAINT ck_garage_service_online CHECK (
  NOT is_bookable_online OR (is_active AND is_visible_online));
CREATE INDEX ix_garage_service_catalog ON garage_service (garage_id, is_active, sort_order);

CREATE TABLE customer (
  id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  garage_id bigint NOT NULL,
  name varchar(160),
  phone varchar(32),
  email varchar(254),
  preferred_contact varchar(40),
  internal_note text,
  deleted_at timestamptz,
  created_at timestamptz NOT NULL,
  updated_at timestamptz NOT NULL,
  CONSTRAINT uq_customer_tenant_id UNIQUE (garage_id, id),
  CONSTRAINT fk_customer_garage FOREIGN KEY (garage_id) REFERENCES garage (id)
);

CREATE INDEX ix_customer_phone ON customer (garage_id, phone);
CREATE INDEX ix_customer_name ON customer (garage_id, name);

CREATE TABLE vehicle_make (
  id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  name varchar(80) NOT NULL CHECK (btrim(name) <> ''),
  icon varchar(255),
  aliases text[] NOT NULL DEFAULT '{}'
);
CREATE UNIQUE INDEX uq_vehicle_make_name ON vehicle_make (lower(name));

CREATE TABLE vehicle_model (
  id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  make_id bigint NOT NULL REFERENCES vehicle_make(id),
  name varchar(80) NOT NULL CHECK (btrim(name) <> '')
);
CREATE UNIQUE INDEX uq_vehicle_model_name ON vehicle_model (make_id, lower(name));

CREATE TABLE vehicle (
  id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  garage_id bigint NOT NULL,
  reg_number varchar(32),
  reg_number_normalized varchar(32),
  reg_country varchar(2) NOT NULL DEFAULT 'IE',
  vin varchar(17),
  make varchar(80),
  model varchar(80),
  variant varchar(80),
  year integer,
  fuel_type varchar(40),
  engine_size_cc integer,
  transmission varchar(40),
  color varchar(50),
  last_odometer_value integer,
  last_odometer_unit varchar(40),
  nct_due_date date,
  last_service_date date,
  internal_note text,
  deleted_at timestamptz,
  created_at timestamptz NOT NULL,
  updated_at timestamptz NOT NULL,
  CONSTRAINT uq_vehicle_tenant_id UNIQUE (garage_id, id),
  CONSTRAINT fk_vehicle_garage FOREIGN KEY (garage_id) REFERENCES garage (id),
  CONSTRAINT ck_vehicle_engine_size_cc_nonneg CHECK (engine_size_cc >= 0),
  CONSTRAINT ck_vehicle_last_odometer_value_nonneg CHECK (last_odometer_value >= 0)
);

CREATE UNIQUE INDEX uq_vehicle_reg ON vehicle (garage_id, reg_country, reg_number_normalized) WHERE reg_number_normalized IS NOT NULL;
CREATE UNIQUE INDEX uq_vehicle_vin ON vehicle (garage_id, vin) WHERE vin IS NOT NULL;
CREATE INDEX ix_vehicle_reg ON vehicle (garage_id, reg_number_normalized);
CREATE INDEX ix_vehicle_vin ON vehicle (garage_id, vin);
CREATE INDEX ix_vehicle_nct ON vehicle (garage_id, nct_due_date);
CREATE INDEX ix_vehicle_last_service ON vehicle (garage_id, last_service_date);
ALTER TABLE vehicle ADD CONSTRAINT ck_vehicle_odometer CHECK (
  (last_odometer_value IS NULL) = (last_odometer_unit IS NULL));

CREATE TABLE customer_vehicle (
  id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  garage_id bigint NOT NULL,
  customer_id bigint NOT NULL,
  vehicle_id bigint NOT NULL,
  relationship varchar(40) NOT NULL DEFAULT 'UNKNOWN',
  created_at timestamptz NOT NULL,
  ended_at timestamptz,
  CONSTRAINT uq_customer_vehicle_tenant_id UNIQUE (garage_id, id),
  CONSTRAINT fk_customer_vehicle_garage FOREIGN KEY (garage_id) REFERENCES garage (id),
  CONSTRAINT fk_customer_vehicle_customer FOREIGN KEY (garage_id, customer_id) REFERENCES customer (garage_id, id),
  CONSTRAINT fk_customer_vehicle_vehicle FOREIGN KEY (garage_id, vehicle_id) REFERENCES vehicle (garage_id, id)
);

CREATE UNIQUE INDEX uq_customer_vehicle_active ON customer_vehicle (garage_id, customer_id, vehicle_id) WHERE ended_at IS NULL;
CREATE INDEX ix_customer_vehicle_customer ON customer_vehicle (garage_id, customer_id, ended_at);
CREATE INDEX ix_customer_vehicle_vehicle ON customer_vehicle (garage_id, vehicle_id, ended_at);

CREATE TABLE request (
  deleted_at timestamptz,
  id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  garage_id bigint NOT NULL,
  customer_id bigint,
  vehicle_id bigint,
  request_number varchar(48) NOT NULL,
  type varchar(40) NOT NULL,
  source varchar(40) NOT NULL,
  status varchar(40) NOT NULL DEFAULT 'PENDING',
  customer_snapshot jsonb NOT NULL,
  vehicle_snapshot jsonb NOT NULL,
  contact_channel varchar(40),
  preferred_date date,
  preferred_bucket varchar(40),
  customer_note text,
  internal_note text,
  closed_at timestamptz,
  closed_reason varchar(40),
  created_at timestamptz NOT NULL,
  updated_at timestamptz NOT NULL,
  CONSTRAINT ck_request_status CHECK (status IN ('PENDING','AWAITING_CUSTOMER','CONVERTED','CLOSED')),
  CONSTRAINT ck_request_closed_reason CHECK (closed_reason IN ('DECLINED','EXPIRED','CANCELLED','DUPLICATE','SPAM','OTHER')),
  CONSTRAINT ck_request_close CHECK ((status = 'CLOSED') = (closed_at IS NOT NULL)
    AND (status = 'CLOSED') = (closed_reason IS NOT NULL)),
  CONSTRAINT ck_request_converted CHECK (status <> 'CONVERTED' OR (customer_id IS NOT NULL AND vehicle_id IS NOT NULL)),
  CONSTRAINT uq_request_tenant_id UNIQUE (garage_id, id),
  CONSTRAINT fk_request_garage FOREIGN KEY (garage_id) REFERENCES garage (id),
  CONSTRAINT fk_request_customer FOREIGN KEY (garage_id, customer_id) REFERENCES customer (garage_id, id),
  CONSTRAINT fk_request_vehicle FOREIGN KEY (garage_id, vehicle_id) REFERENCES vehicle (garage_id, id),
  CONSTRAINT ck_request_customer_snapshot_object CHECK (jsonb_typeof(customer_snapshot) = 'object'),
  CONSTRAINT ck_request_vehicle_snapshot_object CHECK (jsonb_typeof(vehicle_snapshot) = 'object')
);

ALTER TABLE request ADD CONSTRAINT uq_request_number UNIQUE (garage_id, request_number);
CREATE INDEX ix_request_inbox ON request (garage_id, status, created_at);
CREATE INDEX ix_request_customer ON request (garage_id, customer_id);
CREATE INDEX ix_request_vehicle ON request (garage_id, vehicle_id);

CREATE TABLE request_item (
  deleted_at timestamptz,
  id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  garage_id bigint NOT NULL,
  request_id bigint NOT NULL,
  service_id bigint,
  service_snapshot jsonb,
  description varchar(500) NOT NULL,
  quantity_hundredths integer NOT NULL DEFAULT 100,
  unit varchar(40),
  note text,
  sort_order integer NOT NULL DEFAULT 0,
  CONSTRAINT uq_request_item_tenant_id UNIQUE (garage_id, id),
  CONSTRAINT fk_request_item_garage FOREIGN KEY (garage_id) REFERENCES garage (id),
  CONSTRAINT fk_request_item_request FOREIGN KEY (garage_id, request_id) REFERENCES request (garage_id, id),
  CONSTRAINT fk_request_item_service FOREIGN KEY (garage_id, service_id) REFERENCES garage_service (garage_id, id),
  CONSTRAINT ck_request_item_qty CHECK (quantity_hundredths > 0)
);

CREATE INDEX ix_request_item_parent ON request_item (garage_id, request_id, sort_order);
COMMENT ON COLUMN request_item.service_snapshot IS '服务目录快照，含版本、采集时间、名称、分类、计价方式和预计分钟数。手工行为空';

CREATE TABLE quote (
  deleted_at timestamptz,
  id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  garage_id bigint NOT NULL,
  request_id bigint NOT NULL,
  quote_number varchar(48) NOT NULL,
  revision integer NOT NULL DEFAULT 0 CHECK (revision >= 0),
  status varchar(40) NOT NULL DEFAULT 'DRAFT',
  garage_snapshot jsonb NOT NULL,
  customer_snapshot jsonb NOT NULL,
  vehicle_snapshot jsonb NOT NULL,
  currency varchar(3) NOT NULL,
  subtotal_cents bigint NOT NULL DEFAULT 0,
  vat_total_cents bigint NOT NULL DEFAULT 0,
  total_cents bigint NOT NULL DEFAULT 0,
  customer_note text,
  valid_until timestamptz,
  published_at timestamptz,
  first_published_at timestamptz,
  decision_actor varchar(128),
  decision_channel varchar(40),
  decision_note text,
  cancellation_reason varchar(255),
  accepted_at timestamptz,
  declined_at timestamptz,
  public_token_hash varchar(128),
  public_token_expires_at timestamptz,
  created_at timestamptz NOT NULL,
  updated_at timestamptz NOT NULL,
  CONSTRAINT uq_quote_tenant_id UNIQUE (garage_id, id),
  CONSTRAINT ck_quote_first_revision CHECK ((revision = 0) = (first_published_at IS NULL)),
  CONSTRAINT ck_quote_snapshot_objects CHECK (
    jsonb_typeof(garage_snapshot) = 'object'
    AND jsonb_typeof(customer_snapshot) = 'object'
    AND jsonb_typeof(vehicle_snapshot) = 'object'),
  CONSTRAINT fk_quote_garage FOREIGN KEY (garage_id) REFERENCES garage (id),
  CONSTRAINT fk_quote_request FOREIGN KEY (garage_id, request_id) REFERENCES request (garage_id, id),
  CONSTRAINT ck_quote_subtotal_cents_nonneg CHECK (subtotal_cents >= 0),
  CONSTRAINT ck_quote_vat_total_cents_nonneg CHECK (vat_total_cents >= 0),
  CONSTRAINT ck_quote_total_cents_nonneg CHECK (total_cents >= 0)
);

ALTER TABLE quote ADD CONSTRAINT uq_quote_number UNIQUE (garage_id, quote_number);
CREATE UNIQUE INDEX uq_quote_request ON quote (garage_id, request_id) WHERE deleted_at IS NULL;
CREATE INDEX ix_quote_status ON quote (garage_id, status, valid_until);

CREATE TABLE quote_item (
  deleted_at timestamptz,
  id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  garage_id bigint NOT NULL,
  quote_id bigint NOT NULL,
  service_id bigint,
  service_snapshot jsonb,
  description varchar(500) NOT NULL,
  quantity_hundredths integer NOT NULL DEFAULT 100,
  unit varchar(40) NOT NULL DEFAULT 'JOB',
  unit_price_cents bigint NOT NULL,
  vat_rate_bp integer NOT NULL,
  sort_order integer NOT NULL DEFAULT 0,
  CONSTRAINT uq_quote_item_tenant_id UNIQUE (garage_id, id),
  CONSTRAINT fk_quote_item_garage FOREIGN KEY (garage_id) REFERENCES garage (id),
  CONSTRAINT fk_quote_item_quote FOREIGN KEY (garage_id, quote_id) REFERENCES quote (garage_id, id),
  CONSTRAINT fk_quote_item_service FOREIGN KEY (garage_id, service_id) REFERENCES garage_service (garage_id, id),
  CONSTRAINT ck_quote_item_qty CHECK (quantity_hundredths > 0),
  CONSTRAINT ck_quote_item_unit_price_cents_nonneg CHECK (unit_price_cents >= 0),
  CONSTRAINT ck_quote_item_vat_rate_bp_nonneg CHECK (vat_rate_bp >= 0)
);

CREATE INDEX ix_quote_item_parent ON quote_item (garage_id, quote_id, sort_order);
COMMENT ON COLUMN quote_item.service_snapshot IS '服务目录快照，含版本、采集时间、名称、分类、计价方式和预计分钟数。手工行为空';

COMMENT ON COLUMN quote.revision IS '最近一次正式发布的版本号，未发布为 0';

CREATE TABLE quote_revision (
  id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  garage_id bigint NOT NULL REFERENCES garage (id),
  quote_id bigint NOT NULL,
  revision integer NOT NULL CHECK (revision > 0),
  currency varchar(3) NOT NULL,
  subtotal_cents bigint NOT NULL CHECK (subtotal_cents >= 0),
  vat_total_cents bigint NOT NULL CHECK (vat_total_cents >= 0),
  total_cents bigint NOT NULL CHECK (total_cents >= 0),
  quote_snapshot jsonb NOT NULL,
  user_id varchar(255) NOT NULL,
  user_snapshot jsonb NOT NULL,
  published_at timestamptz NOT NULL,
  CONSTRAINT uq_quote_revision UNIQUE (garage_id, quote_id, revision),
  CONSTRAINT fk_revision_quote FOREIGN KEY (garage_id, quote_id) REFERENCES quote (garage_id, id),
  CONSTRAINT ck_revision_amounts CHECK (subtotal_cents + vat_total_cents = total_cents),
  CONSTRAINT ck_revision_payload CHECK (
    jsonb_typeof(user_snapshot) = 'object'
    AND jsonb_typeof(quote_snapshot) = 'object'
    AND quote_snapshot ?& ARRAY['schema_version','snapshot_at','quote_number','revision','garage',
                               'customer','vehicle','currency','pricing','items','valid_until']
    AND quote_snapshot->'revision' = to_jsonb(revision)
    AND quote_snapshot->>'currency' = currency
    AND (quote_snapshot->'pricing') @> jsonb_build_object('subtotal_cents',subtotal_cents,
      'vat_total_cents',vat_total_cents,'total_cents',total_cents)
    AND jsonb_typeof(quote_snapshot->'items') = 'array'
    AND jsonb_array_length(quote_snapshot->'items') > 0)
);

COMMENT ON TABLE quote_revision IS '正式发布的不可变报价版本，按报价与发布序号唯一';
COMMENT ON COLUMN quote_revision.id IS '版本记录主键';
COMMENT ON COLUMN quote_revision.garage_id IS '所属车行';
COMMENT ON COLUMN quote_revision.quote_id IS '所属报价，与车行组成复合外键';
COMMENT ON COLUMN quote_revision.revision IS '正式发布序号，从 1 开始';
COMMENT ON COLUMN quote_revision.currency IS '本版币种';
COMMENT ON COLUMN quote_revision.subtotal_cents IS '本版未税总额，分';
COMMENT ON COLUMN quote_revision.vat_total_cents IS '本版增值税总额，分';
COMMENT ON COLUMN quote_revision.total_cents IS '本版含税总额，分';
COMMENT ON COLUMN quote_revision.quote_snapshot IS '完整对客报价、定价结果及有序明细快照';
COMMENT ON COLUMN quote_revision.user_id IS '发布人身份标识，无本地用户外键';
COMMENT ON COLUMN quote_revision.user_snapshot IS '发布时的操作人快照';
COMMENT ON COLUMN quote_revision.published_at IS '本版正式发布时间';

CREATE FUNCTION prevent_quote_revision_change() RETURNS trigger LANGUAGE plpgsql AS $
BEGIN
  RAISE EXCEPTION 'Published quote revisions are immutable' USING ERRCODE = '55000';
END;
$;
CREATE TRIGGER quote_revision_immutable BEFORE UPDATE OR DELETE ON quote_revision
FOR EACH ROW EXECUTE FUNCTION prevent_quote_revision_change();

CREATE TABLE job (
  deleted_at timestamptz,
  id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  garage_id bigint NOT NULL,
  customer_id bigint NOT NULL,
  vehicle_id bigint NOT NULL,
  request_id bigint,
  quote_id bigint,
  quoted_revision integer,
  garage_snapshot jsonb NOT NULL,
  customer_snapshot jsonb NOT NULL,
  vehicle_snapshot jsonb NOT NULL,
  job_number varchar(48) NOT NULL,
  idempotency_key varchar(128),
  creation_fingerprint varchar(64),
  source varchar(40) NOT NULL,
  stage varchar(40) NOT NULL,
  scheduled_date date,
  scheduled_bucket varchar(40),
  estimated_minutes integer,
  odometer_value integer,
  odometer_unit varchar(40),
  currency varchar(3) NOT NULL,
  items_version bigint NOT NULL DEFAULT 0,
  subtotal_cents bigint,
  vat_total_cents bigint,
  final_price_cents bigint,
  customer_note text,
  internal_note text,
  cancellation_reason varchar(255),
  created_at timestamptz NOT NULL,
  updated_at timestamptz NOT NULL,
  CONSTRAINT uq_job_tenant_id UNIQUE (garage_id, id),
  CONSTRAINT fk_job_garage FOREIGN KEY (garage_id) REFERENCES garage (id),
  CONSTRAINT fk_job_customer FOREIGN KEY (garage_id, customer_id) REFERENCES customer (garage_id, id),
  CONSTRAINT fk_job_vehicle FOREIGN KEY (garage_id, vehicle_id) REFERENCES vehicle (garage_id, id),
  CONSTRAINT fk_job_request FOREIGN KEY (garage_id, request_id) REFERENCES request (garage_id, id),
  CONSTRAINT fk_job_quote FOREIGN KEY (garage_id, quote_id) REFERENCES quote (garage_id, id),
  CONSTRAINT ck_job_quote_version CHECK ((quote_id IS NULL) = (quoted_revision IS NULL)),
  CONSTRAINT fk_job_quote_revision FOREIGN KEY (garage_id, quote_id, quoted_revision)
    REFERENCES quote_revision (garage_id, quote_id, revision),
  CONSTRAINT ck_job_customer_snapshot_object CHECK (jsonb_typeof(customer_snapshot) = 'object'),
  CONSTRAINT ck_job_vehicle_snapshot_object CHECK (jsonb_typeof(vehicle_snapshot) = 'object'),
  CONSTRAINT ck_job_estimated_minutes_nonneg CHECK (estimated_minutes >= 0),
  CONSTRAINT ck_job_odometer_value_nonneg CHECK (odometer_value >= 0),
  CONSTRAINT ck_job_final_price_cents_nonneg CHECK (final_price_cents >= 0)
);

ALTER TABLE job ADD CONSTRAINT uq_job_number UNIQUE (garage_id, job_number);
CREATE UNIQUE INDEX uq_job_request ON job (request_id) WHERE request_id IS NOT NULL;
CREATE UNIQUE INDEX uq_job_quote ON job (quote_id) WHERE quote_id IS NOT NULL;
COMMENT ON COLUMN job.quoted_revision IS '建单时客户已接受的报价版本号，无报价则为空';
ALTER TABLE job ADD CONSTRAINT ck_job_odometer CHECK ((odometer_value IS NULL) = (odometer_unit IS NULL));
ALTER TABLE job ADD CONSTRAINT ck_job_booked CHECK (stage <> 'BOOKED' OR (scheduled_date IS NOT NULL AND scheduled_bucket IS NOT NULL));
CREATE INDEX ix_job_customer ON job (garage_id, customer_id, scheduled_date);
CREATE INDEX ix_job_vehicle ON job (garage_id, vehicle_id, scheduled_date);
CREATE INDEX ix_job_calendar ON job (garage_id, scheduled_date, stage);
CREATE INDEX ix_job_workshop ON job (garage_id, stage, updated_at);

CREATE TABLE job_item (
  deleted_at timestamptz,
  id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  garage_id bigint NOT NULL,
  job_id bigint NOT NULL,
  service_id bigint,
  service_snapshot jsonb,
  quote_item_id bigint,
  description varchar(500) NOT NULL,
  item_type varchar(40) NOT NULL DEFAULT 'SERVICE',
  quantity_hundredths integer NOT NULL DEFAULT 100,
  unit varchar(40) NOT NULL DEFAULT 'JOB',
  unit_price_cents bigint,
  vat_rate_bp integer,
  status varchar(40) NOT NULL DEFAULT 'PENDING',
  note text,
  sort_order integer NOT NULL DEFAULT 0,
  created_at timestamptz NOT NULL,
  updated_at timestamptz NOT NULL,
  CONSTRAINT uq_job_item_tenant_id UNIQUE (garage_id, id),
  CONSTRAINT fk_job_item_garage FOREIGN KEY (garage_id) REFERENCES garage (id),
  CONSTRAINT fk_job_item_job FOREIGN KEY (garage_id, job_id) REFERENCES job (garage_id, id),
  CONSTRAINT fk_job_item_service FOREIGN KEY (garage_id, service_id) REFERENCES garage_service (garage_id, id),
  CONSTRAINT fk_job_item_quote_item FOREIGN KEY (garage_id, quote_item_id) REFERENCES quote_item (garage_id, id),
  CONSTRAINT ck_job_item_qty CHECK (quantity_hundredths > 0),
  CONSTRAINT ck_job_item_unit_price_cents_nonneg CHECK (unit_price_cents >= 0),
  CONSTRAINT ck_job_item_vat_rate_bp_nonneg CHECK (vat_rate_bp >= 0)
);

CREATE INDEX ix_job_item_parent ON job_item (garage_id, job_id, sort_order);
COMMENT ON COLUMN job_item.service_snapshot IS '服务目录快照，含版本、采集时间、名称、分类、计价方式和预计分钟数。手工行为空';

ALTER TABLE request_item ADD CONSTRAINT ck_request_item_service_snapshot CHECK (
  (service_id IS NULL AND service_snapshot IS NULL) OR
  (service_id IS NOT NULL AND service_snapshot IS NOT NULL
    AND jsonb_typeof(service_snapshot) = 'object'
    AND service_snapshot ?& ARRAY['schema_version','snapshot_at','name','category','pricing_type','estimated_minutes']
    AND service_snapshot->'schema_version' = '1'::jsonb
    AND jsonb_typeof(service_snapshot->'snapshot_at') = 'string'
    AND jsonb_typeof(service_snapshot->'name') = 'string'
    AND jsonb_typeof(service_snapshot->'category') = 'string'
    AND jsonb_typeof(service_snapshot->'pricing_type') = 'string'
    AND jsonb_typeof(service_snapshot->'estimated_minutes') IN ('number','null'))
);

ALTER TABLE quote_item ADD CONSTRAINT ck_quote_item_service_snapshot CHECK (
  (service_id IS NULL AND service_snapshot IS NULL) OR
  (service_id IS NOT NULL AND service_snapshot IS NOT NULL
    AND jsonb_typeof(service_snapshot) = 'object'
    AND service_snapshot ?& ARRAY['schema_version','snapshot_at','name','category','pricing_type','estimated_minutes']
    AND service_snapshot->'schema_version' = '1'::jsonb
    AND jsonb_typeof(service_snapshot->'snapshot_at') = 'string'
    AND jsonb_typeof(service_snapshot->'name') = 'string'
    AND jsonb_typeof(service_snapshot->'category') = 'string'
    AND jsonb_typeof(service_snapshot->'pricing_type') = 'string'
    AND jsonb_typeof(service_snapshot->'estimated_minutes') IN ('number','null'))
);

ALTER TABLE job_item ADD CONSTRAINT ck_job_item_service_snapshot CHECK (
  (service_id IS NULL AND service_snapshot IS NULL) OR
  (service_id IS NOT NULL AND service_snapshot IS NOT NULL
    AND jsonb_typeof(service_snapshot) = 'object'
    AND service_snapshot ?& ARRAY['schema_version','snapshot_at','name','category','pricing_type','estimated_minutes']
    AND service_snapshot->'schema_version' = '1'::jsonb
    AND jsonb_typeof(service_snapshot->'snapshot_at') = 'string'
    AND jsonb_typeof(service_snapshot->'name') = 'string'
    AND jsonb_typeof(service_snapshot->'category') = 'string'
    AND jsonb_typeof(service_snapshot->'pricing_type') = 'string'
    AND jsonb_typeof(service_snapshot->'estimated_minutes') IN ('number','null'))
);

CREATE TABLE job_status_change (
  id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  garage_id bigint NOT NULL,
  job_id bigint NOT NULL,
  from_stage varchar(40),
  to_stage varchar(40) NOT NULL,
  changed_by varchar(128) NOT NULL,
  actor_type varchar(16) NOT NULL CHECK (actor_type IN ('USER','SYSTEM','CUSTOMER')),
  user_id varchar(255),
  user_snapshot jsonb,
  note text,
  changed_at timestamptz NOT NULL,
  CONSTRAINT uq_job_status_change_tenant_id UNIQUE (garage_id, id),
  CONSTRAINT fk_job_status_change_garage FOREIGN KEY (garage_id) REFERENCES garage (id),
  CONSTRAINT fk_job_status_change_job FOREIGN KEY (garage_id, job_id) REFERENCES job (garage_id, id)
);

CREATE INDEX ix_job_status_change_timeline ON job_status_change (garage_id, job_id, changed_at, id);


CREATE UNIQUE INDEX uq_job_idempotency ON job (garage_id, idempotency_key) WHERE idempotency_key IS NOT NULL;
ALTER TABLE job ADD CONSTRAINT ck_job_idempotency_pair CHECK ((idempotency_key IS NULL) = (creation_fingerprint IS NULL));
CREATE UNIQUE INDEX uq_quote_public_token ON quote (public_token_hash) WHERE public_token_hash IS NOT NULL;

ALTER TABLE job ADD CONSTRAINT ck_job_confirmed_amounts CHECK (
  num_nonnulls(subtotal_cents, vat_total_cents, final_price_cents) = 0 OR
  (num_nonnulls(subtotal_cents, vat_total_cents, final_price_cents) = 3
   AND subtotal_cents >= 0 AND vat_total_cents >= 0
   AND subtotal_cents + vat_total_cents = final_price_cents));

CREATE TABLE audit_log (
  id bigint GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  garage_id bigint NOT NULL REFERENCES garage (id),
  entity_type varchar(64) NOT NULL,
  entity_id bigint NOT NULL,
  action varchar(64) NOT NULL,
  actor_type varchar(16) NOT NULL CHECK (actor_type IN ('USER','SYSTEM','CUSTOMER')),
  user_id varchar(255),
  user_snapshot jsonb,
  changes_json jsonb,
  created_at timestamptz NOT NULL
);
CREATE INDEX ix_audit_log_entity ON audit_log (garage_id, entity_type, entity_id, created_at, id);
CREATE INDEX ix_job_status_change_stage_time ON job_status_change (garage_id, to_stage, changed_at);
```

## 9. 实体关系图

### 9.1 业务关系

图中 Request 与 Quote 的 1 对 0..1 关系仅计未删除报价。`customer_vehicle` 记录可结束的档案关系，`job` 直接关联本次送修客户和车辆。两者没有直接外键。概览省略部分指向车行的外键。工单通过 `job_item.service_id` 关联服务目录，自定义项目和独立人工项目可以不关联目录。

```mermaid
erDiagram
    direction TB
    vehicle_make ||..o{ vehicle_model : "车型建议"
    garage ||..o{ garage_business_hours : "营业时段"
    garage ||..o{ garage_closure : "停业记录"
    garage ||..o{ garage_service : "服务目录"
    garage ||..o{ audit_log : "操作审计"
    garage ||..o{ customer : "客户档案"
    garage ||..o{ vehicle : "车辆档案"
    garage ||..o{ request : "业务请求"

    customer ||..o{ customer_vehicle : "长期关联记录"
    vehicle ||..o{ customer_vehicle : "长期关联记录"

    customer |o..o{ request : "关联客户"
    vehicle |o..o{ request : "关联车辆"
    request ||..o{ request_item : "需求明细"
    garage_service |o..o{ request_item : "目录服务"

    request ||..o| quote : "报价"
    quote ||..o{ quote_item : "当前报价明细"
    garage ||..o{ quote_revision : "所属车行"
    quote ||..o{ quote_revision : "正式发布历史"
    quote_revision |o..o| job : "建单使用的已接受版本"
    garage_service |o..o{ quote_item : "目录服务"

    request |o..o| job : "转为工单"
    quote |o..o| job : "用于建单"
    customer ||..o{ job : "本次送修客户"
    vehicle ||..o{ job : "本次维修车辆"
    job ||..o{ job_item : "维修明细"
    job ||..o{ job_status_change : "阶段日志"
    garage_service |o..o{ job_item : "目录服务"
    quote_item |o..o{ job_item : "来源报价明细"
```

### 9.2 完整表结构与外键

- 新增按小时收费的独立人工项目时，车行设置 `garage.labour_rate_cents` 提供默认单价。工单将单价保存到 `job_item.unit_price_cents`，费率变更不影响历史明细。
- 对于 `LABOUR` 且单位为 `HOUR` 的项目，`quantity_hundredths = 150` 表示计费 1.5 小时。`job.estimated_minutes` 只用于排程。
- 每个项目使用自己的 `vat_rate_bp`。API 按行计算 `lineVatCents`，再按税率汇总为 `pricing.vatBreakdown`。当前明细表不重复存储这两个结果，正式版本 JSON 保留发布时的计算结果。

```mermaid
erDiagram
    direction TB
    vehicle_make ||..o{ vehicle_model : "车型建议"

    garage ||..o{ garage_business_hours : "营业时段"
    garage ||..o{ garage_closure : "停业记录"
    garage ||..o{ garage_service : "服务目录"
    garage ||..o{ audit_log : "操作审计"
    garage ||..o{ customer : "客户档案"
    garage ||..o{ vehicle : "车辆档案"
    garage ||..o{ customer_vehicle : "所属车行"
    garage ||..o{ request : "业务请求"
    garage ||..o{ request_item : "所属车行"
    garage ||..o{ quote : "所属车行"
    garage ||..o{ quote_item : "所属车行"
    garage ||..o{ job : "所属车行"
    garage ||..o{ job_item : "所属车行"
    garage ||..o{ job_status_change : "所属车行"

    customer ||..o{ customer_vehicle : "关联客户"
    vehicle ||..o{ customer_vehicle : "关联车辆"
    customer |o..o{ request : "关联客户"
    vehicle |o..o{ request : "关联车辆"
    request ||..o{ request_item : "需求明细"
    garage_service |o..o{ request_item : "目录服务"
    request ||..o| quote : "报价"
    quote ||..o{ quote_item : "当前报价明细"
    garage ||..o{ quote_revision : "所属车行"
    quote ||..o{ quote_revision : "正式发布历史"
    quote_revision |o..o| job : "建单使用的已接受版本"
    garage_service |o..o{ quote_item : "目录服务"
    customer ||..o{ job : "本次送修客户"
    vehicle ||..o{ job : "本次维修车辆"
    request |o..o| job : "转为工单"
    quote |o..o| job : "用于建单"
    job ||..o{ job_item : "维修明细"
    garage_service |o..o{ job_item : "目录服务"
    quote_item |o..o{ job_item : "来源报价明细"
    job ||..o{ job_status_change : "阶段日志"

    garage {
        bigint last_job_sequence
        bigint id PK "数据库自增主键"
        varchar name
        varchar phone
        varchar email
        varchar address_line1
        varchar address_line2
        varchar city
        varchar county
        varchar eircode
        numeric latitude
        numeric longitude
        varchar timezone
        varchar currency
        bigint labour_rate_cents "每小时含税人工费，分，可空"
        integer max_daily_capacity
        integer lead_time_hours
        boolean is_active
        timestamptz deleted_at "新增：车行删除时间"
        timestamptz created_at
        timestamptz updated_at
    }

    garage_business_hours {
        bigint id PK "数据库自增主键"
        bigint garage_id FK
        integer day_of_week
        time open_time
        time close_time
    }

    garage_closure {
        bigint id PK "数据库自增主键"
        bigint garage_id FK
        date start_date
        date end_date
        varchar reason
        timestamptz created_at
    }

    garage_service {
        bigint id PK "数据库自增主键"
        bigint garage_id FK
        varchar name
        text description
        varchar category
        varchar origin
        varchar pricing_type
        bigint default_price_cents
        integer default_vat_rate_bp
        varchar unit
        integer estimated_minutes
        boolean is_active
        timestamptz deleted_at "新增：目录服务删除时间"
        boolean is_visible_online
        boolean is_bookable_online
        integer sort_order
        timestamptz created_at
        timestamptz updated_at
    }

    customer {
        bigint id PK "数据库自增主键"
        bigint garage_id FK
        varchar name
        varchar phone
        varchar email
        varchar preferred_contact
        text internal_note
        timestamptz deleted_at "调整：客户软删除时间"
        timestamptz created_at
        timestamptz updated_at
    }

    vehicle_make {
        bigint id PK "数据库自增主键"
        varchar name
        varchar icon
        text_array aliases
    }
    vehicle_model {
        bigint id PK "数据库自增主键"
        bigint make_id FK
        varchar name
    }
    vehicle {
        bigint id PK "数据库自增主键"
        bigint garage_id FK
        varchar reg_number
        varchar reg_number_normalized
        varchar reg_country
        varchar vin
        varchar make
        varchar model
        varchar variant
        integer year
        varchar fuel_type
        integer engine_size_cc
        varchar transmission
        varchar color
        integer last_odometer_value
        varchar last_odometer_unit
        date nct_due_date
        date last_service_date
        text internal_note
        timestamptz deleted_at "新增：车辆删除时间，保留维修历史"
        timestamptz created_at
        timestamptz updated_at
    }

    customer_vehicle {
        bigint id PK "数据库自增主键"
        bigint garage_id FK
        bigint customer_id FK
        bigint vehicle_id FK
        varchar relationship
        timestamptz created_at
        timestamptz ended_at
    }

    request {
        timestamptz deleted_at "新增：软删除时间，空表示未删除"
        bigint id PK "数据库自增主键"
        bigint garage_id FK
        bigint customer_id FK
        bigint vehicle_id FK
        varchar request_number
        varchar type
        varchar source
        varchar status
        jsonb customer_snapshot
        jsonb vehicle_snapshot
        varchar contact_channel
        date preferred_date
        varchar preferred_bucket
        text customer_note
        text internal_note
        timestamptz closed_at
        varchar closed_reason
        timestamptz created_at
        timestamptz updated_at
    }

    request_item {
        timestamptz deleted_at "新增：软删除时间，空表示未删除"
        bigint id PK "数据库自增主键"
        bigint garage_id FK
        bigint request_id FK
        bigint service_id FK
        jsonb service_snapshot "服务目录快照，含名称、分类、计价方式、预计分钟数及采集信息，手工行可空"
        varchar description
        integer quantity_hundredths
        varchar unit "新增：提交需求时的计量单位快照"
        text note
        integer sort_order
    }

    quote {
        timestamptz deleted_at "新增：软删除时间，空表示未删除"
        bigint id PK "数据库自增主键"
        bigint garage_id FK
        bigint request_id FK
        varchar quote_number
        integer revision "新增：最近正式发布版本号，未发布为 0"
        varchar status
        jsonb garage_snapshot "新增：车行信息快照"
        jsonb customer_snapshot "新增：客户信息快照"
        jsonb vehicle_snapshot "新增：车辆信息快照"
        varchar currency
        bigint subtotal_cents
        bigint vat_total_cents
        bigint total_cents
        text customer_note
        timestamptz valid_until
        timestamptz published_at
        timestamptz first_published_at
        varchar decision_actor
        varchar decision_channel
        text decision_note
        varchar cancellation_reason
        timestamptz accepted_at
        timestamptz declined_at
        varchar public_token_hash
        timestamptz public_token_expires_at
        timestamptz created_at
        timestamptz updated_at
    }

    quote_revision {
        bigint id PK "数据库自增主键"
        bigint garage_id FK "新增：所属车行"
        bigint quote_id FK "新增：所属报价，与车行组成复合外键"
        integer revision "新增：正式发布序号，从 1 开始"
        varchar currency "新增：本版币种"
        bigint subtotal_cents "新增：本版未税总额，分"
        bigint vat_total_cents "新增：本版增值税总额，分"
        bigint total_cents "新增：本版含税总额，分"
        jsonb quote_snapshot "新增：完整对客报价、定价结果及有序明细快照"
        varchar user_id "新增：发布人身份标识，无本地用户外键"
        jsonb user_snapshot "新增：发布时的操作人快照"
        timestamptz published_at "新增：本版正式发布时间"
    }

    quote_item {
        timestamptz deleted_at "新增：软删除时间，空表示未删除"
        bigint id PK "数据库自增主键"
        bigint garage_id FK
        bigint quote_id FK
        bigint service_id FK
        jsonb service_snapshot "服务目录快照，含名称、分类、计价方式、预计分钟数及采集信息，手工行可空"
        varchar description
        integer quantity_hundredths
        varchar unit
        bigint unit_price_cents
        integer vat_rate_bp
        integer sort_order
    }


    job {
        timestamptz deleted_at "新增：软删除时间，空表示未删除"
        bigint id PK "数据库自增主键"
        bigint garage_id FK
        bigint customer_id FK
        bigint vehicle_id FK
        bigint request_id FK
        bigint quote_id FK
        integer quoted_revision FK "新增：客户接受的报价版本号，无报价为空"
        jsonb garage_snapshot "新增：车行信息快照"
        jsonb customer_snapshot
        jsonb vehicle_snapshot
        varchar job_number
        varchar idempotency_key
        varchar creation_fingerprint
        varchar source
        varchar stage
        date scheduled_date
        varchar scheduled_bucket
        integer estimated_minutes
        integer odometer_value
        varchar odometer_unit
        varchar currency
        bigint items_version
        bigint subtotal_cents "新增：最终未税金额，分，未确认时为空"
        bigint vat_total_cents "新增：最终增值税额，分，未确认时为空"
        bigint final_price_cents
        text customer_note
        text internal_note
        varchar cancellation_reason
        timestamptz created_at
        timestamptz updated_at
    }

    job_item {
        timestamptz deleted_at "新增：软删除时间，空表示未删除"
        bigint id PK "数据库自增主键"
        bigint garage_id FK
        bigint job_id FK
        bigint service_id FK
        jsonb service_snapshot "服务目录快照，含名称、分类、计价方式、预计分钟数及采集信息，手工行可空"
        bigint quote_item_id FK
        varchar description
        varchar item_type
        integer quantity_hundredths
        varchar unit
        bigint unit_price_cents "工单含税单价快照，分"
        integer vat_rate_bp "本行税率，基点"
        varchar status
        text note
        integer sort_order
        timestamptz created_at
        timestamptz updated_at
    }

    job_status_change {
        bigint id PK "数据库自增主键"
        bigint garage_id FK
        bigint job_id FK
        varchar from_stage
        varchar to_stage
        varchar changed_by
        varchar actor_type "新增：操作来源，USER、SYSTEM、CUSTOMER"
        varchar user_id "新增：已验证令牌中的用户标识，无外键，可空"
        jsonb user_snapshot "新增：操作时的用户信息快照，可空"
        text note
        timestamptz changed_at
    }

    audit_log {
        bigint id PK "数据库自增主键"
        bigint garage_id FK "新增：所属车行"
        varchar entity_type "新增：业务实体类型"
        bigint entity_id "新增：业务记录标识，无外键"
        varchar action "新增：操作类型"
        varchar actor_type "新增：操作来源，USER、SYSTEM、CUSTOMER"
        varchar user_id "新增：已验证令牌中的用户标识，无外键，可空"
        jsonb user_snapshot "新增：操作时的用户信息快照，可空"
        jsonb changes_json "新增：业务变更及相关版本号，可空"
        timestamptz created_at "新增：操作发生时间"
    }
```
