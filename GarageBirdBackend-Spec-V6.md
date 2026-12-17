# Garage Bird Backend — MVP Specification V6

**基线：2026-12-17 · Ireland-first · Spring Boot / Hibernate · 14 张业务表 · 44 个 Endpoint · 32 个顶层 DTO + 8 个子结构**

本文件是开发实施及验收的唯一新基线，替代 V5 的全部设计。当前为开发阶段，不要求数据、数据库 schema、旧 DTO 或旧 API 兼容；允许重建明确确认的本地 dev/test 数据库，删除旧的未发布 migration 后重新建立初始 schema。不得操作生产/共享数据库或未经确认的数据，不得覆盖用户未提交的代码。本文是设计与开发指令，不代表仓库已经完成实现。

## 1. Codex 实施规则

1. 检查仓库 AGENTS.md、pom.xml、现有 package、Java/Spring/Hibernate 版本、认证、数据库和测试及 git status；沿用现有框架与依赖。在独立分支 refactor/api-v2 实施。
2. 依据第 4 节重构 Entity / Enum / schema；清理废弃类、Repository、Mapper、配置和测试。开发数据库仅在确认是本地可丢弃环境后重建。
3. 实现第 12 节 DTO 与全部 Endpoint；所有顶层 DTO 及嵌套 DTO 名称以 DTO 结尾；根据 Java 版本选择 record/class。
4. 保留实体和契约边界、租户隔离、状态机、事务、历史快照。禁止直接反序列化或返回 Entity，禁止无类型 Map 替代 API 契约。
5. 先完成编译及单元/数据库测试，再实现业务 Service、Controller 和集成测试。最后报告文件差异、迁移或重建策略、真实测试结果、未完成事项。

## 2. 范围及核心原则

- GARAGE 是租户。CUSTOMER 与 VEHICLE 独立存在，多对多长期关联；一次送修联系人不自动成为 OWNER。
- REQUEST 是原始咨询/未确认预约申请；无需注册或现有客户/车档。未转化请求不自动建档。
- QUOTE 是属于 REQUEST 的价格承诺，版本化。发布报价只生成可由员工人工分享的安全链接；接受价格不等于预约确认，不创建 JOB 或档案。
- JOB 是正式预约或实际到店维修；每个工单恰好一名主要联系人和一辆车。确认时匹配或新建档案，保存历史快照。
- GARAGE_SERVICE 是目录模板；REQUEST_ITEM、QUOTE_ITEM、JOB_ITEM 是分别独立的需求、报价和实际维修条目。允许自定义项目且不自动加入服务目录。
- 预约只使用日期、上午/下午/不限时段；不精确分配工位。生命周期由 JOB_STATUS_CHANGE 记录。Dashboard 从现有资源派生。
- 不设计 SMS、自动通知、提醒配置、营销发送、发送队列、供应商回执或任何相关模块；联系客户由员工自行完成。保留电话、邮件、NCT 日期和保养日期等基础业务信息。
- 不设计 TASK、APPOINTMENT、GARAGE_BAY、INVOICE、PAYMENT、库存、复杂排班、平台统一客户账户。员工认证及租户身份沿用现有机制；没有可用机制时不得暴露无鉴权员工 API，列为上线阻碍。

## 3. 数据库命名与字段约定

使用 snake_case，实体 Java 属性 camelCase。逻辑型 BIGINT=Long，INT=Integer，STRING=String，TEXT=String，BOOLEAN=Boolean/boolean，DATE=LocalDate，TIME=LocalTime，INSTANT=Instant，DECIMAL=BigDecimal，JSON=结构化 JSON。实际 SQL 类型与 ID 生成应匹配当前数据库。时间 UTC 存储，按 GARAGE.timezone 转换；预约日期与营业时间是当地民用日期/时间。金额使用 BIGINT cents，税率 INT basis points，数量 INT hundredths（100=1）。舍入见第 7 节。历史和档案未知值使用 NULL，不用空字符串或 0 代替。默认值需在迁移及构造/服务逻辑一致。JSON 在 DB 中必须是对象，非任意字符串；优先沿用已有 JSON 映射技术，若 Hibernate/DB 不支持原生 JSON，则显式 converter + JSON 验证。禁止双重 JSON 编码。

以下 ER 与字段表是同一份逻辑 schema；空值/默认值、组合唯一键和 FK 约束以字段表及第 5 节为准。若项目使用保留字冲突的物理表名，可用一致前缀，不改变实体语义。

## 4. 完整 Mermaid ER

```mermaid
erDiagram
    GARAGE ||--o{ GARAGE_BUSINESS_HOURS : garage_id
    GARAGE ||--o{ GARAGE_CLOSURE : garage_id
    GARAGE ||--o{ GARAGE_SERVICE : garage_id
    GARAGE ||--o{ CUSTOMER : garage_id
    GARAGE ||--o{ VEHICLE : garage_id
    GARAGE ||--o{ CUSTOMER_VEHICLE : garage_id
    CUSTOMER ||--o{ CUSTOMER_VEHICLE : customer_id
    VEHICLE ||--o{ CUSTOMER_VEHICLE : vehicle_id
    GARAGE ||--o{ REQUEST : garage_id
    CUSTOMER o|--o{ REQUEST : customer_id
    VEHICLE o|--o{ REQUEST : vehicle_id
    GARAGE ||--o{ REQUEST_ITEM : garage_id
    REQUEST ||--o{ REQUEST_ITEM : request_id
    GARAGE_SERVICE o|--o{ REQUEST_ITEM : service_id
    GARAGE ||--o{ QUOTE : garage_id
    REQUEST ||--o{ QUOTE : request_id
    GARAGE ||--o{ QUOTE_ITEM : garage_id
    QUOTE ||--o{ QUOTE_ITEM : quote_id
    GARAGE_SERVICE o|--o{ QUOTE_ITEM : service_id
    GARAGE ||--o{ JOB : garage_id
    CUSTOMER ||--o{ JOB : customer_id
    VEHICLE ||--o{ JOB : vehicle_id
    REQUEST o|--o| JOB : request_id
    QUOTE o|--o| JOB : quote_id
    GARAGE ||--o{ JOB_ITEM : garage_id
    JOB ||--o{ JOB_ITEM : job_id
    GARAGE_SERVICE o|--o{ JOB_ITEM : service_id
    QUOTE_ITEM o|--o{ JOB_ITEM : quote_item_id
    GARAGE ||--o{ JOB_STATUS_CHANGE : garage_id
    JOB ||--o{ JOB_STATUS_CHANGE : job_id

    GARAGE {
        bigint id PK "N"
        string name "N"
        string phone "Y"
        string email "Y"
        string address_line1 "Y"
        string address_line2 "Y"
        string city "Y"
        string county "Y"
        string eircode "Y"
        decimal latitude "Y"
        decimal longitude "Y"
        string timezone "N=Europe/Dublin"
        string currency "N=EUR"
        int max_daily_capacity "N=6"
        int lead_time_hours "N=2"
        boolean is_active "N=true"
        instant created_at "N"
        instant updated_at "N"
    }

    GARAGE_BUSINESS_HOURS {
        bigint id PK "N"
        bigint garage_id FK "N"
        int day_of_week "N"
        time open_time "N"
        time close_time "N"
    }

    GARAGE_CLOSURE {
        bigint id PK "N"
        bigint garage_id FK "N"
        date start_date "N"
        date end_date "N"
        string reason "Y"
        instant created_at "N"
    }

    GARAGE_SERVICE {
        bigint id PK "N"
        bigint garage_id FK "N"
        string name "N"
        text description "Y"
        enum category "N=OTHER"
        enum origin "N=GARAGE_CUSTOM"
        enum pricing_type "N=QUOTE_REQUIRED"
        bigint default_price_cents "Y"
        int default_vat_rate_bp "Y"
        enum unit "N=JOB"
        int estimated_minutes "Y"
        boolean is_active "N=true"
        boolean is_visible_online "N=false"
        boolean is_bookable_online "N=false"
        int sort_order "N=0"
        instant created_at "N"
        instant updated_at "N"
    }

    CUSTOMER {
        bigint id PK "N"
        bigint garage_id FK "N"
        string name "Y"
        string phone "Y"
        string email "Y"
        enum preferred_contact "Y"
        text internal_note "Y"
        instant archived_at "Y"
        instant created_at "N"
        instant updated_at "N"
    }

    VEHICLE {
        bigint id PK "N"
        bigint garage_id FK "N"
        string reg_number "Y"
        string reg_number_normalized "Y"
        string reg_country "N=IE"
        string vin "Y"
        string make "Y"
        string model "Y"
        string variant "Y"
        int year "Y"
        enum fuel_type "Y"
        int engine_size_cc "Y"
        enum transmission "Y"
        string color "Y"
        int last_odometer_value "Y"
        enum last_odometer_unit "Y"
        date nct_due_date "Y"
        date last_service_date "Y"
        text internal_note "Y"
        instant created_at "N"
        instant updated_at "N"
    }

    CUSTOMER_VEHICLE {
        bigint id PK "N"
        bigint garage_id FK "N"
        bigint customer_id FK "N"
        bigint vehicle_id FK "N"
        enum relationship "N=UNKNOWN"
        instant created_at "N"
        instant ended_at "Y"
    }

    REQUEST {
        bigint id PK "N"
        bigint garage_id FK "N"
        bigint customer_id FK "Y"
        bigint vehicle_id FK "Y"
        string request_number "N"
        enum type "N"
        enum source "N"
        enum status "N=PENDING"
        json customer_snapshot_json "N"
        json vehicle_snapshot_json "N"
        enum contact_channel "Y"
        date preferred_date "Y"
        enum preferred_bucket "Y"
        text customer_note "Y"
        text internal_note "Y"
        instant reviewed_at "Y"
        instant closed_at "Y"
        enum closed_reason "Y"
        instant created_at "N"
        instant updated_at "N"
    }

    REQUEST_ITEM {
        bigint id PK "N"
        bigint garage_id FK "N"
        bigint request_id FK "N"
        bigint service_id FK "Y"
        string description "N"
        int quantity_hundredths "N=100"
        text note "Y"
        int sort_order "N=0"
    }

    QUOTE {
        bigint id PK "N"
        bigint garage_id FK "N"
        bigint request_id FK "N"
        string quote_number "N"
        int version "N=1"
        enum status "N=DRAFT"
        string currency "N"
        bigint subtotal_cents "N=0"
        bigint vat_total_cents "N=0"
        bigint total_cents "N=0"
        text customer_note "Y"
        instant valid_until "Y"
        instant published_at "Y"
        instant accepted_at "Y"
        instant declined_at "Y"
        string decision_actor "Y"
        enum decision_channel "Y"
        text decision_note "Y"
        string cancellation_reason "Y"
        string public_token_hash "Y"
        instant public_token_expires_at "Y"
        instant created_at "N"
        instant updated_at "N"
    }

    QUOTE_ITEM {
        bigint id PK "N"
        bigint garage_id FK "N"
        bigint quote_id FK "N"
        bigint service_id FK "Y"
        string description "N"
        int quantity_hundredths "N=100"
        enum unit "N=JOB"
        bigint unit_price_cents "N"
        int vat_rate_bp "N"
        int sort_order "N=0"
    }

    JOB {
        bigint id PK "N"
        bigint garage_id FK "N"
        bigint customer_id FK "N"
        bigint vehicle_id FK "N"
        bigint request_id FK "Y"
        bigint quote_id FK "Y"
        json customer_snapshot_json "N"
        json vehicle_snapshot_json "N"
        string job_number "N"
        string idempotency_key "Y"
        string creation_fingerprint "Y"
        enum source "N"
        enum stage "N"
        enum hold_reason "Y"
        date scheduled_date "Y"
        enum scheduled_bucket "Y"
        int estimated_minutes "Y"
        int odometer_value "Y"
        enum odometer_unit "Y"
        string currency "N"
        bigint final_price_cents "Y"
        text customer_note "Y"
        text internal_note "Y"
        string cancellation_reason "Y"
        instant created_at "N"
        instant updated_at "N"
    }

    JOB_ITEM {
        bigint id PK "N"
        bigint garage_id FK "N"
        bigint job_id FK "N"
        bigint service_id FK "Y"
        bigint quote_item_id FK "Y"
        string description "N"
        enum item_type "N=SERVICE"
        int quantity_hundredths "N=100"
        enum unit "N=JOB"
        bigint unit_price_cents "Y"
        int vat_rate_bp "Y"
        enum status "N=PENDING"
        text note "Y"
        int sort_order "N=0"
        instant created_at "N"
        instant updated_at "N"
    }

    JOB_STATUS_CHANGE {
        bigint id PK "N"
        bigint garage_id FK "N"
        bigint job_id FK "N"
        enum from_stage "Y"
        enum to_stage "N"
        string changed_by "N"
        text note "Y"
        instant changed_at "N"
    }

```

### 4.1 完整字段字典

N=NOT NULL；Y=nullable；N=value=非空且有默认值。ID、时间、编号由服务生成。枚举在下一节定义。

#### 01. GARAGE — `GarageEntity`

| 字段 | 类型 | 可空/默认 | 说明 |
|---|---|---|---|
| `id` | `BIGINT` | `N` | PK |
| `name` | `STRING(160)` | `N` | 修车行名称 |
| `phone` | `STRING(32)` | `Y` | E.164 联系电话 |
| `email` | `STRING(254)` | `Y` | 业务邮箱 |
| `address_line1` | `STRING(200)` | `Y` | 地址 |
| `address_line2` | `STRING(200)` | `Y` | 补充地址 |
| `city` | `STRING(100)` | `Y` | 城市 |
| `county` | `STRING(100)` | `Y` | County |
| `eircode` | `STRING(16)` | `Y` | 邮编 |
| `latitude` | `DECIMAL(9,6)` | `Y` | 纬度 |
| `longitude` | `DECIMAL(9,6)` | `Y` | 经度 |
| `timezone` | `STRING(64)` | `N=Europe/Dublin` | IANA 时区 |
| `currency` | `STRING(3)` | `N=EUR` | ISO 币种 |
| `max_daily_capacity` | `INT` | `N=6` | 每日确认预约数量 |
| `lead_time_hours` | `INT` | `N=2` | 网站最短提前时间 |
| `is_active` | `BOOLEAN` | `N=true` | 是否营业/可接单 |
| `created_at` | `INSTANT` | `N` | 创建时间 |
| `updated_at` | `INSTANT` | `N` | 更新时间 |

#### 02. GARAGE_BUSINESS_HOURS — `GarageBusinessHoursEntity`

| 字段 | 类型 | 可空/默认 | 说明 |
|---|---|---|---|
| `id` | `BIGINT` | `N` | PK |
| `garage_id` | `BIGINT` | `N` | FK GARAGE |
| `day_of_week` | `INT` | `N` | ISO 1–7 |
| `open_time` | `TIME` | `N` | 营业开始 |
| `close_time` | `TIME` | `N` | 营业结束 |

#### 03. GARAGE_CLOSURE — `GarageClosureEntity`

| 字段 | 类型 | 可空/默认 | 说明 |
|---|---|---|---|
| `id` | `BIGINT` | `N` | PK |
| `garage_id` | `BIGINT` | `N` | FK GARAGE |
| `start_date` | `DATE` | `N` | 关闭日期含起日 |
| `end_date` | `DATE` | `N` | 含结束日 |
| `reason` | `STRING(255)` | `Y` | 原因 |
| `created_at` | `INSTANT` | `N` | 创建时间 |

#### 04. GARAGE_SERVICE — `GarageServiceEntity`

| 字段 | 类型 | 可空/默认 | 说明 |
|---|---|---|---|
| `id` | `BIGINT` | `N` | PK |
| `garage_id` | `BIGINT` | `N` | FK GARAGE |
| `name` | `STRING(160)` | `N` | 目录名称 |
| `description` | `TEXT` | `Y` | 描述 |
| `category` | `ENUM` | `N=OTHER` | ServiceCategory |
| `origin` | `ENUM` | `N=GARAGE_CUSTOM` | ServiceOrigin |
| `pricing_type` | `ENUM` | `N=QUOTE_REQUIRED` | PricingType |
| `default_price_cents` | `BIGINT` | `Y` | 含税目录价格 |
| `default_vat_rate_bp` | `INT` | `Y` | 默认税率 |
| `unit` | `ENUM` | `N=JOB` | ItemUnit |
| `estimated_minutes` | `INT` | `Y` | 默认工作量 |
| `is_active` | `BOOLEAN` | `N=true` | 有效 |
| `is_visible_online` | `BOOLEAN` | `N=false` | 网站显示 |
| `is_bookable_online` | `BOOLEAN` | `N=false` | 可在线申请预约 |
| `sort_order` | `INT` | `N=0` | 排序 |
| `created_at` | `INSTANT` | `N` | 创建时间 |
| `updated_at` | `INSTANT` | `N` | 更新时间 |

#### 05. CUSTOMER — `CustomerEntity`

| 字段 | 类型 | 可空/默认 | 说明 |
|---|---|---|---|
| `id` | `BIGINT` | `N` | PK |
| `garage_id` | `BIGINT` | `N` | FK GARAGE |
| `name` | `STRING(160)` | `Y` | 姓名 |
| `phone` | `STRING(32)` | `Y` | E.164 电话，非全局唯一 |
| `email` | `STRING(254)` | `Y` | 邮箱 |
| `preferred_contact` | `ENUM` | `Y` | ContactChannel |
| `internal_note` | `TEXT` | `Y` | 内部备注 |
| `archived_at` | `INSTANT` | `Y` | 归档时间 |
| `created_at` | `INSTANT` | `N` | 创建时间 |
| `updated_at` | `INSTANT` | `N` | 更新时间 |

#### 06. VEHICLE — `VehicleEntity`

| 字段 | 类型 | 可空/默认 | 说明 |
|---|---|---|---|
| `id` | `BIGINT` | `N` | PK |
| `garage_id` | `BIGINT` | `N` | FK GARAGE |
| `reg_number` | `STRING(32)` | `Y` | 展示车牌 |
| `reg_number_normalized` | `STRING(32)` | `Y` | 标准化车牌 |
| `reg_country` | `STRING(2)` | `N=IE` | ISO 国家代码 |
| `vin` | `STRING(17)` | `Y` | 车辆识别码 |
| `make` | `STRING(80)` | `Y` | 品牌 |
| `model` | `STRING(80)` | `Y` | 型号 |
| `variant` | `STRING(80)` | `Y` | 版本 |
| `year` | `INT` | `Y` | 年份 |
| `fuel_type` | `ENUM` | `Y` | FuelType |
| `engine_size_cc` | `INT` | `Y` | 排量 cc |
| `transmission` | `ENUM` | `Y` | Transmission |
| `color` | `STRING(50)` | `Y` | 颜色 |
| `last_odometer_value` | `INT` | `Y` | 最近已知里程 |
| `last_odometer_unit` | `ENUM` | `Y` | OdometerUnit |
| `nct_due_date` | `DATE` | `Y` | 爱尔兰 NCT 到期 |
| `last_service_date` | `DATE` | `Y` | 最后已知保养日期 |
| `internal_note` | `TEXT` | `Y` | 内部备注 |
| `created_at` | `INSTANT` | `N` | 创建时间 |
| `updated_at` | `INSTANT` | `N` | 更新时间 |

#### 07. CUSTOMER_VEHICLE — `CustomerVehicleEntity`

| 字段 | 类型 | 可空/默认 | 说明 |
|---|---|---|---|
| `id` | `BIGINT` | `N` | PK |
| `garage_id` | `BIGINT` | `N` | FK GARAGE |
| `customer_id` | `BIGINT` | `N` | FK CUSTOMER |
| `vehicle_id` | `BIGINT` | `N` | FK VEHICLE |
| `relationship` | `ENUM` | `N=UNKNOWN` | VehicleRelationship |
| `created_at` | `INSTANT` | `N` | 关联创建 |
| `ended_at` | `INSTANT` | `Y` | 关联终止 |

#### 08. REQUEST — `RequestEntity`

| 字段 | 类型 | 可空/默认 | 说明 |
|---|---|---|---|
| `id` | `BIGINT` | `N` | PK |
| `garage_id` | `BIGINT` | `N` | FK GARAGE |
| `customer_id` | `BIGINT` | `Y` | FK CUSTOMER 已有档案/确认后关联 |
| `vehicle_id` | `BIGINT` | `Y` | FK VEHICLE 已有档案/确认后关联 |
| `request_number` | `STRING(48)` | `N` | 租户内编号 |
| `type` | `ENUM` | `N` | RequestType |
| `source` | `ENUM` | `N` | RequestSource |
| `status` | `ENUM` | `N=PENDING` | RequestStatus |
| `customer_snapshot_json` | `JSON` | `N` | 原始提交客户信息 |
| `vehicle_snapshot_json` | `JSON` | `N` | 原始提交车辆信息 |
| `contact_channel` | `ENUM` | `Y` | ContactChannel |
| `preferred_date` | `DATE` | `Y` | 期望到店日期，非确认日期 |
| `preferred_bucket` | `ENUM` | `Y` | BookingBucket |
| `customer_note` | `TEXT` | `Y` | 客户描述 |
| `internal_note` | `TEXT` | `Y` | 内部备注 |
| `reviewed_at` | `INSTANT` | `Y` | 首次处理时间 |
| `closed_at` | `INSTANT` | `Y` | 关闭时间 |
| `closed_reason` | `ENUM` | `Y` | RequestClosedReason |
| `created_at` | `INSTANT` | `N` | 创建时间 |
| `updated_at` | `INSTANT` | `N` | 更新时间 |

#### 09. REQUEST_ITEM — `RequestItemEntity`

| 字段 | 类型 | 可空/默认 | 说明 |
|---|---|---|---|
| `id` | `BIGINT` | `N` | PK |
| `garage_id` | `BIGINT` | `N` | FK GARAGE 租户约束 |
| `request_id` | `BIGINT` | `N` | FK REQUEST |
| `service_id` | `BIGINT` | `Y` | FK GARAGE_SERVICE |
| `description` | `STRING(500)` | `N` | 需求快照 |
| `quantity_hundredths` | `INT` | `N=100` | 数量 |
| `note` | `TEXT` | `Y` | 补充描述 |
| `sort_order` | `INT` | `N=0` | 顺序 |

#### 10. QUOTE — `QuoteEntity`

| 字段 | 类型 | 可空/默认 | 说明 |
|---|---|---|---|
| `id` | `BIGINT` | `N` | PK |
| `garage_id` | `BIGINT` | `N` | FK GARAGE |
| `request_id` | `BIGINT` | `N` | FK REQUEST |
| `quote_number` | `STRING(48)` | `N` | 同一请求的报价系列号 |
| `version` | `INT` | `N=1` | 版本号，递增 |
| `status` | `ENUM` | `N=DRAFT` | QuoteStatus |
| `currency` | `STRING(3)` | `N` | 币种 |
| `subtotal_cents` | `BIGINT` | `N=0` | 未税合计 |
| `vat_total_cents` | `BIGINT` | `N=0` | 税额 |
| `total_cents` | `BIGINT` | `N=0` | 含税合计 |
| `customer_note` | `TEXT` | `Y` | 报价说明 |
| `valid_until` | `INSTANT` | `Y` | 发布前必填 |
| `published_at` | `INSTANT` | `Y` | 发布时间 |
| `accepted_at` | `INSTANT` | `Y` | 接受时 |
| `declined_at` | `INSTANT` | `Y` | 拒绝时 |
| `decision_actor` | `STRING(128)` | `Y` | 员工主体 ID 或 PORTAL（不伪造客户身份） |
| `decision_channel` | `ENUM` | `Y` | ContactChannel；PORTAL 时允许 NULL |
| `decision_note` | `TEXT` | `Y` | 员工代录确认依据 |
| `cancellation_reason` | `STRING(255)` | `Y` | 报价取消原因 |
| `public_token_hash` | `STRING(128)` | `Y` | 门户访问凭据哈希，禁止对外返回 |
| `public_token_expires_at` | `INSTANT` | `Y` | 令牌截止 |
| `created_at` | `INSTANT` | `N` | 创建时间 |
| `updated_at` | `INSTANT` | `N` | 更新时间 |

#### 11. QUOTE_ITEM — `QuoteItemEntity`

| 字段 | 类型 | 可空/默认 | 说明 |
|---|---|---|---|
| `id` | `BIGINT` | `N` | PK |
| `garage_id` | `BIGINT` | `N` | FK GARAGE 租户约束 |
| `quote_id` | `BIGINT` | `N` | FK QUOTE |
| `service_id` | `BIGINT` | `Y` | FK GARAGE_SERVICE |
| `description` | `STRING(500)` | `N` | 报价描述快照 |
| `quantity_hundredths` | `INT` | `N=100` | 数量 |
| `unit` | `ENUM` | `N=JOB` | ItemUnit |
| `unit_price_cents` | `BIGINT` | `N` | 含税单价 |
| `vat_rate_bp` | `INT` | `N` | 明确税率 |
| `sort_order` | `INT` | `N=0` | 顺序 |

#### 12. JOB — `JobEntity`

| 字段 | 类型 | 可空/默认 | 说明 |
|---|---|---|---|
| `id` | `BIGINT` | `N` | PK |
| `garage_id` | `BIGINT` | `N` | FK GARAGE |
| `customer_id` | `BIGINT` | `N` | FK CUSTOMER 本次主要联系人 |
| `vehicle_id` | `BIGINT` | `N` | FK VEHICLE |
| `request_id` | `BIGINT` | `Y` | FK REQUEST |
| `quote_id` | `BIGINT` | `Y` | FK QUOTE 已接受版本 |
| `customer_snapshot_json` | `JSON` | `N` | 确认时客户业务快照 |
| `vehicle_snapshot_json` | `JSON` | `N` | 确认时完整车辆快照 |
| `job_number` | `STRING(48)` | `N` | 租户内编号 |
| `idempotency_key` | `STRING(128)` | `Y` | 直接建单 Idempotency-Key |
| `creation_fingerprint` | `STRING(64)` | `Y` | 创建请求 SHA-256 指纹 |
| `source` | `ENUM` | `N` | RequestSource |
| `stage` | `ENUM` | `N` | JobStage |
| `hold_reason` | `ENUM` | `Y` | HoldReason |
| `scheduled_date` | `DATE` | `Y` | 确认预约日期 |
| `scheduled_bucket` | `ENUM` | `Y` | BookingBucket |
| `estimated_minutes` | `INT` | `Y` | 整单预计工作量 |
| `odometer_value` | `INT` | `Y` | 实际到店里程 |
| `odometer_unit` | `ENUM` | `Y` | OdometerUnit |
| `currency` | `STRING(3)` | `N` | 结算币种 |
| `final_price_cents` | `BIGINT` | `Y` | 确认最终含税价 |
| `customer_note` | `TEXT` | `Y` | 客户备注 |
| `internal_note` | `TEXT` | `Y` | 内部备注 |
| `cancellation_reason` | `STRING(255)` | `Y` | 取消原因 |
| `created_at` | `INSTANT` | `N` | 创建时间 |
| `updated_at` | `INSTANT` | `N` | 更新时间 |

#### 13. JOB_ITEM — `JobItemEntity`

| 字段 | 类型 | 可空/默认 | 说明 |
|---|---|---|---|
| `id` | `BIGINT` | `N` | PK |
| `garage_id` | `BIGINT` | `N` | FK GARAGE 租户约束 |
| `job_id` | `BIGINT` | `N` | FK JOB |
| `service_id` | `BIGINT` | `Y` | FK GARAGE_SERVICE |
| `quote_item_id` | `BIGINT` | `Y` | FK QUOTE_ITEM |
| `description` | `STRING(500)` | `N` | 实际项目描述 |
| `item_type` | `ENUM` | `N=SERVICE` | JobItemType |
| `quantity_hundredths` | `INT` | `N=100` | 数量 |
| `unit` | `ENUM` | `N=JOB` | ItemUnit |
| `unit_price_cents` | `BIGINT` | `Y` | 含税单价，未知 NULL |
| `vat_rate_bp` | `INT` | `Y` | 税率 |
| `status` | `ENUM` | `N=PENDING` | JobItemStatus |
| `note` | `TEXT` | `Y` | 项目备注 |
| `sort_order` | `INT` | `N=0` | 排序 |
| `created_at` | `INSTANT` | `N` | 创建时间 |
| `updated_at` | `INSTANT` | `N` | 更新时间 |

#### 14. JOB_STATUS_CHANGE — `JobStatusChangeEntity`

| 字段 | 类型 | 可空/默认 | 说明 |
|---|---|---|---|
| `id` | `BIGINT` | `N` | PK |
| `garage_id` | `BIGINT` | `N` | FK GARAGE 租户约束 |
| `job_id` | `BIGINT` | `N` | FK JOB |
| `from_stage` | `ENUM` | `Y` | JobStage 初次事件为 NULL |
| `to_stage` | `ENUM` | `N` | JobStage |
| `changed_by` | `STRING(128)` | `N` | 现有认证主体 ID 或 SYSTEM |
| `note` | `TEXT` | `Y` | 事件备注 |
| `changed_at` | `INSTANT` | `N` | 实际事件时间 |

## 5. 枚举、约束与查询

### 5.1 Java enums（EnumType.STRING，禁止 ORDINAL）

| 类型 | 值 |
|---|---|
| ServiceCategory | SERVICING, INSPECTION, BRAKES, TYRES, DIAGNOSTICS, ENGINE, ELECTRICAL, PARTS, OTHER |
| ServiceOrigin | SYSTEM_PRESET, GARAGE_CUSTOM |
| PricingType | FIXED, FROM, QUOTE_REQUIRED, FREE |
| ItemUnit | JOB, ITEM, SET, TYRE, HOUR, LITRE, OTHER |
| ContactChannel | PHONE, EMAIL, WHATSAPP |
| FuelType | PETROL, DIESEL, HYBRID, PHEV, ELECTRIC, LPG, OTHER |
| Transmission | MANUAL, AUTOMATIC, SEMI_AUTOMATIC, OTHER |
| OdometerUnit | KM, MI |
| VehicleRelationship | OWNER, DRIVER, OTHER, UNKNOWN |
| RequestType | QUOTE, BOOKING |
| RequestSource | PHONE, WALK_IN, APP, WEBSITE |
| RequestStatus | PENDING, IN_REVIEW, AWAITING_CUSTOMER, CONVERTED, CLOSED, SPAM |
| RequestClosedReason | DECLINED, EXPIRED, CANCELLED, DUPLICATE, SPAM, OTHER |
| BookingBucket | MORNING, AFTERNOON, ANYTIME |
| QuoteStatus | DRAFT, PUBLISHED, ACCEPTED, DECLINED, EXPIRED, SUPERSEDED, CANCELLED |
| JobStage | BOOKED, CHECKED_IN, IN_PROGRESS, ON_HOLD, READY, COLLECTED, CANCELLED, NO_SHOW |
| HoldReason | WAITING_PARTS, WAITING_APPROVAL, OTHER |
| JobItemType | SERVICE, LABOUR, PART, OTHER |
| JobItemStatus | PENDING, IN_PROGRESS, COMPLETED, CANCELLED |

Request 的“已接受报价待预约”是派生展示状态（AWAITING_BOOKING），不写入 RequestStatus。NULL 表示未知，不必使用字符串 UNKNOWN 替代所有可空字段。

API 专用枚举（不必持久化）：JobCreateMode = BOOKING, WALK_IN；RequestAction = REVIEW, CLOSE, MARK_SPAM；QuoteAction = PUBLISH, ACCEPT, DECLINE, CANCEL, REISSUE_LINK；JobItemOperation = ADD, UPDATE, CANCEL。展示状态 AWAITING_BOOKING 为派生值。

### 5.2 主键、唯一键、FK 与隔离

- 每个表主键 id。所有租户表（包括子项和日志）garage_id NOT NULL。对需要被复合 FK 引用的表增加 UNIQUE(garage_id,id)；每个业务 FK 使用 (garage_id, target_id) -> target(garage_id,id)。garage_id 自身引用 GARAGE。可空关系使用允许 NULL 的组合 FK；对应关联必须在同一租户。子表 garage_id 冗余是为了数据库级防串租户，不能由前端指定。
- JOB.request_id、JOB.quote_id 分别可空且非空时唯一；若 quote_id 不为空，则 request_id 必须等于 QUOTE.request_id，状态必须 ACCEPTED，报价币种应相符。QUOTE_ITEM 来源必须属于 JOB.quote_id（初次报价范围）。用服务校验复杂约束，数据库能表达的尽量落地。
- 一个 REQUEST 最多一个 JOB（包括取消的历史工单）；以后重新预约优先恢复/改期原工单（若允许），或创建新 REQUEST / JOB，不能覆盖历史。报价版本同一 request 下连续增加；一个 request 一个报价系列号，一次只能有一个当前有效的已发布/已接受版本；发布新版本时事务中 supersede 旧版本。已关联 JOB 的已接受报价不可修改或替换。本期不实现维修途中追加报价审批实体；额外项目必须先线下确认，记录说明，不能未经客户授权将报价当作已批准。
- JOB.idempotency_key 非空时按租户唯一，与 creation_fingerprint 同时为空/非空。业务唯一：REQUEST(garage_id,request_number)，JOB(garage_id,job_number)，QUOTE(garage_id,quote_number,version) 及 (garage_id,request_id,version)；编号生成要事务安全，不使用 count+1。
- VEHICLE(garage_id,reg_country,reg_number_normalized) 非空车牌唯一；VIN 已知时可加 (garage_id,vin) 条件唯一。车牌匹配 VIN 冲突时人工确认；车牌变更保留 ID。CUSTOMER.phone 普通索引非唯一，共享电话时展示候选，禁止自动合并。若数据库不支持部分唯一索引，使用兼容的生成列/事务锁方案，保留软归档历史，不伪造不存在的约束支持。
- CUSTOMER_VEHICLE 对 (garage_id,customer_id,vehicle_id) 在 ended_at IS NULL 时唯一；关联终止后允许新关系。
- GARAGE_BUSINESS_HOURS(garage_id,day_of_week,open_time) 唯一，weekday 1–7；open_time < close_time（跨午夜分段处理），同日区间不可重叠。无记录=关闭；closure 的 start_date <= end_date，包含首尾日期，覆盖常规营业时间。
- 通用 CHECK：数量 >0；价格、税率、耗时、里程 >=0；里程 value/unit 同时为空或同时非空；坐标范围合法且成对；日期与状态相关约束服务端验证。字符串 trim，空值转 NULL；description 非空。FIXED/FROM 必须有默认价，FREE=0，QUOTE_REQUIRED 默认价可空。online bookable 必须 active 且 visible，否则拒绝/关闭。
- JOB BOOKED 必须有日期及 bucket；直接 WALK_IN 可从 CHECKED_IN 开始，计划日期/时段可空。ON_HOLD 才允许 hold_reason。READY/COLLECTED 要求所有非取消项目完成、确定金额；最终价格由明细计算。撤销或修改状态不得悄悄清除状态日志；初次日志 from_stage=NULL。
- 保留业务历史，禁止级联删除客户/车辆/服务或报价导致历史丢失。服务用 is_active，客户用 archived_at。历史保留、匿名化与删除请求应按实际政策处理（不宣称本规范已完整实现合规）。

### 5.3 索引（按实际 RDBMS 写 migration）

| 表 | 建议索引（列顺序） | 用途 |
|---|---|---|
| CUSTOMER | garage_id, phone；garage_id, name | 快速匹配/搜索 |
| VEHICLE | garage_id, reg_number_normalized；garage_id, vin；garage_id, nct_due_date；garage_id, last_service_date | 搜索及档案查询 |
| CUSTOMER_VEHICLE | garage_id, customer_id, ended_at；garage_id, vehicle_id, ended_at | 两端关系 |
| GARAGE_SERVICE | garage_id, is_active, sort_order | 服务目录 |
| GARAGE_CLOSURE | garage_id, start_date, end_date | 关闭检查 |
| REQUEST | garage_id, status, created_at；garage_id, customer_id；garage_id, vehicle_id | Inbox / 历史 |
| QUOTE | garage_id, request_id, version；garage_id, status, valid_until | 报价列表 |
| JOB | garage_id, customer_id, scheduled_date；garage_id, vehicle_id, scheduled_date；garage_id, scheduled_date, stage；garage_id, stage, updated_at | 查询历史 / Calendar / Workshop |
| REQUEST_ITEM / QUOTE_ITEM / JOB_ITEM | garage_id, 各 parent_id, sort_order | 明细顺序 |
| JOB_STATUS_CHANGE | garage_id, job_id, changed_at, id | 时间线 |

JOB 当前搜索 JOIN CUSTOMER/VEHICLE，按 garage_id + name/phone/reg/job_number 搜索；旧姓名、电话、旧车牌由 snapshot JSON 提取，REQUEST 未转化同样使用 JSON 搜索。姓名可做大小写不敏感的前缀/包含；电话转 E.164 后匹配，车牌标准化（IE/GB 示例删除空格连字符、ASCII 大写），不依赖手机号唯一或 vehicle_id=customer_id。不要为了搜索恢复 contact_xxx 字段。根据数据库支持添加 JSON 表达式索引/生成列（衍生索引，不是另一份业务信息）；模糊查询按数据量决定是否使用全文或专用索引。列表分页使用稳定排序（日期/更新时间 + id），通过投影、批量或 entity graph 避免 N+1。不可直接无租户限制 findAll/findById。

## 6. 业务流程与状态

```mermaid
flowchart TD
    W[网站询价或预约申请] --> R[REQUEST + REQUEST_ITEM]
    R -->|仅询价| Q[QUOTE + QUOTE_ITEM]
    Q -->|拒绝或过期且关闭请求| X[保留咨询历史 不建档]
    Q -->|接受价格| A[待确认预约日期]
    A -->|确认日期与容量| M[匹配或新建客户及车辆]
    R -->|预约申请确认| M
    P[电话已确认预约或直接到店] --> M
    M --> J[JOB + JOB_ITEM + 初始状态日志]
    J --> K[维修与取车]
```

1. **网站提交**：校验至少一个有效联系方式；按服务要求提供车辆信息、服务或需求文字。预约申请要求期望日期/时段。公开服务必须 active、visible；预约目录项须 bookable。自定义需求允许人工处理。服务端赋 REQUEST PENDING 和 WEBSITE，保留原始快照，不覆盖档案。
2. **报价**：员工可从电话咨询创建 REQUEST。DRAFT 可修改。PUBLISH 校验明细、价格、有效期，事务内置 PUBLISHED、生成安全分享链接；员工自行联系客户。PUBLISHED -> ACCEPTED/DECLINED/EXPIRED/SUPERSEDED/CANCELLED。修改已发布报价必须创建新版本。发布新版本使此前有效未转化版本失效，已关联 JOB 的报价不可替换。过期在读取和决策时检查。客户接受仅修改 QUOTE，REQUEST 继续 AWAITING_CUSTOMER，派生 AWAITING_BOOKING，不占容量、不创建档案或工单。员工代录接受/拒绝必须记录实际认证主体、contactChannel、note。
3. **确认预约**：POST /jobs mode=BOOKING。事务锁定 garage 与关联 request/quote（固定锁顺序），校验状态、版本、日期与营业时间、closure、容量、lead time、匹配结果。已接受报价不因有效期后来经过而变为未接受；如需重报价由员工决定。匹配或新建客户及车辆，保存双快照，复制接受的 QUOTE_ITEM（禁止客户端覆盖价格）或 REQUEST_ITEM（尚未定价允许 NULL），新增 JOB BOOKED 和初始日志，更新 REQUEST IDs/status=CONVERTED；全部原子化。重试返回已有 JOB 或明确冲突。电话已确认可直接 BOOKING，不需 REQUEST/QUOTE。WALK_IN 从 CHECKED_IN 开始，不要求预约日期。
4. **容量**：只计指定日期确认工单，排除 CANCELLED/NO_SHOW，已维修完成仍占当天容量。PENDING REQUEST 或未预约的报价不占容量。MORNING/AFTERNOON 不表示具体时刻；当地 12:00 分界，ANYTIME 使用剩余窗口。lead time 以可选最早营业时间计算；无窗口不可预约。员工经授权可明确超容量并记原因（追加至 JOB.internal_note，并在初始或恢复阶段日志记录操作者；改期不伪造阶段日志）。公开可用性仅提示，确认必须重新检查。设置或 closure 变更不可默默取消已有工单；若影响现有预约返回 409，由员工先处理。
5. **改期/取消**：同事务校验新日期、容量，排除正在修改的 JOB；修改原 JOB，不伪造阶段事件。MVP 不另建改期历史表，可沿用已有审计。取消和恢复由状态机管理，NO_SHOW 仅员工明确操作。
6. **实际维修**：BOOKED -> CHECKED_IN -> IN_PROGRESS -> READY -> COLLECTED；IN_PROGRESS <-> ON_HOLD；BOOKED -> CANCELLED/NO_SHOW；到店前 CANCELLED/NO_SHOW 可恢复 BOOKED 并重新校验容量。维修中取消由员工审查及记录理由。变更 stage 与插入 JOB_STATUS_CHANGE 同一事务，同状态重试不新增日志。实际里程更新车辆的最近已知值；旧工单补录不覆盖新值，里程倒退/单位变化需人工确认。仅完成保养时更新 last_service_date。历史快照不随档案变化。
7. **取车及价格**：完成前可添加已线下确认的项目、调整未定价项目，注明原因；取消项目不计费。READY 要求有效项目均完成且价格明确，服务端计算并保存 final_price_cents；COLLECTED 后只读历史，不删除。
8. **Dashboard**：待确认预约、待处理询价、已发布等待回复、已接受待预约、今日/明日预约、未到店、维修中、暂停、等待取车。所有计数由资源状态/日期派生，不建 TASK。

## 7. 计价规则（统一）

所有目录、报价、工单单价均含 VAT。不要再对含税金额加 VAT。使用 BigDecimal/整数算术，按每条明细四舍五入 HALF_UP 至 cents：gross = round(unit_price_cents * quantity_hundredths / 100)；net = round(gross * 10000 / (10000 + vat_rate_bp))；vat = gross - net。QUOTE 总额由逐行 net/vat/gross 求和，不能用前端传入合计，也不能以总价统一除税率。价格 NULL=未确定，0=免费；任何非取消工单项目价格未知时不能显示为完整总价。JOB.final_price_cents 在最终确认时保存计算合计；若需改价，应通过明确的明细调整或折扣机制（MVP 不做独立折扣；修改明细价格并记录原因），避免手填与明细矛盾。REP/DTO 金额字段也使用整数 cents。税率由修车行配置、按实际服务确定，测试税率 2300 仅用于算法验证，非爱尔兰税务建议。

## 8. JSON 快照规范

REQUEST.customer_snapshot_json / vehicle_snapshot_json 为提交时原始业务信息；可缺项、nullable 值，未识别时没有 id，SPAM 可用 {}。JOB.customer_snapshot_json 保存确认时主要联系人的必要业务字段（schema_version、snapshot_at、id、name、phone、email、preferred_contact），不复制敏感备注。JOB.vehicle_snapshot_json 保存**车辆表全部字段**，再加 schema_version、snapshot_at。快照不可随档案更新自动覆盖。若用户主动要求更正历史或改主要联系人，需要明确授权与审计；MVP 不支持静默重写。车辆快照含 internal_note，因此仅内部使用；门户 DTO 必须显式选取安全字段。

```json
{
  "schema_version": 1,
  "snapshot_at": "2026-12-17T09:00:00Z",
  "id": 1,
  "name": "Conor Walsh",
  "phone": "+353850000001",
  "email": null,
  "preferred_contact": "PHONE"
}
```

```json
{
  "schema_version": 1,
  "snapshot_at": "2026-12-17T09:00:00Z",
  "id": 1,
  "garage_id": 1,
  "reg_number": "142-C-8831",
  "reg_number_normalized": "142C8831",
  "reg_country": "IE",
  "vin": null,
  "make": "Honda",
  "model": "Civic",
  "variant": null,
  "year": 2014,
  "fuel_type": "PETROL",
  "engine_size_cc": 1798,
  "transmission": "MANUAL",
  "color": "Silver",
  "last_odometer_value": 109000,
  "last_odometer_unit": "KM",
  "nct_due_date": "2026-12-22",
  "last_service_date": "2025-12-17",
  "internal_note": null,
  "created_at": "2025-12-17T09:00:00Z",
  "updated_at": "2026-10-15T10:00:00Z"
}
```

例如到店里程 112000 KM：JOB.odometer_value=112000，VEHICLE.last_odometer_value 更新为 112000，预约时的 JSON 保持 109000。人工联系客户时应核对当前联系方式，不使用历史快照覆盖当前档案。

## 9. 报价门户、安全及幂等

- PUBLISH 产生密码学安全随机令牌（至少 128 bit entropy），存储 hash 与 expires_at，绑定 garage/quote/version。原始 token 仅在 PUBLISH 或 REISSUE_LINK 的授权响应中返回一次，普通列表、详情、日志不返回。链接由受信任的配置确定站点 origin；员工自行复制分享。令牌 URL 禁止记录在应用访问日志及第三方分析中；公开报价响应 Cache-Control: no-store，Referrer-Policy: no-referrer。
- REISSUE_LINK 仅当前 PUBLISHED 有效版本允许；生成新 hash，旧链接立即失效。接受或拒绝要验证 token、有效期、当前版本、状态和租户，事务锁定。相同已完成意图重复调用返回同一决策结果，冲突决策返回 409；过期/失效 token 返回 404，不暴露资源是否存在。已接受的有效链接可在 token 到期前查看结果，但不能改决定。
- PUBLISH/REISSUE_LINK 一次性秘密响应不做明文持久化；若发布已成功但响应丢失，普通重试不自动重新发 token，员工明确执行 REISSUE_LINK。状态变更和工单创建要幂等；关联 REQUEST 的 JOB 唯一键防重复，同一请求重试不产生多单。直接到店/电话预约必须带 Idempotency-Key；JOB 持久化 key 与规范化请求 SHA-256 指纹，(garage_id,idempotency_key) 非空唯一。相同 key+fingerprint 在权限校验后返回已创建 JOB（200）；不同 fingerprint 返回 409。创建及重试检查在同一事务。
- 公开 API 限流、防垃圾、输入校验；只暴露 active garage 的必要信息、公开目录和脱敏报价。公开 REQUEST 不返回内部 ID 或客户匹配结果；没有公开 JOB 查询接口。
- 员工权限以既有认证为基础。URL garageId 不构成授权；每次读取/修改均应用租户范围。设置、超容量和代录决策须有对应权限。没有认证实现的接口不得视为可上线。

## 10. 全部 14 表测试数据（JSON fixture）

基准时刻 2026-12-17T15:00:00Z。全部为虚构示例。仅 dev/test 启用；固定 ID 用于测试，实际插入遵循 ID 生成策略并同步 sequence。按依赖顺序插入；JSON 字段为对象，不是二次编码字符串。门户测试动态生成独立 token/hash；fixture 的 NULL token 仅供员工状态测试。

共 70 条记录，覆盖两租户。

| 表 | 条数 |
|---|---:|
| GARAGE | 2 |
| GARAGE_BUSINESS_HOURS | 6 |
| GARAGE_CLOSURE | 1 |
| GARAGE_SERVICE | 5 |
| CUSTOMER | 4 |
| VEHICLE | 3 |
| CUSTOMER_VEHICLE | 3 |
| REQUEST | 6 |
| REQUEST_ITEM | 8 |
| QUOTE | 5 |
| QUOTE_ITEM | 9 |
| JOB | 4 |
| JOB_ITEM | 6 |
| JOB_STATUS_CHANGE | 8 |

### GARAGE

```json
[
  {
    "id": 1,
    "name": "Example Auto Care",
    "phone": null,
    "email": "garage@example.invalid",
    "address_line1": null,
    "address_line2": null,
    "city": "Dublin",
    "county": "Dublin",
    "eircode": null,
    "latitude": null,
    "longitude": null,
    "timezone": "Europe/Dublin",
    "currency": "EUR",
    "max_daily_capacity": 6,
    "lead_time_hours": 2,
    "is_active": true,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 2,
    "name": "Other Test Garage",
    "phone": null,
    "email": "other@example.invalid",
    "address_line1": null,
    "address_line2": null,
    "city": null,
    "county": null,
    "eircode": null,
    "latitude": null,
    "longitude": null,
    "timezone": "Europe/Dublin",
    "currency": "EUR",
    "max_daily_capacity": 6,
    "lead_time_hours": 2,
    "is_active": true,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  }
]
```

### GARAGE_BUSINESS_HOURS

```json
[
  {
    "id": 1,
    "garage_id": 1,
    "day_of_week": 1,
    "open_time": "08:00",
    "close_time": "17:00"
  },
  {
    "id": 2,
    "garage_id": 1,
    "day_of_week": 2,
    "open_time": "08:00",
    "close_time": "17:00"
  },
  {
    "id": 3,
    "garage_id": 1,
    "day_of_week": 3,
    "open_time": "08:00",
    "close_time": "17:00"
  },
  {
    "id": 4,
    "garage_id": 1,
    "day_of_week": 4,
    "open_time": "08:00",
    "close_time": "17:00"
  },
  {
    "id": 5,
    "garage_id": 1,
    "day_of_week": 5,
    "open_time": "08:00",
    "close_time": "17:00"
  },
  {
    "id": 6,
    "garage_id": 1,
    "day_of_week": 6,
    "open_time": "09:00",
    "close_time": "13:00"
  }
]
```

### GARAGE_CLOSURE

```json
[
  {
    "id": 1,
    "garage_id": 1,
    "start_date": "2026-12-25",
    "end_date": "2026-12-26",
    "reason": "Christmas",
    "created_at": "2026-12-17T09:00:00Z"
  }
]
```

### GARAGE_SERVICE

```json
[
  {
    "id": 1,
    "garage_id": 1,
    "name": "Full Service",
    "description": null,
    "category": "SERVICING",
    "origin": "SYSTEM_PRESET",
    "pricing_type": "FROM",
    "default_price_cents": 19500,
    "default_vat_rate_bp": 2300,
    "unit": "JOB",
    "estimated_minutes": 180,
    "is_active": true,
    "is_visible_online": true,
    "is_bookable_online": true,
    "sort_order": 1,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 2,
    "garage_id": 1,
    "name": "Front Brake Pads",
    "description": null,
    "category": "BRAKES",
    "origin": "SYSTEM_PRESET",
    "pricing_type": "FROM",
    "default_price_cents": 14500,
    "default_vat_rate_bp": 2300,
    "unit": "SET",
    "estimated_minutes": 90,
    "is_active": true,
    "is_visible_online": true,
    "is_bookable_online": true,
    "sort_order": 2,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 3,
    "garage_id": 1,
    "name": "Rear Tyre",
    "description": null,
    "category": "TYRES",
    "origin": "SYSTEM_PRESET",
    "pricing_type": "FROM",
    "default_price_cents": 7000,
    "default_vat_rate_bp": 2300,
    "unit": "TYRE",
    "estimated_minutes": 30,
    "is_active": true,
    "is_visible_online": true,
    "is_bookable_online": true,
    "sort_order": 3,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 4,
    "garage_id": 1,
    "name": "Diagnostics Scan",
    "description": null,
    "category": "DIAGNOSTICS",
    "origin": "SYSTEM_PRESET",
    "pricing_type": "FIXED",
    "default_price_cents": 6500,
    "default_vat_rate_bp": 2300,
    "unit": "JOB",
    "estimated_minutes": 45,
    "is_active": true,
    "is_visible_online": true,
    "is_bookable_online": true,
    "sort_order": 4,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 5,
    "garage_id": 1,
    "name": "Custom Alignment",
    "description": null,
    "category": "TYRES",
    "origin": "GARAGE_CUSTOM",
    "pricing_type": "FIXED",
    "default_price_cents": 6000,
    "default_vat_rate_bp": 2300,
    "unit": "JOB",
    "estimated_minutes": 60,
    "is_active": true,
    "is_visible_online": true,
    "is_bookable_online": true,
    "sort_order": 5,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  }
]
```

### CUSTOMER

```json
[
  {
    "id": 1,
    "garage_id": 1,
    "name": "Conor Walsh",
    "phone": "+447700900001",
    "email": null,
    "preferred_contact": "PHONE",
    "internal_note": null,
    "archived_at": null,
    "created_at": "2025-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 2,
    "garage_id": 1,
    "name": "Sean Murphy",
    "phone": "+447700900002",
    "email": null,
    "preferred_contact": "PHONE",
    "internal_note": null,
    "archived_at": null,
    "created_at": "2025-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 3,
    "garage_id": 1,
    "name": "Emma Walsh",
    "phone": "+447700900003",
    "email": null,
    "preferred_contact": "PHONE",
    "internal_note": null,
    "archived_at": null,
    "created_at": "2025-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 4,
    "garage_id": 2,
    "name": "Other Tenant",
    "phone": "+447700900001",
    "email": null,
    "preferred_contact": null,
    "internal_note": null,
    "archived_at": null,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  }
]
```

### VEHICLE

```json
[
  {
    "id": 1,
    "garage_id": 1,
    "reg_number": "142-C-8831",
    "reg_number_normalized": "142C8831",
    "reg_country": "IE",
    "vin": null,
    "make": "Honda",
    "model": "Civic",
    "variant": null,
    "year": 2014,
    "fuel_type": "PETROL",
    "engine_size_cc": 1798,
    "transmission": "MANUAL",
    "color": null,
    "last_odometer_value": 112000,
    "last_odometer_unit": "KM",
    "nct_due_date": "2026-12-22",
    "last_service_date": "2026-12-17",
    "internal_note": null,
    "created_at": "2025-12-17T09:00:00Z",
    "updated_at": "2026-12-17T11:50:00Z"
  },
  {
    "id": 2,
    "garage_id": 1,
    "reg_number": "LM21 ABC",
    "reg_number_normalized": "LM21ABC",
    "reg_country": "GB",
    "vin": null,
    "make": "BMW",
    "model": "118i",
    "variant": null,
    "year": 2021,
    "fuel_type": null,
    "engine_size_cc": null,
    "transmission": null,
    "color": null,
    "last_odometer_value": null,
    "last_odometer_unit": null,
    "nct_due_date": null,
    "last_service_date": null,
    "internal_note": null,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 3,
    "garage_id": 2,
    "reg_number": "142-C-8831",
    "reg_number_normalized": "142C8831",
    "reg_country": "IE",
    "vin": null,
    "make": "Honda",
    "model": "Civic",
    "variant": null,
    "year": 2014,
    "fuel_type": null,
    "engine_size_cc": null,
    "transmission": null,
    "color": null,
    "last_odometer_value": null,
    "last_odometer_unit": null,
    "nct_due_date": null,
    "last_service_date": null,
    "internal_note": null,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  }
]
```

### CUSTOMER_VEHICLE

```json
[
  {
    "id": 1,
    "garage_id": 1,
    "customer_id": 1,
    "vehicle_id": 1,
    "relationship": "OWNER",
    "created_at": "2025-12-17T09:00:00Z",
    "ended_at": null
  },
  {
    "id": 2,
    "garage_id": 1,
    "customer_id": 1,
    "vehicle_id": 2,
    "relationship": "OWNER",
    "created_at": "2026-12-17T09:00:00Z",
    "ended_at": null
  },
  {
    "id": 3,
    "garage_id": 1,
    "customer_id": 3,
    "vehicle_id": 1,
    "relationship": "DRIVER",
    "created_at": "2026-12-17T09:00:00Z",
    "ended_at": null
  }
]
```

### REQUEST

```json
[
  {
    "id": 1,
    "garage_id": 1,
    "customer_id": null,
    "vehicle_id": null,
    "request_number": "R-0001",
    "type": "QUOTE",
    "source": "WEBSITE",
    "status": "AWAITING_CUSTOMER",
    "customer_snapshot_json": {
      "schema_version": 1,
      "snapshot_at": "2026-12-17T08:00:00Z",
      "name": "Declan Ryan",
      "phone": "+447700900004",
      "email": null
    },
    "vehicle_snapshot_json": {
      "schema_version": 1,
      "snapshot_at": "2026-12-17T08:00:00Z",
      "make": "Skoda",
      "model": "Octavia",
      "year": 2016,
      "reg_country": "IE"
    },
    "contact_channel": null,
    "preferred_date": null,
    "preferred_bucket": null,
    "customer_note": null,
    "internal_note": null,
    "reviewed_at": null,
    "closed_at": null,
    "closed_reason": null,
    "created_at": "2026-12-17T08:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 2,
    "garage_id": 1,
    "customer_id": null,
    "vehicle_id": null,
    "request_number": "R-0002",
    "type": "QUOTE",
    "source": "WEBSITE",
    "status": "AWAITING_CUSTOMER",
    "customer_snapshot_json": {
      "schema_version": 1,
      "snapshot_at": "2026-12-17T09:00:00Z",
      "name": "Aoife Kelly",
      "phone": "+447700900005",
      "email": null
    },
    "vehicle_snapshot_json": {
      "schema_version": 1,
      "snapshot_at": "2026-12-17T09:00:00Z",
      "make": "Toyota",
      "model": "Corolla",
      "year": 2019,
      "reg_country": "IE"
    },
    "contact_channel": null,
    "preferred_date": null,
    "preferred_bucket": null,
    "customer_note": null,
    "internal_note": null,
    "reviewed_at": null,
    "closed_at": null,
    "closed_reason": null,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 3,
    "garage_id": 1,
    "customer_id": null,
    "vehicle_id": null,
    "request_number": "R-0003",
    "type": "BOOKING",
    "source": "WEBSITE",
    "status": "PENDING",
    "customer_snapshot_json": {
      "schema_version": 1,
      "snapshot_at": "2026-12-17T09:00:00Z",
      "name": "James Hart",
      "phone": "+447700900006",
      "email": null
    },
    "vehicle_snapshot_json": {
      "schema_version": 1,
      "snapshot_at": "2026-12-17T09:00:00Z",
      "make": "Ford",
      "model": "Focus",
      "year": 2015,
      "reg_country": "IE"
    },
    "contact_channel": null,
    "preferred_date": "2026-12-21",
    "preferred_bucket": "MORNING",
    "customer_note": null,
    "internal_note": null,
    "reviewed_at": null,
    "closed_at": null,
    "closed_reason": null,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 4,
    "garage_id": 1,
    "customer_id": 1,
    "vehicle_id": 2,
    "request_number": "R-0004",
    "type": "QUOTE",
    "source": "WEBSITE",
    "status": "CONVERTED",
    "customer_snapshot_json": {
      "schema_version": 1,
      "snapshot_at": "2026-12-17T09:00:00Z",
      "id": 1,
      "name": "Conor Walsh",
      "phone": "+447700900001",
      "email": null,
      "preferred_contact": "PHONE"
    },
    "vehicle_snapshot_json": {
      "schema_version": 1,
      "snapshot_at": "2026-12-17T09:00:00Z",
      "id": 2,
      "garage_id": 1,
      "reg_number": "LM21 ABC",
      "reg_number_normalized": "LM21ABC",
      "reg_country": "GB",
      "vin": null,
      "make": "BMW",
      "model": "118i",
      "variant": null,
      "year": 2021,
      "fuel_type": null,
      "engine_size_cc": null,
      "transmission": null,
      "color": null,
      "last_odometer_value": null,
      "last_odometer_unit": null,
      "nct_due_date": null,
      "last_service_date": null,
      "internal_note": null,
      "created_at": "2026-12-17T09:00:00Z",
      "updated_at": "2026-12-17T09:00:00Z"
    },
    "contact_channel": null,
    "preferred_date": "2026-12-21",
    "preferred_bucket": "AFTERNOON",
    "customer_note": null,
    "internal_note": null,
    "reviewed_at": null,
    "closed_at": null,
    "closed_reason": null,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T10:05:00Z"
  },
  {
    "id": 5,
    "garage_id": 1,
    "customer_id": null,
    "vehicle_id": null,
    "request_number": "R-0005",
    "type": "QUOTE",
    "source": "WEBSITE",
    "status": "CLOSED",
    "customer_snapshot_json": {
      "schema_version": 1,
      "snapshot_at": "2026-12-17T09:00:00Z",
      "name": "Niamh Byrne",
      "phone": "+447700900007",
      "email": null
    },
    "vehicle_snapshot_json": {
      "schema_version": 1,
      "snapshot_at": "2026-12-17T09:00:00Z",
      "make": "Volkswagen",
      "model": "Golf",
      "year": 2018,
      "reg_country": "IE"
    },
    "contact_channel": null,
    "preferred_date": null,
    "preferred_bucket": null,
    "customer_note": null,
    "internal_note": null,
    "reviewed_at": null,
    "closed_at": "2026-12-17T12:00:00Z",
    "closed_reason": "DECLINED",
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T12:00:00Z"
  },
  {
    "id": 6,
    "garage_id": 1,
    "customer_id": null,
    "vehicle_id": null,
    "request_number": "R-0006",
    "type": "BOOKING",
    "source": "WEBSITE",
    "status": "SPAM",
    "customer_snapshot_json": {},
    "vehicle_snapshot_json": {},
    "contact_channel": null,
    "preferred_date": null,
    "preferred_bucket": null,
    "customer_note": null,
    "internal_note": null,
    "reviewed_at": null,
    "closed_at": "2026-12-17T09:00:00Z",
    "closed_reason": "SPAM",
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  }
]
```

### REQUEST_ITEM

```json
[
  {
    "id": 1,
    "garage_id": 1,
    "request_id": 1,
    "service_id": 2,
    "description": "Front Brake Pads",
    "quantity_hundredths": 100,
    "note": null,
    "sort_order": 1
  },
  {
    "id": 2,
    "garage_id": 1,
    "request_id": 1,
    "service_id": 4,
    "description": "Diagnostics Scan",
    "quantity_hundredths": 100,
    "note": null,
    "sort_order": 2
  },
  {
    "id": 3,
    "garage_id": 1,
    "request_id": 2,
    "service_id": 1,
    "description": "Full Service",
    "quantity_hundredths": 100,
    "note": null,
    "sort_order": 3
  },
  {
    "id": 4,
    "garage_id": 1,
    "request_id": 2,
    "service_id": null,
    "description": "Check vibration",
    "quantity_hundredths": 100,
    "note": null,
    "sort_order": 4
  },
  {
    "id": 5,
    "garage_id": 1,
    "request_id": 3,
    "service_id": 1,
    "description": "Full Service",
    "quantity_hundredths": 100,
    "note": null,
    "sort_order": 5
  },
  {
    "id": 6,
    "garage_id": 1,
    "request_id": 4,
    "service_id": 1,
    "description": "Full Service",
    "quantity_hundredths": 100,
    "note": null,
    "sort_order": 6
  },
  {
    "id": 7,
    "garage_id": 1,
    "request_id": 4,
    "service_id": 5,
    "description": "Custom Alignment",
    "quantity_hundredths": 100,
    "note": null,
    "sort_order": 7
  },
  {
    "id": 8,
    "garage_id": 1,
    "request_id": 5,
    "service_id": 3,
    "description": "Rear Tyre",
    "quantity_hundredths": 200,
    "note": null,
    "sort_order": 8
  }
]
```

### QUOTE

```json
[
  {
    "id": 1,
    "garage_id": 1,
    "request_id": 1,
    "quote_number": "Q-0001",
    "version": 1,
    "status": "SUPERSEDED",
    "currency": "EUR",
    "subtotal_cents": 18700,
    "vat_total_cents": 4300,
    "total_cents": 23000,
    "customer_note": null,
    "valid_until": "2026-12-31T17:00:00Z",
    "published_at": "2026-12-17T08:40:00Z",
    "accepted_at": null,
    "declined_at": null,
    "public_token_hash": null,
    "public_token_expires_at": null,
    "created_at": "2026-12-17T08:30:00Z",
    "updated_at": "2026-12-17T09:00:00Z",
    "decision_actor": null,
    "decision_channel": null,
    "decision_note": null,
    "cancellation_reason": null
  },
  {
    "id": 2,
    "garage_id": 1,
    "request_id": 1,
    "quote_number": "Q-0001",
    "version": 2,
    "status": "PUBLISHED",
    "currency": "EUR",
    "subtotal_cents": 17074,
    "vat_total_cents": 3926,
    "total_cents": 21000,
    "customer_note": null,
    "valid_until": "2026-12-31T17:00:00Z",
    "published_at": "2026-12-17T09:00:00Z",
    "accepted_at": null,
    "declined_at": null,
    "public_token_hash": null,
    "public_token_expires_at": null,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z",
    "decision_actor": null,
    "decision_channel": null,
    "decision_note": null,
    "cancellation_reason": null
  },
  {
    "id": 3,
    "garage_id": 1,
    "request_id": 2,
    "quote_number": "Q-0002",
    "version": 1,
    "status": "ACCEPTED",
    "currency": "EUR",
    "subtotal_cents": 21139,
    "vat_total_cents": 4861,
    "total_cents": 26000,
    "customer_note": null,
    "valid_until": "2026-12-31T17:00:00Z",
    "published_at": "2026-12-17T09:00:00Z",
    "accepted_at": "2026-12-17T10:00:00Z",
    "declined_at": null,
    "public_token_hash": null,
    "public_token_expires_at": null,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T10:00:00Z",
    "decision_actor": "PORTAL",
    "decision_channel": null,
    "decision_note": null,
    "cancellation_reason": null
  },
  {
    "id": 4,
    "garage_id": 1,
    "request_id": 4,
    "quote_number": "Q-0004",
    "version": 1,
    "status": "ACCEPTED",
    "currency": "EUR",
    "subtotal_cents": 20732,
    "vat_total_cents": 4768,
    "total_cents": 25500,
    "customer_note": null,
    "valid_until": "2026-12-31T17:00:00Z",
    "published_at": "2026-12-17T09:00:00Z",
    "accepted_at": "2026-12-17T10:00:00Z",
    "declined_at": null,
    "public_token_hash": null,
    "public_token_expires_at": null,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T10:00:00Z",
    "decision_actor": "PORTAL",
    "decision_channel": null,
    "decision_note": null,
    "cancellation_reason": null
  },
  {
    "id": 5,
    "garage_id": 1,
    "request_id": 5,
    "quote_number": "Q-0005",
    "version": 1,
    "status": "DECLINED",
    "currency": "EUR",
    "subtotal_cents": 11382,
    "vat_total_cents": 2618,
    "total_cents": 14000,
    "customer_note": null,
    "valid_until": "2026-12-31T17:00:00Z",
    "published_at": "2026-12-17T09:00:00Z",
    "accepted_at": null,
    "declined_at": "2026-12-17T12:00:00Z",
    "public_token_hash": null,
    "public_token_expires_at": null,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T12:00:00Z",
    "decision_actor": "PORTAL",
    "decision_channel": null,
    "decision_note": null,
    "cancellation_reason": null
  }
]
```

### QUOTE_ITEM

```json
[
  {
    "id": 1,
    "garage_id": 1,
    "quote_id": 1,
    "service_id": 2,
    "description": "Front Brake Pads",
    "quantity_hundredths": 100,
    "unit": "SET",
    "unit_price_cents": 16500,
    "vat_rate_bp": 2300,
    "sort_order": 1
  },
  {
    "id": 2,
    "garage_id": 1,
    "quote_id": 1,
    "service_id": 4,
    "description": "Diagnostics Scan",
    "quantity_hundredths": 100,
    "unit": "JOB",
    "unit_price_cents": 6500,
    "vat_rate_bp": 2300,
    "sort_order": 2
  },
  {
    "id": 3,
    "garage_id": 1,
    "quote_id": 2,
    "service_id": 2,
    "description": "Front Brake Pads",
    "quantity_hundredths": 100,
    "unit": "SET",
    "unit_price_cents": 14500,
    "vat_rate_bp": 2300,
    "sort_order": 1
  },
  {
    "id": 4,
    "garage_id": 1,
    "quote_id": 2,
    "service_id": 4,
    "description": "Diagnostics Scan",
    "quantity_hundredths": 100,
    "unit": "JOB",
    "unit_price_cents": 6500,
    "vat_rate_bp": 2300,
    "sort_order": 2
  },
  {
    "id": 5,
    "garage_id": 1,
    "quote_id": 3,
    "service_id": 1,
    "description": "Full Service",
    "quantity_hundredths": 100,
    "unit": "JOB",
    "unit_price_cents": 19500,
    "vat_rate_bp": 2300,
    "sort_order": 1
  },
  {
    "id": 6,
    "garage_id": 1,
    "quote_id": 3,
    "service_id": null,
    "description": "Check vibration",
    "quantity_hundredths": 100,
    "unit": "JOB",
    "unit_price_cents": 6500,
    "vat_rate_bp": 2300,
    "sort_order": 2
  },
  {
    "id": 7,
    "garage_id": 1,
    "quote_id": 4,
    "service_id": 1,
    "description": "Full Service",
    "quantity_hundredths": 100,
    "unit": "JOB",
    "unit_price_cents": 19500,
    "vat_rate_bp": 2300,
    "sort_order": 1
  },
  {
    "id": 8,
    "garage_id": 1,
    "quote_id": 4,
    "service_id": 5,
    "description": "Custom Alignment",
    "quantity_hundredths": 100,
    "unit": "JOB",
    "unit_price_cents": 6000,
    "vat_rate_bp": 2300,
    "sort_order": 2
  },
  {
    "id": 9,
    "garage_id": 1,
    "quote_id": 5,
    "service_id": 3,
    "description": "Rear Tyre",
    "quantity_hundredths": 200,
    "unit": "TYRE",
    "unit_price_cents": 7000,
    "vat_rate_bp": 2300,
    "sort_order": 1
  }
]
```

### JOB

```json
[
  {
    "id": 1,
    "garage_id": 1,
    "customer_id": 1,
    "vehicle_id": 1,
    "request_id": null,
    "quote_id": null,
    "customer_snapshot_json": {
      "schema_version": 1,
      "snapshot_at": "2026-12-17T09:00:00Z",
      "id": 1,
      "name": "Conor Walsh",
      "phone": "+447700900001",
      "email": null,
      "preferred_contact": "PHONE"
    },
    "vehicle_snapshot_json": {
      "schema_version": 1,
      "snapshot_at": "2026-12-17T09:00:00Z",
      "id": 1,
      "garage_id": 1,
      "reg_number": "142-C-8831",
      "reg_number_normalized": "142C8831",
      "reg_country": "IE",
      "vin": null,
      "make": "Honda",
      "model": "Civic",
      "variant": null,
      "year": 2014,
      "fuel_type": "PETROL",
      "engine_size_cc": 1798,
      "transmission": "MANUAL",
      "color": null,
      "last_odometer_value": 109000,
      "last_odometer_unit": "KM",
      "nct_due_date": "2026-12-22",
      "last_service_date": "2025-12-17",
      "internal_note": null,
      "created_at": "2025-12-17T09:00:00Z",
      "updated_at": "2026-10-15T10:00:00Z"
    },
    "job_number": "J-0001",
    "source": "PHONE",
    "stage": "COLLECTED",
    "hold_reason": null,
    "scheduled_date": "2026-12-17",
    "scheduled_bucket": "MORNING",
    "estimated_minutes": null,
    "odometer_value": 112000,
    "odometer_unit": "KM",
    "currency": "EUR",
    "final_price_cents": 19500,
    "customer_note": null,
    "internal_note": null,
    "cancellation_reason": null,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T12:00:00Z",
    "idempotency_key": null,
    "creation_fingerprint": null
  },
  {
    "id": 2,
    "garage_id": 1,
    "customer_id": 2,
    "vehicle_id": 1,
    "request_id": null,
    "quote_id": null,
    "customer_snapshot_json": {
      "schema_version": 1,
      "snapshot_at": "2026-12-17T09:00:00Z",
      "id": 2,
      "name": "Sean Murphy",
      "phone": "+447700900002",
      "email": null,
      "preferred_contact": "PHONE"
    },
    "vehicle_snapshot_json": {
      "schema_version": 1,
      "snapshot_at": "2026-12-17T09:00:00Z",
      "id": 1,
      "garage_id": 1,
      "reg_number": "142-C-8831",
      "reg_number_normalized": "142C8831",
      "reg_country": "IE",
      "vin": null,
      "make": "Honda",
      "model": "Civic",
      "variant": null,
      "year": 2014,
      "fuel_type": "PETROL",
      "engine_size_cc": 1798,
      "transmission": "MANUAL",
      "color": null,
      "last_odometer_value": 109000,
      "last_odometer_unit": "KM",
      "nct_due_date": "2026-12-22",
      "last_service_date": "2025-12-17",
      "internal_note": null,
      "created_at": "2025-12-17T09:00:00Z",
      "updated_at": "2026-10-15T10:00:00Z"
    },
    "job_number": "J-0002",
    "source": "PHONE",
    "stage": "BOOKED",
    "hold_reason": null,
    "scheduled_date": "2026-12-18",
    "scheduled_bucket": "MORNING",
    "estimated_minutes": 120,
    "odometer_value": null,
    "odometer_unit": null,
    "currency": "EUR",
    "final_price_cents": null,
    "customer_note": null,
    "internal_note": "Friend is this visit contact",
    "cancellation_reason": null,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z",
    "idempotency_key": null,
    "creation_fingerprint": null
  },
  {
    "id": 3,
    "garage_id": 1,
    "customer_id": 1,
    "vehicle_id": 2,
    "request_id": 4,
    "quote_id": 4,
    "customer_snapshot_json": {
      "schema_version": 1,
      "snapshot_at": "2026-12-17T10:05:00Z",
      "id": 1,
      "name": "Conor Walsh",
      "phone": "+447700900001",
      "email": null,
      "preferred_contact": "PHONE"
    },
    "vehicle_snapshot_json": {
      "schema_version": 1,
      "snapshot_at": "2026-12-17T10:05:00Z",
      "id": 2,
      "garage_id": 1,
      "reg_number": "LM21 ABC",
      "reg_number_normalized": "LM21ABC",
      "reg_country": "GB",
      "vin": null,
      "make": "BMW",
      "model": "118i",
      "variant": null,
      "year": 2021,
      "fuel_type": null,
      "engine_size_cc": null,
      "transmission": null,
      "color": null,
      "last_odometer_value": null,
      "last_odometer_unit": null,
      "nct_due_date": null,
      "last_service_date": null,
      "internal_note": null,
      "created_at": "2026-12-17T09:00:00Z",
      "updated_at": "2026-12-17T09:00:00Z"
    },
    "job_number": "J-0003",
    "source": "PHONE",
    "stage": "BOOKED",
    "hold_reason": null,
    "scheduled_date": "2026-12-21",
    "scheduled_bucket": "AFTERNOON",
    "estimated_minutes": 240,
    "odometer_value": null,
    "odometer_unit": null,
    "currency": "EUR",
    "final_price_cents": null,
    "customer_note": null,
    "internal_note": null,
    "cancellation_reason": null,
    "created_at": "2026-12-17T10:05:00Z",
    "updated_at": "2026-12-17T10:05:00Z",
    "idempotency_key": null,
    "creation_fingerprint": null
  },
  {
    "id": 4,
    "garage_id": 1,
    "customer_id": 3,
    "vehicle_id": 1,
    "request_id": null,
    "quote_id": null,
    "customer_snapshot_json": {
      "schema_version": 1,
      "snapshot_at": "2026-12-17T09:00:00Z",
      "id": 3,
      "name": "Emma Walsh",
      "phone": "+447700900003",
      "email": null,
      "preferred_contact": "PHONE"
    },
    "vehicle_snapshot_json": {
      "schema_version": 1,
      "snapshot_at": "2026-12-17T09:00:00Z",
      "id": 1,
      "garage_id": 1,
      "reg_number": "142-C-8831",
      "reg_number_normalized": "142C8831",
      "reg_country": "IE",
      "vin": null,
      "make": "Honda",
      "model": "Civic",
      "variant": null,
      "year": 2014,
      "fuel_type": "PETROL",
      "engine_size_cc": 1798,
      "transmission": "MANUAL",
      "color": null,
      "last_odometer_value": 109000,
      "last_odometer_unit": "KM",
      "nct_due_date": "2026-12-22",
      "last_service_date": "2025-12-17",
      "internal_note": null,
      "created_at": "2025-12-17T09:00:00Z",
      "updated_at": "2026-10-15T10:00:00Z"
    },
    "job_number": "J-0004",
    "source": "PHONE",
    "stage": "BOOKED",
    "hold_reason": null,
    "scheduled_date": "2026-12-22",
    "scheduled_bucket": "MORNING",
    "estimated_minutes": 45,
    "odometer_value": null,
    "odometer_unit": null,
    "currency": "EUR",
    "final_price_cents": null,
    "customer_note": null,
    "internal_note": null,
    "cancellation_reason": null,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z",
    "idempotency_key": null,
    "creation_fingerprint": null
  }
]
```

### JOB_ITEM

```json
[
  {
    "id": 1,
    "garage_id": 1,
    "job_id": 1,
    "service_id": 1,
    "quote_item_id": null,
    "description": "Full Service",
    "item_type": "SERVICE",
    "quantity_hundredths": 100,
    "unit": "JOB",
    "unit_price_cents": 19500,
    "vat_rate_bp": 2300,
    "status": "COMPLETED",
    "note": null,
    "sort_order": 1,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 2,
    "garage_id": 1,
    "job_id": 2,
    "service_id": 3,
    "quote_item_id": null,
    "description": "Rear Tyre",
    "item_type": "SERVICE",
    "quantity_hundredths": 200,
    "unit": "TYRE",
    "unit_price_cents": 7000,
    "vat_rate_bp": 2300,
    "status": "PENDING",
    "note": null,
    "sort_order": 2,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 3,
    "garage_id": 1,
    "job_id": 2,
    "service_id": null,
    "quote_item_id": null,
    "description": "Repair exhaust bracket",
    "item_type": "SERVICE",
    "quantity_hundredths": 100,
    "unit": "JOB",
    "unit_price_cents": null,
    "vat_rate_bp": null,
    "status": "PENDING",
    "note": null,
    "sort_order": 3,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 4,
    "garage_id": 1,
    "job_id": 3,
    "service_id": 1,
    "quote_item_id": 7,
    "description": "Full Service",
    "item_type": "SERVICE",
    "quantity_hundredths": 100,
    "unit": "JOB",
    "unit_price_cents": 19500,
    "vat_rate_bp": 2300,
    "status": "PENDING",
    "note": null,
    "sort_order": 4,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 5,
    "garage_id": 1,
    "job_id": 3,
    "service_id": 5,
    "quote_item_id": 8,
    "description": "Custom Alignment",
    "item_type": "SERVICE",
    "quantity_hundredths": 100,
    "unit": "JOB",
    "unit_price_cents": 6000,
    "vat_rate_bp": 2300,
    "status": "PENDING",
    "note": null,
    "sort_order": 5,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 6,
    "garage_id": 1,
    "job_id": 4,
    "service_id": 4,
    "quote_item_id": null,
    "description": "Diagnostics Scan",
    "item_type": "SERVICE",
    "quantity_hundredths": 100,
    "unit": "JOB",
    "unit_price_cents": 6500,
    "vat_rate_bp": 2300,
    "status": "PENDING",
    "note": null,
    "sort_order": 6,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  }
]
```

### JOB_STATUS_CHANGE

```json
[
  {
    "id": 1,
    "garage_id": 1,
    "job_id": 1,
    "from_stage": null,
    "to_stage": "BOOKED",
    "changed_by": "test-owner",
    "note": null,
    "changed_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 2,
    "garage_id": 1,
    "job_id": 1,
    "from_stage": "BOOKED",
    "to_stage": "CHECKED_IN",
    "changed_by": "test-owner",
    "note": null,
    "changed_at": "2026-12-17T09:05:00Z"
  },
  {
    "id": 3,
    "garage_id": 1,
    "job_id": 1,
    "from_stage": "CHECKED_IN",
    "to_stage": "IN_PROGRESS",
    "changed_by": "test-owner",
    "note": null,
    "changed_at": "2026-12-17T09:10:00Z"
  },
  {
    "id": 4,
    "garage_id": 1,
    "job_id": 1,
    "from_stage": "IN_PROGRESS",
    "to_stage": "READY",
    "changed_by": "test-owner",
    "note": null,
    "changed_at": "2026-12-17T11:50:00Z"
  },
  {
    "id": 5,
    "garage_id": 1,
    "job_id": 1,
    "from_stage": "READY",
    "to_stage": "COLLECTED",
    "changed_by": "test-owner",
    "note": null,
    "changed_at": "2026-12-17T12:00:00Z"
  },
  {
    "id": 6,
    "garage_id": 1,
    "job_id": 2,
    "from_stage": null,
    "to_stage": "BOOKED",
    "changed_by": "test-owner",
    "note": null,
    "changed_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 7,
    "garage_id": 1,
    "job_id": 3,
    "from_stage": null,
    "to_stage": "BOOKED",
    "changed_by": "test-owner",
    "note": null,
    "changed_at": "2026-12-17T10:05:00Z"
  },
  {
    "id": 8,
    "garage_id": 1,
    "job_id": 4,
    "from_stage": null,
    "to_stage": "BOOKED",
    "changed_by": "test-owner",
    "note": null,
    "changed_at": "2026-12-17T09:00:00Z"
  }
]
```

### 10.1 预期结果

- 租户 1 CUSTOMER 3 人、VEHICLE 2 辆；另一租户有独立同号电话及同车牌，搜索结果不能跨租户。Conor 的 Honda/BMW 为两辆长期关联车；Emma 是 Honda DRIVER，Sean 的 J-0002 使用 Honda 但没有长期关联。Honda 维修历史/预约可查 J-0001、J-0002、J-0004。
- R-0001 的 Declan 收到两版报价，最新版 21000 cents，旧版 23000 不可修改；R-0002 的 Aoife 接受 26000 报价但未确定预约，无 CUSTOMER/VEHICLE/JOB；R-0003 预约申请尚未确认，无正式档案；R-0005 拒绝、R-0006 spam 不建档。只有 R-0004 已转化 J-0003，保留接受版明细（25500 cents）。
- J-0002 两条轮胎（200 hundredths，单价 7000）+ 自定义 exhaust bracket 未定价；显示已定价小计 14000，不显示最终价。J-0001 实际里程 112000，历史 snapshot 109000；当前 VEHICLE 112000。
- 状态日志覆盖所有示例 JOB；已发布报价没有真实访问凭据。

## 11. Java 实现结构

沿用现有 com.tothemoon base package。

```text
com/tothemoon/
  controller/ GarageController, CustomerController, VehicleController,
              GarageServiceController, RequestController, QuoteController,
              JobController, DashboardController, PortalController
  dto/ garage/, customer/, vehicle/, service/, request/, quote/, job/,
       dashboard/, portal/, common/
  entity/ 14 Entity classes in section 4
  enums/ section 5.1
  repository/ 14 repositories or equivalent
  mapper/ explicit input/output/snapshot mapping
  service/ GarageService, CustomerService, VehicleService, ServiceCatalogService,
           RequestService, QuoteService, JobService, BookingService, DashboardService
  config/ and exception/ reuse existing
```

- Entity 显式映射表列；EnumType.STRING；FK 默认 LAZY。复合 FK 同一列不可重复 writable 映射。使用现有 Hibernate/JSON 支持，禁止双重 JSON 编码。生产 schema validate，而不是 ddl-auto=update。
- Repository 所有业务查询必须带 garageId；稳定分页，按列表字段 projection 或明确预加载，避免 N+1。
- Service 持有事务、锁、容量、状态机、金额计算和业务校验；Mapper 只做转换。禁止把业务操作写成直接修改状态字段的表 CRUD。
- Controller 校验入参，解析认证主体与租户权限，调用应用 Service，输出 DTO。错误统一 ProblemDetail（若 Spring 版本不支持使用既有等价格式）。
- 开发阶段无需兼容旧数据、旧 API 或旧 DTO；只有明确可丢弃的 dev/test 数据库才允许重建。不要执行生产删除操作。
- 不创建通知、发送任务、供应商集成或其他超出范围的类；本期没有自动联系客户行为。

## 12. API V2（44 个 Endpoint，32 个顶层 DTO，8 个子结构）

### 12.1 路由和返回约定

员工 API 路径前缀为 /api/v1/garages/{garageId}；以下员工路径为相对前缀。公开 API 前缀为 /api/v1/public。现有认证实现独立于 44 个业务端点；如没有员工身份机制，必须报告阻碍而非新增未授权公开接口。

所有 query/path 参数均强类型，不另设 DTO。分页 page 默认 0，size 默认 20、最大 100。默认排序确定且以 id 破除并列；列表不根据请求任意展开内部字段。日期区间含首尾，可用性最大查询 90 天；jobs 过滤 stage 支持逗号分隔，date 与 from/to 互斥。请求体及响应使用 application/json；无 body 返回 204。201 返回 Location（公开请求无可访问的资源详情时不返回 Location）。错误 application/problem+json，400 输入错误，401 无认证，403 无操作权限，404 未找到/跨租户，409 并发、状态或容量冲突。

PUT 替换所有可写字段，不影响系统生成字段；PATCH 必须区分未传字段与显式 null（用明确 presence 机制、现有 Jackson 支持或 JsonNode 边界转换为强类型 DTO，不把无类型 Map 当 DTO）。日期 ISO yyyy-MM-dd，本地时间 HH:mm，Instant UTC ISO 8601，金额整数 cents，数量 hundredths，税率 basis points。嵌套 DTO 必须级联校验。禁止客户端赋 garageId、系统状态、系统价格或 ID。

列表/详情共用资源 DTO：列表不输出声明为详情专用的字段；详情中未知值允许 null。不得为复用而在列表泄漏内部备注或做 N+1 查询。所有响应按角色显式映射。

#### Garage — 6 endpoints

| Method | Endpoint | Request Body DTO | Response DTO | Success | 用途/Query |
|---|---|---|---|---|---|
| GET | `/settings` | `—` | `GarageDTO` | 200 | 管理员配置详情 |
| PATCH | `/settings` | `GarageInputDTO` | `GarageDTO` | 200 | 部分更新配置 |
| GET | `/closures` | `—` | `List<GarageClosureDTO>` | 200 | from,to 可选 |
| POST | `/closures` | `GarageClosureInputDTO` | `GarageClosureDTO` | 201 | 创建关闭区间 |
| DELETE | `/closures/{id}` | `—` | `—` | 204 | 关闭区间删除；不取消预约 |
| GET | `/availability` | `—` | `List<AvailabilityDTO>` | 200 | from,to 必填 |

#### Customer — 4 endpoints

| Method | Endpoint | Request Body DTO | Response DTO | Success | 用途/Query |
|---|---|---|---|---|---|
| GET | `/customers` | `—` | `PageDTO<CustomerDTO>` | 200 | search, archived, page, size |
| GET | `/customers/{id}` | `—` | `CustomerDTO` | 200 | 档案详情 |
| POST | `/customers` | `CustomerInputDTO` | `CustomerDTO` | 201 | 创建 |
| PUT | `/customers/{id}` | `CustomerInputDTO` | `CustomerDTO` | 200 | 完整更新可写资料，支持归档或恢复 |

#### Vehicle — 7 endpoints

| Method | Endpoint | Request Body DTO | Response DTO | Success | 用途/Query |
|---|---|---|---|---|---|
| GET | `/vehicles` | `—` | `PageDTO<VehicleDTO>` | 200 | search, customerId, page, size |
| GET | `/vehicles/{id}` | `—` | `VehicleDTO` | 200 | 档案详情 |
| POST | `/vehicles` | `VehicleInputDTO` | `VehicleDTO` | 201 | 创建 |
| PUT | `/vehicles/{id}` | `VehicleInputDTO` | `VehicleDTO` | 200 | 完整更新可写资料 |
| GET | `/vehicles/{id}/customers` | `—` | `List<CustomerVehicleDTO>` | 200 | 有效关联 |
| PUT | `/vehicles/{id}/customers/{customerId}` | `CustomerVehicleInputDTO` | `CustomerVehicleDTO` | 200 | 幂等创建/更新有效关联 |
| DELETE | `/vehicles/{id}/customers/{customerId}` | `—` | `—` | 204 | 终止关联，保存 ended_at |

#### Service — 4 endpoints

| Method | Endpoint | Request Body DTO | Response DTO | Success | 用途/Query |
|---|---|---|---|---|---|
| GET | `/services` | `—` | `List<ServiceDTO>` | 200 | search, category, active |
| GET | `/services/{id}` | `—` | `ServiceDTO` | 200 | 目录详情 |
| POST | `/services` | `ServiceInputDTO` | `ServiceDTO` | 201 | 新增自定义服务 |
| PUT | `/services/{id}` | `ServiceInputDTO` | `ServiceDTO` | 200 | 更新或停用 |

#### Request — 4 endpoints

| Method | Endpoint | Request Body DTO | Response DTO | Success | 用途/Query |
|---|---|---|---|---|---|
| GET | `/requests` | `—` | `PageDTO<RequestDTO>` | 200 | search, type, status, displayStatus, page, size |
| GET | `/requests/{id}` | `—` | `RequestDTO` | 200 | 咨询详情 |
| POST | `/requests` | `RequestInputDTO` | `RequestDTO` | 201 | source 查询参数 PHONE/WALK_IN/APP，默认 APP |
| PATCH | `/requests/{id}` | `RequestUpdateDTO` | `RequestDTO` | 200 | 开始处理、关闭、标垃圾或更新内部备注 |

#### Quote — 5 endpoints

| Method | Endpoint | Request Body DTO | Response DTO | Success | 用途/Query |
|---|---|---|---|---|---|
| GET | `/quotes` | `—` | `PageDTO<QuoteDTO>` | 200 | requestId, status, page, size |
| GET | `/quotes/{id}` | `—` | `QuoteDTO` | 200 | 报价详情 |
| POST | `/requests/{requestId}/quotes` | `QuoteInputDTO` | `QuoteDTO` | 201 | 草稿/创建新版本 |
| PUT | `/quotes/{id}` | `QuoteInputDTO` | `QuoteDTO` | 200 | 仅 DRAFT |
| POST | `/quotes/{id}/actions` | `QuoteActionDTO` | `QuoteDTO` | 200 | 发布、代录决策、取消或重发链接 |

#### Job — 7 endpoints

| Method | Endpoint | Request Body DTO | Response DTO | Success | 用途/Query |
|---|---|---|---|---|---|
| GET | `/jobs` | `—` | `PageDTO<JobDTO>` | 200 | date 或 from/to, stage, customerId, vehicleId, search, page, size |
| GET | `/jobs/{id}` | `—` | `JobDTO` | 200 | 工单详情 |
| POST | `/jobs` | `CreateJobDTO` | `JobDTO` | 201 | 预约确认、电话预约、直接到店；直接建单要求 Idempotency-Key；重复返回 200 或 409 |
| PATCH | `/jobs/{id}` | `UpdateJobDTO` | `JobDTO` | 200 | 普通字段部分更新 |
| POST | `/jobs/{id}/reschedule` | `JobScheduleDTO` | `JobDTO` | 200 | 原工单改期 |
| POST | `/jobs/{id}/stage` | `JobStageDTO` | `JobDTO` | 200 | 状态机命令 |
| PATCH | `/jobs/{id}/items` | `List<JobItemInputDTO>` | `JobDTO` | 200 | 原子更新显式项目操作 |

#### Dashboard — 1 endpoints

| Method | Endpoint | Request Body DTO | Response DTO | Success | 用途/Query |
|---|---|---|---|---|---|
| GET | `/dashboard` | `—` | `DashboardDTO` | 200 | 以 garage 当地今天/明天为基准 |

#### Portal — 6 endpoints

| Method | Endpoint | Request Body DTO | Response DTO | Success | 用途/Query |
|---|---|---|---|---|---|
| GET | `/garages/{publicGarage}` | `—` | `PublicGarageDTO` | 200 | 公开基本信息、营业时间及目录 |
| GET | `/garages/{publicGarage}/availability` | `—` | `List<AvailabilityDTO>` | 200 | from,to 必填 |
| POST | `/garages/{publicGarage}/requests` | `RequestInputDTO` | `PublicRequestReceiptDTO` | 201 | 公开提交 |
| GET | `/quotes/{token}` | `—` | `PublicQuoteDTO` | 200 | 有效安全链接 |
| POST | `/quotes/{token}/accept` | `—` | `PublicQuoteDTO` | 200 | 接受价格；无 JOB |
| POST | `/quotes/{token}/decline` | `—` | `PublicQuoteDTO` | 200 | 拒绝价格 |

### 12.2 顶层 DTO 完整字段

共 32 个顶层 DTO 文件。下列 Java 型别与字段为数据契约（同型别逗号分隔）；必填/可空校验按业务规则和第 4 节。Long/Integer/Boolean 允许空或 presence 判断；输出确定值可使用 primitive。类名统一以 DTO 结尾。

#### dto/garage — 4

| DTO | Java 字段及类型 | 约束 |
|---|---|---|
| `GarageDTO` | `Long id; String name,phone,email,addressLine1,addressLine2,city,county,eircode,timezone,currency; BigDecimal latitude,longitude; Integer maxDailyCapacity,leadTimeHours; boolean active; List<BusinessHoursDTO> businessHours` | 管理员响应；无通知配置 |
| `GarageInputDTO` | `String name,phone,email,addressLine1,addressLine2,city,county,eircode,timezone,currency; BigDecimal latitude,longitude; Integer maxDailyCapacity,leadTimeHours; Boolean active; List<BusinessHoursDTO> businessHours` | PATCH 中未传字段不变；营业时间数组整体替换；currency/timezone 变更须防止影响业务 |
| `GarageClosureDTO` | `Long id; LocalDate startDate,endDate; String reason` | 员工休业记录 |
| `GarageClosureInputDTO` | `LocalDate startDate,endDate; String reason` | 含首尾日期 |

#### dto/customer — 2

| DTO | Java 字段及类型 | 约束 |
|---|---|---|
| `CustomerDTO` | `Long id; String name,phone,email,internalNote; ContactChannel preferredContact; Instant archivedAt` | 列表不输出 internalNote |
| `CustomerInputDTO` | `String name,phone,email,internalNote; ContactChannel preferredContact; Boolean archived` | 创建或完整更新；创建 archived=false；归档不删除历史 |

#### dto/vehicle — 4

| DTO | Java 字段及类型 | 约束 |
|---|---|---|
| `VehicleDTO` | `Long id; String regNumber,regCountry,vin,make,model,variant,color,internalNote; Integer year,engineSizeCc,lastOdometerValue; FuelType fuelType; Transmission transmission; OdometerUnit lastOdometerUnit; LocalDate nctDueDate,lastServiceDate` | 里程由业务记录控制；列表不输出 internalNote |
| `VehicleInputDTO` | `String regNumber,regCountry,vin,make,model,variant,color,internalNote; Integer year,engineSizeCc; FuelType fuelType; Transmission transmission; LocalDate nctDueDate,lastServiceDate` | normalized 由后端生成；手动纠正保养日期须有业务依据 |
| `CustomerVehicleDTO` | `Long customerId,vehicleId; VehicleRelationship relationship` | 仅有效关联 |
| `CustomerVehicleInputDTO` | `VehicleRelationship relationship` | 两端 ID 由路径确定 |

#### dto/service — 2

| DTO | Java 字段及类型 | 约束 |
|---|---|---|
| `ServiceDTO` | `Long id,defaultPriceCents; String name,description; ServiceCategory category; ServiceOrigin origin; PricingType pricingType; ItemUnit unit; Integer defaultVatRateBp,estimatedMinutes,sortOrder; boolean active,visibleOnline,bookableOnline` | origin 只读 |
| `ServiceInputDTO` | `String name,description; ServiceCategory category; PricingType pricingType; Long defaultPriceCents; ItemUnit unit; Integer defaultVatRateBp,estimatedMinutes,sortOrder; Boolean active,visibleOnline,bookableOnline` | POST 默认 GARAGE_CUSTOM；PUT 可停用 |

#### dto/request — 3

| DTO | Java 字段及类型 | 约束 |
|---|---|---|
| `RequestDTO` | `Long id,customerId,vehicleId,latestQuoteId,latestQuoteTotalCents; String requestNumber,displayStatus,customerNote,internalNote; RequestType type; RequestStatus status; RequestSource source; ContactChannel contactChannel; ContactDTO customer; VehicleIdentityDTO vehicle; List<RequestItemDTO> items; LocalDate preferredDate; BookingBucket preferredBucket; QuoteStatus latestQuoteStatus; Instant createdAt; RequestClosedReason closedReason` | customer/vehicle 为过滤后的历史快照；列表可省略 items/internalNote |
| `RequestInputDTO` | `RequestType type; ContactDTO customer; VehicleIdentityDTO vehicle; List<RequestItemDTO> items; LocalDate preferredDate; BookingBucket preferredBucket; String customerNote; ContactChannel contactChannel` | 公开与员工创建共用；不允许输入 status/garageId/客户数据库 ID |
| `RequestUpdateDTO` | `RequestAction action; RequestClosedReason closedReason; String internalNote` | action 可省略只更新备注；CLOSE 要求原因，MARK_SPAM 自动设 SPAM |

#### dto/quote — 3

| DTO | Java 字段及类型 | 约束 |
|---|---|---|
| `QuoteDTO` | `Long id,requestId,subtotalCents,vatTotalCents,totalCents; String quoteNumber,currency,customerNote,decisionActor,decisionNote,cancellationReason,shareUrl; Integer version; QuoteStatus status; List<QuoteItemDTO> items; Instant validUntil,publishedAt,acceptedAt,declinedAt; ContactChannel decisionChannel` | shareUrl 仅 PUBLISH/REISSUE_LINK 一次性返回；列表去掉 items 和 decisionNote |
| `QuoteInputDTO` | `List<QuoteItemInputDTO> items; Instant validUntil; String customerNote` | 不接收总价、状态、版本；发布时有效期必填 |
| `QuoteActionDTO` | `QuoteAction action; ContactChannel contactChannel; String reason,note` | ACCEPT/DECLINE 代录必须有 contactChannel 和 note；取消需 reason，持久化 cancellation_reason；身份由服务端获取 |

#### dto/job — 6

| DTO | Java 字段及类型 | 约束 |
|---|---|---|
| `JobDTO` | `Long id,requestId,quoteId,customerId,vehicleId,estimatedTotalCents,finalPriceCents,pricedItemsTotalCents; String jobNumber,serviceSummary,currency,customerNote,internalNote,cancellationReason; ContactDTO customer; VehicleIdentityDTO vehicle; JobStage stage; LocalDate scheduledDate; BookingBucket scheduledBucket; Integer estimatedMinutes,odometerValue; OdometerUnit odometerUnit; HoldReason holdReason; boolean priceIncomplete; List<JobItemDTO> items; List<JobStatusChangeDTO> timeline` | 列表只含必要字段；customer/vehicle 为历史快照；已定价小计独立于最终价 |
| `CreateJobDTO` | `JobCreateMode mode; Long requestId,acceptedQuoteId,customerId,vehicleId; CustomerInputDTO newCustomer; VehicleInputDTO newVehicle; LocalDate scheduledDate; BookingBucket scheduledBucket; List<JobItemInputDTO> items; Integer estimatedMinutes,odometerValue; OdometerUnit odometerUnit; String customerNote,internalNote,overCapacityReason; Boolean allowOverCapacity` | BOOKING 要求日期/时段；WALK_IN 不要求；新建与已有 ID 互斥；关联报价禁止覆盖条目 |
| `UpdateJobDTO` | `Integer estimatedMinutes; String customerNote,internalNote` | 普通字段 PATCH；不能修改状态、排期、联系人、车辆或系统价 |
| `JobScheduleDTO` | `LocalDate scheduledDate; BookingBucket scheduledBucket; String reason; Boolean allowOverCapacity; String overCapacityReason` | 改期要求日期/时段，额外容量须授权与原因 |
| `JobStageDTO` | `JobStage targetStage; HoldReason holdReason; String reason,overCapacityReason; Integer odometerValue; OdometerUnit odometerUnit; Boolean allowOverCapacity` | 仅恢复 BOOKED 时可要求超容量权限；取消/暂停需理由 |
| `JobItemInputDTO` | `Long itemId,serviceId,unitPriceCents; JobItemOperation operation; String description,note; JobItemType itemType; Integer quantityHundredths,vatRateBp; ItemUnit unit; JobItemStatus status` | 创建时仅 ADD（operation 可省略默认 ADD）；PATCH 需显式 operation；UPDATE/CANCEL 必须已有 itemId；禁止篡改 quoteItemId |

#### dto/dashboard — 1

| DTO | Java 字段及类型 | 约束 |
|---|---|---|
| `DashboardDTO` | `int pendingBookingCount,pendingQuoteCount,awaitingCustomerCount,awaitingBookingCount,todayBookingCount,tomorrowBookingCount,notCheckedInCount,inProgressCount,onHoldCount,readyCount` | 派生计数，无 Task 表 |

#### dto/portal — 4

| DTO | Java 字段及类型 | 约束 |
|---|---|---|
| `PublicGarageDTO` | `String name,phone,addressLine1,addressLine2,city,county,eircode,timezone,currency; List<BusinessHoursDTO> businessHours; List<PublicServiceDTO> services` | 仅 active garage，目录 active+visible |
| `PublicQuoteDTO` | `String quoteNumber,vehicleDisplay,currency,customerNote; Integer version; QuoteStatus status; List<PublicQuoteItemDTO> items; Long subtotalCents,vatTotalCents,totalCents; Instant validUntil` | 禁止内部 ID、决定人、内部备注、token hash |
| `PublicRequestReceiptDTO` | `boolean accepted; Instant submittedAt` | 不返回内部 ID 或客户匹配结果 |
| `AvailabilityDTO` | `LocalDate date; boolean available; int remainingCapacity; List<BookingBucket> availableBuckets` | 公开及员工端复用；估算不是预约承诺 |

#### dto/common — 3

| DTO | Java 字段及类型 | 约束 |
|---|---|---|
| `ContactDTO` | `String name,phone,email` | 公开可输入；历史快照安全字段，不含 ID |
| `VehicleIdentityDTO` | `String regNumber,regCountry,make,model,variant,vin; Integer year,engineSizeCc; FuelType fuelType; Transmission transmission` | 公开可输入；只用于安全识别字段；公开报价不能输出整个对象 |
| `PageDTO<T>` | `List<T> items; int page,size; long totalElements; int totalPages` | 0-based page，统一泛型 |

### 12.3 八个子结构（嵌套 record/class 或共享固定结构）

以下不计入顶层文件预算，但仍是实际 DTO 类型，不能伪称整个系统仅有 32 个序列化类型。允许跨模块引用的子结构可定义为 public static nested class / nested record，然后直接引用。若实施选择独立文件，则文件数相应增加，但契约类型数量不变。

| DTO | 所属 | Java 字段及类型 |
|---|---|---|
| BusinessHoursDTO | GarageDTO（员工输入与公开复用） | Integer dayOfWeek; LocalTime openTime,closeTime |
| RequestItemDTO | RequestInputDTO（响应复用；不暴露子项 ID） | Long serviceId; String description,note; Integer quantityHundredths |
| QuoteItemInputDTO | QuoteInputDTO | Long serviceId,unitPriceCents; String description; Integer quantityHundredths,vatRateBp; ItemUnit unit |
| QuoteItemDTO | QuoteDTO | Long id,serviceId,unitPriceCents,lineTotalCents; String description; Integer quantityHundredths,vatRateBp; ItemUnit unit |
| JobItemDTO | JobDTO | Long id,serviceId,unitPriceCents,lineTotalCents; String description,note; JobItemType itemType; Integer quantityHundredths,vatRateBp; ItemUnit unit; JobItemStatus status |
| JobStatusChangeDTO | JobDTO | JobStage fromStage,toStage; Instant changedAt; String changedBy,note |
| PublicServiceDTO | PublicGarageDTO | Long id,defaultPriceCents; String name,description; PricingType pricingType; ItemUnit unit; boolean bookableOnline |
| PublicQuoteItemDTO | PublicQuoteDTO | String description; Integer quantityHundredths; ItemUnit unit; Long unitPriceCents,lineTotalCents |

### 12.4 业务输入及响应实例

POST /api/v1/garages/1/jobs（已接受的报价转预约）：

```json
{"mode":"BOOKING","requestId":4,"acceptedQuoteId":4,"customerId":1,"vehicleId":2,"scheduledDate":"2026-12-21","scheduledBucket":"AFTERNOON"}
```

POST /api/v1/garages/1/jobs（无已存在档案的直接到店）：

```json
{"mode":"WALK_IN","newCustomer":{"name":"Example Customer","phone":"+447700900008"},"newVehicle":{"regNumber":"142-D-1234","regCountry":"IE"},"items":[{"description":"Tyre replacement","itemType":"PART","quantityHundredths":200,"unit":"TYRE"}]}
```

POST /api/v1/garages/1/quotes/2/actions：

```json
{"action":"PUBLISH"}
```

返回 QuoteDTO，含一次性 shareUrl（示意，无真实 token）。链接重生成使用 REISSUE_LINK，只有当前有效 PUBLISHED 报价可重生成。ACCEPT/DECLINE 员工代录输入 contactChannel + note；公开 token 路由无需请求体，服务端记录 decisionActor=PORTAL。

POST /api/v1/garages/1/jobs/2/stage：

```json
{"targetStage":"ON_HOLD","holdReason":"WAITING_PARTS","reason":"Awaiting part"}
```

PATCH /api/v1/garages/1/jobs/2/items：

```json
[{"operation":"ADD","description":"Extra labour","itemType":"LABOUR","quantityHundredths":100,"unit":"JOB","unitPriceCents":3000,"vatRateBp":2300},{"operation":"CANCEL","itemId":3,"note":"Not required"}]
```

### 12.5 服务端校验及边界

- CUSTOMER/VEHICLE POST 不按共享电话或姓名自动合并；匹配冲突返回 409，由员工人工选档。客户归档不删除历史；归档客户不能用于新工单，恢复再使用。
- RequestItemDTO 目录项 description 由服务端核对/补全，自定义必填，quantityHundredths 默认 100。公开的 vehicle 字段按所选服务要求校验；公开请求不能因客户档案存在与否返回不同内部信息。
- Request REVIEW 仅 PENDING；CLOSE/MARK_SPAM 不能关闭已 CONVERTED；关闭有效未接受报价时关联报价转 CANCELLED、链接失效，同事务；接受报价后未预约而取消须明确员工操作及原因。
- Quote 只有 DRAFT 允许 PUT；PUBLISH 单事务发布并替代此前有效旧版本；CANCEL 不能撤销已关联 JOB 的报价。已接受未预约报价取消需要授权及原因。有效期使用 Instant、价格服务端计算；拒绝与接受不能交叉重复。
- CreateJobDTO BOOKING 必须有日期、bucket；WALK_IN 不能带 requestId/acceptedQuoteId 或预约参数。existing ID 与 new 对象互斥且每端恰好一个；从 REQUEST 转化允许员工确认已有的关联 ID，但不自动合并。若有 acceptedQuoteId，则必须明确匹配 requestId，拒绝自带 items；没有已接受报价但有 REQUEST 则从 REQUEST_ITEM 复制需求，不允许丢弃原需求；直接建单允许输入 items。新客户不得以 archived=true 创建。
- JobStageDTO 状态机按第 6 节；允许超容量只适用于确认、改期、恢复，需授权人及原因。拒绝无合法营业窗口的请求。状态变更历史含实际 actor。
- JobItemInputDTO ADD 不允许 itemId，UPDATE/CANCEL 必须归属当前 JOB；已取消项目不可静默复活；UPDATE 仅业务允许的字段；不删除历史。追加或修改价格时须注明线下确认依据，READY/COLLECTED 不允许普通明细修改。
- Dashboard pendingBookingCount 为待处理 BOOKING 请求，pendingQuoteCount 为待处理 QUOTE 请求；awaitingCustomerCount 为当前有效 PUBLISHED 报价对应未关闭请求计数；awaitingBookingCount 为已接受且未转化请求计数。today/tomorrowBookingCount 计已确认当天预约（不含取消/NO_SHOW）；notCheckedInCount 为已到期预约日期且仍 BOOKED。维修中/暂停/等待取车按相应 JOB.stage。
- List<ServiceDTO> 按 sortOrder,id 排序；其他列表均稳定分页。字段为 null 时遵循契约语义，不使用 0 替代未知价格。

## 13. 测试与编译验收

优先用项目已有 wrapper；如果没有 wrapper，使用 Maven：mvn clean test，mvn verify。实际测试数据库必须与目标方言相容；H2 不足以验证特定数据库的 JSON、复合 FK 和并发锁。不要声明未运行的测试已通过。

| 编号 | 操作 | 预期 |
|---|---|---|
| A01 | 单纯网站咨询 | 新 REQUEST/ITEM，不创建客户、车档或工单 |
| A02 | 拒绝、过期、spam | 保留历史，不建档 |
| A03 | 修改已发布报价 | 新版本，旧版与条目保持不可变，旧链接失效 |
| A04 | 客户接受价格但没有日期 | ACCEPTED、派生 AWAITING_BOOKING，不占容量、不建档 |
| A05 | 确认 A04 预约并重试 | 原子匹配或建档、JOB、明细、状态日志；不重复建单；直接建单重复 Idempotency-Key 也只建一单 |
| A06 | 朋友代送车 | 同 vehicleId，不同 job.customerId，不自动标 OWNER |
| A07 | 标准化车牌与 VIN 冲突 | 同租户匹配；冲突人工确认 |
| A08 | 共享电话号码 | 返回候选，不自动合并 |
| A09 | 修改档案资料 | 历史快照不变，当前与历史均可搜 |
| A10 | 里程更新及旧工单补录 | 最新实际值准确，单位/倒退需确认 |
| A11 | 自定义项目与多个数量 | 不加入目录；未知金额不是免费 |
| A12 | 含税多税率及小数数量 | 按第 7 节逐行核价 |
| A13 | 同时请求最后一个预约名额 | 并发最多一个正常确认，其余 409；超容量必须明确授权 |
| A14 | closure/lead time/DST/营业空档 | 拒绝无有效预约窗口 |
| A15 | 取消、改期、改回原日期 | 修改原工单，不伪造状态转移；历史保留 |
| A16 | 非法或重复状态转换 | 拒绝非法，重复不新增日志 |
| A17 | 跨 garage 的客户、车、服务、报价、项目 | API 隔离，复合 FK 阻止越界 |
| A18 | 无效/过期/重发后旧 token | 不可读取或接受，合法重复不建 JOB |
| A19 | 公开响应/日志/分页 | 不暴露内部字段或原始 token，不出现 N+1 |
| A20 | 事务中 JOB_ITEM 插入失败 | 无残留档案/工单/日志；既有档案不被错误改写 |
| A21 | 归档客户、停用服务、终止关联 | 历史仍可读；新建业务校验 |
| A22 | 可丢弃 dev/test schema 重建及种子加载 | 14 张业务表，70 条 fixture；生产不运行 |
| A23 | 报价员工代录接受与取消 | 决策 actor/channel/note 符合实际，状态和链接一致 |
| A24 | 44 个业务 Endpoint 的契约 | 请求/响应 DTO、HTTP 状态和鉴权符合第 12 节 |

最终验收：14 张业务表、9 个业务 Controller、44 个业务 Endpoint、32 个顶层 DTO、8 个子结构。校验不再有旧通知类、字段、配置或任务引用；不存在直接 Entity API；编译、测试、鉴权与事务均有真实结果。

## 14. 开发优先级及决策说明

- P0：更新 schema/Entity/Enum、清理旧模块、Repository/Mapper、DTO、14 表 seed 与测试。
- P1：Request/Quote/Job 业务 Service、客户/车辆/服务 CRUD、设置及日历、Dashboard、Portal、权限与集成测试。
- 不实现自动联系、提醒、营销、任务、独立预约表、支付、库存或复杂排班。
- 本版主动决策：QuoteStatus.SENT 重命名为 PUBLISHED，sent_at 重命名 published_at，新增 QUOTE decision_actor/channel/note 与 cancellation_reason 用于真实决策来源；JOB 新增 idempotency_key/creation_fingerprint 实现直接建单幂等；移除未有验证流程的 phone_verified_at；允许开发数据库重建；无新增业务表。已接受报价的安全链接不依赖任何自动联系能力。
- 本文为设计，不是仓库实施报告。尚未执行 Java 编译、实际 SQL migration、业务测试或 Mermaid 渲染器。Codex 必须据真实项目版本实现、运行测试并报告结果。
