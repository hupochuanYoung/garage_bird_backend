# Garage Bird Backend — MVP Specification V5
**基线：2026-12-17 · Ireland-first · Spring Boot / Hibernate · 16 tables**

本文是给本地 Codex 的开发指令与验收标准，不是现有代码的实现报告。优先实现 Entity、DTO、Enum、Repository、Mapper；再按已有项目结构接入 Service / Controller。所有示例数据均为虚构，不发送真实短信。

## 1. Codex 执行规则

1. 打开现有 GarageBirdBackend 根目录，阅读 AGENTS.md、README、pom.xml 或 build.gradle、现有 package、Java/Spring Boot/Hibernate 版本、数据库及 migration、鉴权、异常响应、测试和 git status。
2. 先输出简短实现计划和现有代码与本规范的差异；沿用现有 base package、命名及依赖。不要重建项目、替换框架、删除不相关文件或覆盖用户未提交的修改。不要自动升级依赖或执行破坏性数据库操作。若数据库或历史迁移冲突，列出阻碍并采用兼容的增量迁移。
3. 所有 JPA 类以 Entity 结尾，所有 API DTO 类以 DTO 结尾。沿用项目 Java 版本决定 record / class；沿用已有 Lombok、MapStruct（如果存在），否则显式映射，不强加依赖。
4. 不设计 TASK、APPOINTMENT、GARAGE_BAY、INVOICE、PAYMENT、库存、复杂排班、平台统一客户账户。员工认证/租户身份沿用现有机制；没有机制时，不暴露无鉴权的员工接口，报告上线阻碍，不私自新建业务表。
5. Entity 与数据库约束、DTO 与接口契约分开。禁止直接序列化 Entity；不要将 JSON 内部备注、令牌、同意记录、供应商信息泄漏给客户门户。
6. 最终输出修改文件清单、迁移策略、测试命令与真实结果，注明未完成或需配置的事项。未实际编译不得声称编译通过。

## 2. 业务边界（必须遵守）

- GARAGE 是租户；CUSTOMER 是该修车行的联系人档案，VEHICLE 是独立车辆档案，两者不是一对一关系。
- CUSTOMER_VEHICLE 仅记录明确的长期关系；一次朋友代送车使用 JOB.customer_id，绝不能因此自动标记 OWNER。关联车主身份不等于授权联系人。
- REQUEST 是原始咨询/预约申请；无需注册或现有客户/车档。询价、比价、拒绝、无回复、垃圾请求不会自动创建 CUSTOMER / VEHICLE / JOB。
- QUOTE 是价格承诺，必须属于 REQUEST，允许多个版本。报价被接受仅代表接受价格，**不等于预约确认**，没有确认日期就不产生 JOB，不占容量。正式确认预约才创建或匹配客户、车辆、工单。
- JOB 是一次已确认的预约或直接到店维修；贯穿到店、维修、取车。每次工单恰好一个主要联系人、一辆车；允许只有电话和车牌/车辆身份初步资料。缺少车牌且身份无法匹配时须人工确认、可创建带最小识别信息的新车档。
- GARAGE_SERVICE 是可复用模板；REQUEST_ITEM 是需求；QUOTE_ITEM 是报价快照；JOB_ITEM 是实际维修项目。三个阶段的项目相互独立；均允许自定义 service_id=NULL，description 不可空。一次维修多个项目、同一项目多个数量。自定义项目不自动加入目录。
- 自动提醒必须服务端运行，不依赖 Flutter 打开。NOTIFICATION 是发送计划；SMS_LOG 是实际尝试及回执。老板的待处理事项从 REQUEST/QUOTE/JOB/NOTIFICATION 状态动态计算，不建 TASK。
- MVP 使用日期 + 上午/下午/不限时段，不精确分配工位。JOB_STATUS_CHANGE 记录事件时间；不在 JOB 重复存六个生命周期时间字段。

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
    GARAGE ||--o{ NOTIFICATION : garage_id
    CUSTOMER o|--o{ NOTIFICATION : customer_id
    VEHICLE o|--o{ NOTIFICATION : vehicle_id
    REQUEST o|--o{ NOTIFICATION : request_id
    QUOTE o|--o{ NOTIFICATION : quote_id
    JOB o|--o{ NOTIFICATION : job_id
    GARAGE ||--o{ SMS_LOG : garage_id
    NOTIFICATION ||--o{ SMS_LOG : notification_id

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
        string sms_sender "Y"
        int max_daily_capacity "N=6"
        int lead_time_hours "N=2"
        json notification_settings_json "N={}"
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
        instant phone_verified_at "Y"
        boolean service_sms_enabled "N=false"
        boolean marketing_sms_consent "N=false"
        instant marketing_consent_at "Y"
        instant marketing_consent_revoked_at "Y"
        string marketing_consent_source "Y"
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
        boolean nct_reminder_enabled "N=false"
        boolean service_reminder_enabled "N=false"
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
        instant sent_at "Y"
        instant accepted_at "Y"
        instant declined_at "Y"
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

    NOTIFICATION {
        bigint id PK "N"
        bigint garage_id FK "N"
        bigint customer_id FK "Y"
        bigint vehicle_id FK "Y"
        bigint request_id FK "Y"
        bigint quote_id FK "Y"
        bigint job_id FK "Y"
        enum type "N"
        enum channel "N=SMS"
        string recipient "N"
        text body "N"
        enum status "N=SCHEDULED"
        string dedupe_key "N"
        instant scheduled_at "N"
        instant next_attempt_at "Y"
        int attempt_count "N=0"
        instant processing_until "Y"
        instant cancelled_at "Y"
        instant created_at "N"
        instant updated_at "N"
    }

    SMS_LOG {
        bigint id PK "N"
        bigint garage_id FK "N"
        bigint notification_id FK "N"
        string to_phone "N"
        text body "N"
        int segments "Y"
        int attempt_number "N"
        enum status "N=QUEUED"
        string provider "N"
        string provider_message_id "Y"
        string error_code "Y"
        text error_message "Y"
        bigint cost_micros "Y"
        string currency "Y"
        instant created_at "N"
        instant sent_at "Y"
        instant delivered_at "Y"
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
| `sms_sender` | `STRING(64)` | `Y` | 发送者配置，不暴露密钥 |
| `max_daily_capacity` | `INT` | `N=6` | 每日确认预约数量 |
| `lead_time_hours` | `INT` | `N=2` | 网站最短提前时间 |
| `notification_settings_json` | `JSON` | `N={}` | 提醒开关及当地发送时间 |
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
| `phone_verified_at` | `INSTANT` | `Y` | 已验证时才写入 |
| `service_sms_enabled` | `BOOLEAN` | `N=false` | 业务短信偏好 |
| `marketing_sms_consent` | `BOOLEAN` | `N=false` | 营销同意，非业务短信依据 |
| `marketing_consent_at` | `INSTANT` | `Y` | 同意时间 |
| `marketing_consent_revoked_at` | `INSTANT` | `Y` | 撤回时间 |
| `marketing_consent_source` | `STRING(160)` | `Y` | 同意来源 |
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
| `nct_reminder_enabled` | `BOOLEAN` | `N=false` | 明确指定 NCT 提醒联系人 |
| `service_reminder_enabled` | `BOOLEAN` | `N=false` | 明确指定保养提醒联系人 |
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
| `valid_until` | `INSTANT` | `Y` | 发送前必填 |
| `sent_at` | `INSTANT` | `Y` | 发送/发布时 |
| `accepted_at` | `INSTANT` | `Y` | 接受时 |
| `declined_at` | `INSTANT` | `Y` | 拒绝时 |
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

#### 15. NOTIFICATION — `NotificationEntity`

| 字段 | 类型 | 可空/默认 | 说明 |
|---|---|---|---|
| `id` | `BIGINT` | `N` | PK |
| `garage_id` | `BIGINT` | `N` | FK GARAGE |
| `customer_id` | `BIGINT` | `Y` | FK CUSTOMER |
| `vehicle_id` | `BIGINT` | `Y` | FK VEHICLE |
| `request_id` | `BIGINT` | `Y` | FK REQUEST |
| `quote_id` | `BIGINT` | `Y` | FK QUOTE |
| `job_id` | `BIGINT` | `Y` | FK JOB |
| `type` | `ENUM` | `N` | NotificationType |
| `channel` | `ENUM` | `N=SMS` | NotificationChannel |
| `recipient` | `STRING(254)` | `N` | 计划接收地址 |
| `body` | `TEXT` | `N` | 计划内容 |
| `status` | `ENUM` | `N=SCHEDULED` | NotificationStatus |
| `dedupe_key` | `STRING(255)` | `N` | 幂等业务键 |
| `scheduled_at` | `INSTANT` | `N` | 计划时间 |
| `next_attempt_at` | `INSTANT` | `Y` | 下次尝试 |
| `attempt_count` | `INT` | `N=0` | 实际尝试次数 |
| `processing_until` | `INSTANT` | `Y` | worker 处理租约 |
| `cancelled_at` | `INSTANT` | `Y` | 取消时间 |
| `created_at` | `INSTANT` | `N` | 创建时间 |
| `updated_at` | `INSTANT` | `N` | 更新时间 |

#### 16. SMS_LOG — `SmsLogEntity`

| 字段 | 类型 | 可空/默认 | 说明 |
|---|---|---|---|
| `id` | `BIGINT` | `N` | PK |
| `garage_id` | `BIGINT` | `N` | FK GARAGE 租户约束 |
| `notification_id` | `BIGINT` | `N` | FK NOTIFICATION |
| `to_phone` | `STRING(32)` | `N` | 实际号码 |
| `body` | `TEXT` | `N` | 实际尝试内容 |
| `segments` | `INT` | `Y` | 供应商返回段数 |
| `attempt_number` | `INT` | `N` | 第几次尝试 |
| `status` | `ENUM` | `N=QUEUED` | SmsStatus |
| `provider` | `STRING(64)` | `N` | 供应商 |
| `provider_message_id` | `STRING(128)` | `Y` | 供应商消息 ID |
| `error_code` | `STRING(64)` | `Y` | 失败代码 |
| `error_message` | `TEXT` | `Y` | 失败原因 |
| `cost_micros` | `BIGINT` | `Y` | 供应商费用百万分之一货币单位 |
| `currency` | `STRING(3)` | `Y` | 费用币种 |
| `created_at` | `INSTANT` | `N` | 尝试创建 |
| `sent_at` | `INSTANT` | `Y` | 提交发送时间 |
| `delivered_at` | `INSTANT` | `Y` | 送达时间 |

## 5. 枚举、约束与查询

### 5.1 Java enums（EnumType.STRING，禁止 ORDINAL）

| 类型 | 值 |
|---|---|
| ServiceCategory | SERVICING, INSPECTION, BRAKES, TYRES, DIAGNOSTICS, ENGINE, ELECTRICAL, PARTS, OTHER |
| ServiceOrigin | SYSTEM_PRESET, GARAGE_CUSTOM |
| PricingType | FIXED, FROM, QUOTE_REQUIRED, FREE |
| ItemUnit | JOB, ITEM, SET, TYRE, HOUR, LITRE, OTHER |
| ContactChannel | PHONE, SMS, EMAIL, WHATSAPP |
| FuelType | PETROL, DIESEL, HYBRID, PHEV, ELECTRIC, LPG, OTHER |
| Transmission | MANUAL, AUTOMATIC, SEMI_AUTOMATIC, OTHER |
| OdometerUnit | KM, MI |
| VehicleRelationship | OWNER, DRIVER, OTHER, UNKNOWN |
| RequestType | QUOTE, BOOKING |
| RequestSource | PHONE, WALK_IN, APP, WEBSITE |
| RequestStatus | PENDING, IN_REVIEW, AWAITING_CUSTOMER, CONVERTED, CLOSED, SPAM |
| RequestClosedReason | DECLINED, EXPIRED, CANCELLED, DUPLICATE, SPAM, OTHER |
| BookingBucket | MORNING, AFTERNOON, ANYTIME |
| QuoteStatus | DRAFT, SENT, ACCEPTED, DECLINED, EXPIRED, SUPERSEDED, CANCELLED |
| JobStage | BOOKED, CHECKED_IN, IN_PROGRESS, ON_HOLD, READY, COLLECTED, CANCELLED, NO_SHOW |
| HoldReason | WAITING_PARTS, WAITING_APPROVAL, OTHER |
| JobItemType | SERVICE, LABOUR, PART, OTHER |
| JobItemStatus | PENDING, IN_PROGRESS, COMPLETED, CANCELLED |
| NotificationType | QUOTE_READY, BOOKING_CONFIRMED, BOOKING_REMINDER, READY_FOR_COLLECTION, BOOKING_CANCELLED, BOOKING_RESCHEDULED, NCT_REMINDER, SERVICE_REMINDER |
| NotificationChannel | SMS, EMAIL, WHATSAPP（MVP 仅 SMS） |
| NotificationStatus | SCHEDULED, PROCESSING, SENT, FAILED, CANCELLED, UNKNOWN |
| SmsStatus | QUEUED, SENT, DELIVERED, FAILED, UNKNOWN |

UNKNOWN 表示外部发送结果不确定，需对账，不得直接重试。Request 的“已接受报价待预约”是派生展示状态（AWAITING_BOOKING），不写入 RequestStatus。NULL 表示未知，不必使用字符串 UNKNOWN 替代所有可空字段。

### 5.2 主键、唯一键、FK 与隔离

- 每个表主键 id。所有租户表（包括子项和日志）garage_id NOT NULL。对需要被复合 FK 引用的表增加 UNIQUE(garage_id,id)；每个业务 FK 使用 (garage_id, target_id) -> target(garage_id,id)。garage_id 自身引用 GARAGE。可空关系使用允许 NULL 的组合 FK；对应关联必须在同一租户。子表 garage_id 冗余是为了数据库级防串租户，不能由前端指定。
- JOB.request_id、JOB.quote_id 分别可空且非空时唯一；若 quote_id 不为空，则 request_id 必须等于 QUOTE.request_id，状态必须 ACCEPTED，报价币种应相符。QUOTE_ITEM 来源必须属于 JOB.quote_id（初次报价范围）。用服务校验复杂约束，数据库能表达的尽量落地。
- 一个 REQUEST 最多一个 JOB（包括取消的历史工单）；以后重新预约优先恢复/改期原工单（若允许），或创建新 REQUEST / JOB，不能覆盖历史。报价版本同一 request 下连续增加；一个 request 一个报价系列号，一次只能有一个当前有效的已发送/已接受版本；发送新版本时事务中 supersede 旧版本。已关联 JOB 的已接受报价不可修改或替换。本期不实现维修途中追加报价审批实体；额外项目必须先线下确认，记录说明，不能未经客户授权将报价当作已批准。
- 业务唯一：REQUEST(garage_id,request_number)，JOB(garage_id,job_number)，QUOTE(garage_id,quote_number,version) 及 (garage_id,request_id,version)；编号生成要事务安全，不使用 count+1。
- VEHICLE(garage_id,reg_country,reg_number_normalized) 非空车牌唯一；VIN 已知时可加 (garage_id,vin) 条件唯一。车牌匹配 VIN 冲突时人工确认；车牌变更保留 ID。CUSTOMER.phone 普通索引非唯一，共享电话时展示候选，禁止自动合并。若数据库不支持部分唯一索引，使用兼容的生成列/事务锁方案，保留软归档历史，不伪造不存在的约束支持。
- CUSTOMER_VEHICLE 对 (garage_id,customer_id,vehicle_id) 在 ended_at IS NULL 时唯一；关联终止后允许新关系。提醒联系人按当前有效关系、明确偏好选择；每车每类自动提醒默认最多一个明确联系人（配置变更事务检验）。
- GARAGE_BUSINESS_HOURS(garage_id,day_of_week,open_time) 唯一，weekday 1–7；open_time < close_time（跨午夜分段处理），同日区间不可重叠。无记录=关闭；closure 的 start_date <= end_date，包含首尾日期，覆盖常规营业时间。
- NOTIFICATION(garage_id,dedupe_key) 唯一；SMS_LOG(notification_id,attempt_number) 唯一；供应商 message ID 非空时按 (provider,provider_message_id) 去重（若多账号复用 provider，沿用供应商账号范围）。处理重复/乱序回执，不能让已送达退回 SENT。
- 通用 CHECK：数量 >0；价格、税率、耗时、里程、费用、重试次数 >=0；里程 value/unit 同时为空或同时非空；坐标范围合法且成对；日期与状态相关约束服务端验证。字符串 trim，空值转 NULL；description 非空。FIXED/FROM 必须有默认价，FREE=0，QUOTE_REQUIRED 默认价可空。online bookable 必须 active 且 visible，否则拒绝/关闭。
- JOB BOOKED 必须有日期及 bucket；直接 WALK_IN 可从 CHECKED_IN 开始，计划日期/时段可空。ON_HOLD 才允许 hold_reason。READY/COLLECTED 要求所有非取消项目完成、确定金额（或老板明确确认最终价并留痕）。撤销或修改状态不得悄悄清除状态日志；初次日志 from_stage=NULL。
- 保留业务历史，禁止级联删除客户/车辆/服务或报价导致历史丢失。服务用 is_active，客户用 archived_at。历史保留、匿名化与删除请求应按实际政策处理（不宣称本规范已完整实现合规）。

### 5.3 索引（按实际 RDBMS 写 migration）

| 表 | 建议索引（列顺序） | 用途 |
|---|---|---|
| CUSTOMER | garage_id, phone；garage_id, name | 快速匹配/搜索 |
| VEHICLE | garage_id, reg_number_normalized；garage_id, vin；garage_id, nct_due_date；garage_id, last_service_date | 搜索/提醒 |
| CUSTOMER_VEHICLE | garage_id, customer_id, ended_at；garage_id, vehicle_id, ended_at | 两端关系 |
| GARAGE_SERVICE | garage_id, is_active, sort_order | 服务目录 |
| GARAGE_CLOSURE | garage_id, start_date, end_date | 关闭检查 |
| REQUEST | garage_id, status, created_at；garage_id, customer_id；garage_id, vehicle_id | Inbox / 历史 |
| QUOTE | garage_id, request_id, version；garage_id, status, valid_until | 报价列表 |
| JOB | garage_id, customer_id, scheduled_date；garage_id, vehicle_id, scheduled_date；garage_id, scheduled_date, stage；garage_id, stage, updated_at | 查询历史 / Calendar / Workshop |
| REQUEST_ITEM / QUOTE_ITEM / JOB_ITEM | garage_id, 各 parent_id, sort_order | 明细顺序 |
| JOB_STATUS_CHANGE | garage_id, job_id, changed_at, id | 时间线 |
| NOTIFICATION | status, next_attempt_at, id；status, processing_until；garage_id, job_id, status；garage_id, scheduled_at | worker / 改约 / 日志 |
| SMS_LOG | garage_id, notification_id, attempt_number | 发送历史 |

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
    J --> N[NOTIFICATION 计划]
    N --> S[SMS_LOG 发送尝试]
```

1. **网站询价**：验证联系方式至少一个有效电话/邮箱，按服务要求提交 make/model/year（通常必填），燃料、排量、变速箱/VIN/轮胎规格按需补充。车牌可空；快照保留提交资料，需求允许自定义。网站预约需要期望日期/时段、服务或需求文字和联系方式。服务端校验，不信任前端金额/状态/garage_id。REQUEST 创建后 PENDING；已有客户仅经验证/员工确认后关联，不用输入覆盖档案。SPAM 可保留空对象，无档案。
2. **报价**：员工可从电话咨询创建 REQUEST，再报价。DRAFT 可编辑；发送校验明细、价格、有效期、令牌。SENT -> ACCEPTED/DECLINED/EXPIRED/SUPERSEDED/CANCELLED。修改已发送报价必须新版本，旧版与条目保持不可变。客户接受只更新 QUOTE，REQUEST 继续 AWAITING_CUSTOMER（页面由 accepted quote + no job 派生 AWAITING_BOOKING），**不占名额、不创建档案/工单**。拒绝/过期可决定重新报价或关闭 REQUEST。过期在读取/接受时实时检查，定时任务可落状态。
3. **确认预约**：显式确认操作，事务锁定 garage 与 request/quote（固定锁顺序），检查状态、当前有效版本、日期与营业时间、closure、容量、lead time、匹配结果。确认接受报价后即使报价有效期过去，也不得误判已接受报价为未接受；若业务上需重新报价，由员工确认而非自动覆盖。选已有客户/车辆或新建最小档案，保存双快照，复制接受的 QUOTE_ITEM（计价不重新取目录价）或 REQUEST_ITEM（尚未定价允许 NULL），新增 JOB BOOKED、初始日志、计划通知，更新 REQUEST IDs/status=CONVERTED；整个操作原子化。重试应返回已有 JOB 或明确冲突，不重复创建。电话已确认直接建 JOB，不强制 REQUEST/QUOTE。没有客户档案但只询价不新建。
4. **日预约容量**：只计该日有日期的确认工单，排除 CANCELLED/NO_SHOW，已维修完成仍占当天容量。PENDING REQUEST 不占容量，接受报价但未安排日期也不占。MORNING/AFTERNOON 不表示具体开始时间。ANYTIME 不限定时段。网站不能自动超额；员工可显式确认超量并记录备注。查询可用性仅提示，最终确认重新检查。lead time 以该时段可选的最早营业时间计算（ANYTIME 用当天剩余有效窗口），没有可用窗口不得预约；具体分界采用当地 12:00，可根据现有项目配置。临时关闭/调整营业时间不能默默取消已有工单，提示老板处理。
5. **改期/取消**：同事务校验新日期和容量，修改原 JOB，取消旧未发送提醒、重建新提醒；保留已发送日志。改期即使 stage 不变不伪造状态转移；MVP 用当前日期、更新记录与通知历史，未提供专门改期审计表，API 可沿用现有通用审计机制。取消必须取消未发送预约提醒；NO_SHOW 仅员工确认或明确的自动规则（MVP 默认人工）后标记。
6. **实际维修**：BOOKED -> CHECKED_IN -> IN_PROGRESS -> READY -> COLLECTED；IN_PROGRESS <-> ON_HOLD；BOOKED -> CANCELLED/NO_SHOW；到店前 CANCELLED/NO_SHOW 可由员工显式恢复到 BOOKED 并重新检查容量，维修中取消由员工审查并记录原因。完成前可添加自定义项目、调整未定价项目、线下确认追加费用。更新 stage 与插 JOB_STATUS_CHANGE 同一事务，重复状态更新不制造新事件。生命周期时间通过历史的相应事件查询；多次暂停/恢复时维修总耗时不等于首尾差，统计必须定义口径。记录实际 odometer_value/unit，更新 VEHICLE 最新已知值（按实际记录时间比较最新工单，旧工单补录不覆盖新值；里程倒退/单位变化人工确认）。完成保养时才更新 last_service_date，不是每次维修都更新。双快照不随主档变化。
7. **取车**：READY 时触发通知；COLLECTED 后归档显示，不删除历史。取消项目不计费。工单最终价格由下节规则确定。
8. **老板 dashboard**：待确认预约、新询价、已发报价等待回复、已接受待预约、今日/明日 BOOKED、未到店、ON_HOLD、READY、通知失败/UNKNOWN；直接从状态/日期查询。无 TASK 表，无法单独 snooze 或勾销任意任务，此项为明确范围限制。

## 7. 计价规则（统一）

所有目录、报价、工单单价均含 VAT。不要再对含税金额加 VAT。使用 BigDecimal/整数算术，按每条明细四舍五入 HALF_UP 至 cents：gross = round(unit_price_cents * quantity_hundredths / 100)；net = round(gross * 10000 / (10000 + vat_rate_bp))；vat = gross - net。QUOTE 总额由逐行 net/vat/gross 求和，不能用前端传入合计，也不能以总价统一除税率。价格 NULL=未确定，0=免费；任何非取消工单项目价格未知时不能显示为完整总价。JOB.final_price_cents 在最终确认时保存计算合计；若需改价，应通过明确的明细调整或折扣机制（MVP 不做独立折扣；修改明细价格并记录原因），避免手填与明细矛盾。REP/DTO 金额字段也使用整数 cents。税率由修车行配置、按实际服务确定，测试税率 2300 仅用于算法验证，非爱尔兰税务建议。

## 8. JSON 快照规范

REQUEST.customer_snapshot_json / vehicle_snapshot_json 为提交时原始业务信息；可缺项、nullable 值，未识别时没有 id，SPAM 可用 {}。JOB.customer_snapshot_json 保存确认时主要联系人的必要业务字段（schema_version、snapshot_at、id、name、phone、email、preferred_contact），不复制敏感备注、营销授权。JOB.vehicle_snapshot_json 保存**车辆表全部字段**，再加 schema_version、snapshot_at。快照不可随档案更新自动覆盖。若用户主动要求更正历史或改主要联系人，需要明确授权与审计；MVP 不支持静默重写。车辆快照含 internal_note，因此仅内部使用；门户 DTO 必须显式选取安全字段。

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

例如到店里程 112000 KM：JOB.odometer_value=112000，VEHICLE.last_odometer_value 更新为 112000，预约时的 JSON 保持 109000。不要使用历史电话盲目自动发送短信；当前主要联系人及当前明确确认的联系方式为准。若换联系人、号码、偏好，计划通知需重新校验/取消，不允许自动转发给未知新号码。

## 9. 通知调度与安全

GARAGE.notification_settings_json 示例：

```json
{
  "schema_version": 1,
  "booking_confirmation": {"enabled": true},
  "booking_reminder": {"enabled": true, "days_before": 1, "send_time": "17:00"},
  "booking_rescheduled": {"enabled": true},
  "booking_cancelled": {"enabled": true},
  "ready_for_collection": {"enabled": true},
  "nct_reminder": {"enabled": true, "days_before": 14, "send_time": "10:00"},
  "service_reminder": {"enabled": false, "days_after_service": 365, "send_time": "10:00"}
}
```

- {} 表示默认关闭自动发送，未识别设置拒绝或安全忽略；配置字段必须校验范围，时区 Europe/Dublin 的本地时间换算 UTC（DST 测试）。预计保养提醒按明确设置的周期及已知 last_service_date 推算，不能声称车辆达到厂商规定周期。NCT 只对有明确日期、有效关联和指定接收人的车辆提醒。未建档的请求可以利用其确认的联系方式发本次报价/请求相关通知，不可默认加入营销名单。区分业务通知与营销授权；偏好/适用规则不明确时不自动发营销或长期提醒。
- 创建/变更 JOB、发送报价时同一数据库事务写 NOTIFICATION（transactional outbox 风格），不在事务内直接调用短信供应商。统一 dedupe_key：如 job:7:reminder:2026-12-18:g1、quote:4:ready、vehicle:1:nct:2026-12-22:customer:5。预约来回改到同一天也必须能生成新一代计划：在锁定 JOB 下计算新的 generation（已有该事件/日期记录的最大代数+1，业务操作重试不重复生成）。如果新计划已过期，按规则跳过或显式立即发送，不批量补发陈旧预约提醒。
- Worker 查询 next_attempt_at<=now 的 SCHEDULED 记录，在事务中加锁领取并写 PROCESSING/processing_until、SMS_LOG QUEUED 和 attempt_count，再出事务调用 provider。确认成功更新 SENT；SMS_LOG 对应 attempt 更新 SENT/DELIVERED。明确临时失败用有限次数退避（默认 3 次尝试，5/15 分钟），明确永久失败直接 FAILED；超时/崩溃结果未知时置 UNKNOWN，若 provider 支持幂等请求或对账才自动恢复，不假定数据库锁能保证外部 exactly-once。处理租约过期先核实供应商状态/人工对账，不盲目重发。每次尝试保留日志。NOTIFICATION.SENT 表示 provider 接受，送达由 SMS_LOG 记录；确定最终未送达可转 FAILED，策略防止重复通知。
- 发送前验证当前预约日期、状态、有效联系人、偏好、报价版本；取消未发送通知。already in-flight 无法保证撤回，记录结果并在必要时发送更正通知。多实例领取需行锁或原子 compare-and-set，支持事务重试。回执校验 provider 签名，并幂等处理。
- public quote 链接：用安全随机高熵 token，仅保存 hash、expires_at，比较哈希并绑定 garage/quote/version，接受必须检查 SENT + valid_until + token 有效，事务锁定避免重复接受。不要把数字 ID 当权限，限流、防止遍历、避免日志记录原始 token。原始 token 仅在发链接时使用；若短信 body 必须含 token，视 NOTIFICATION/SMS_LOG 内容为敏感数据，限制访问与保留期，不将其返回普通日志 API。已替换报价立即失效；接受/拒绝重复调用只允许同一已完成意图的幂等结果。公开 REQUEST/JOB 查看如需上线另行接入同等级授权；MVP 不开放任意 ID 查详情。
- provider 密钥只来自现有安全配置；开发环境默认 FakeSmsProvider，不发真实短信。营销完整审计、隐私保留/删除及正式服务商配置需上线前评估，本规范不是合规认证。

## 10. 全部 16 表测试数据（JSON fixture）

基准时刻 2026-12-17T15:00:00Z。采用虚构名称、测试号码、example.invalid，以及 FAKE 短信 provider。测试种子仅 dev/test 启用；生产不得执行。以下每条记录包含所有列，包括 NULL 和默认值；JSON 字段为对象，不是序列化字符串。固定 ID 仅供 fixture，实际插入遵循数据库 ID 策略，用映射重建 FK 并同步 sequence（如需要）。列表内按表依赖顺序插入。令牌为 NULL 的 fixture 用于内部状态测试；门户测试动态生成独立 token/hash，不把测试 token 放入永久种子。NCT 例为人工明确的补发计划，不是自动补发过期提醒。

共 79 条记录，覆盖两租户。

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
| NOTIFICATION | 6 |
| SMS_LOG | 3 |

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
    "sms_sender": null,
    "max_daily_capacity": 6,
    "lead_time_hours": 2,
    "notification_settings_json": {
      "schema_version": 1,
      "booking_confirmation": {
        "enabled": true
      },
      "booking_reminder": {
        "enabled": true,
        "days_before": 1,
        "send_time": "17:00"
      },
      "ready_for_collection": {
        "enabled": true
      },
      "nct_reminder": {
        "enabled": true,
        "days_before": 14,
        "send_time": "10:00"
      },
      "service_reminder": {
        "enabled": false
      }
    },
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
    "sms_sender": null,
    "max_daily_capacity": 6,
    "lead_time_hours": 2,
    "notification_settings_json": {},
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
    "preferred_contact": "SMS",
    "phone_verified_at": null,
    "service_sms_enabled": true,
    "marketing_sms_consent": false,
    "marketing_consent_at": null,
    "marketing_consent_revoked_at": null,
    "marketing_consent_source": null,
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
    "preferred_contact": "SMS",
    "phone_verified_at": null,
    "service_sms_enabled": true,
    "marketing_sms_consent": false,
    "marketing_consent_at": null,
    "marketing_consent_revoked_at": null,
    "marketing_consent_source": null,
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
    "preferred_contact": "SMS",
    "phone_verified_at": null,
    "service_sms_enabled": true,
    "marketing_sms_consent": false,
    "marketing_consent_at": null,
    "marketing_consent_revoked_at": null,
    "marketing_consent_source": null,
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
    "phone_verified_at": null,
    "service_sms_enabled": false,
    "marketing_sms_consent": false,
    "marketing_consent_at": null,
    "marketing_consent_revoked_at": null,
    "marketing_consent_source": null,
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
    "nct_reminder_enabled": false,
    "service_reminder_enabled": false,
    "created_at": "2025-12-17T09:00:00Z",
    "ended_at": null
  },
  {
    "id": 2,
    "garage_id": 1,
    "customer_id": 1,
    "vehicle_id": 2,
    "relationship": "OWNER",
    "nct_reminder_enabled": false,
    "service_reminder_enabled": false,
    "created_at": "2026-12-17T09:00:00Z",
    "ended_at": null
  },
  {
    "id": 3,
    "garage_id": 1,
    "customer_id": 3,
    "vehicle_id": 1,
    "relationship": "DRIVER",
    "nct_reminder_enabled": true,
    "service_reminder_enabled": false,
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
      "preferred_contact": "SMS"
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
    "sent_at": "2026-12-17T08:40:00Z",
    "accepted_at": null,
    "declined_at": null,
    "public_token_hash": null,
    "public_token_expires_at": null,
    "created_at": "2026-12-17T08:30:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 2,
    "garage_id": 1,
    "request_id": 1,
    "quote_number": "Q-0001",
    "version": 2,
    "status": "SENT",
    "currency": "EUR",
    "subtotal_cents": 17074,
    "vat_total_cents": 3926,
    "total_cents": 21000,
    "customer_note": null,
    "valid_until": "2026-12-31T17:00:00Z",
    "sent_at": "2026-12-17T09:00:00Z",
    "accepted_at": null,
    "declined_at": null,
    "public_token_hash": null,
    "public_token_expires_at": null,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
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
    "sent_at": "2026-12-17T09:00:00Z",
    "accepted_at": "2026-12-17T10:00:00Z",
    "declined_at": null,
    "public_token_hash": null,
    "public_token_expires_at": null,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T10:00:00Z"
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
    "sent_at": "2026-12-17T09:00:00Z",
    "accepted_at": "2026-12-17T10:00:00Z",
    "declined_at": null,
    "public_token_hash": null,
    "public_token_expires_at": null,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T10:00:00Z"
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
    "sent_at": "2026-12-17T09:00:00Z",
    "accepted_at": null,
    "declined_at": "2026-12-17T12:00:00Z",
    "public_token_hash": null,
    "public_token_expires_at": null,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T12:00:00Z"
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
      "preferred_contact": "SMS"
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
    "updated_at": "2026-12-17T12:00:00Z"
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
      "preferred_contact": "SMS"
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
    "updated_at": "2026-12-17T09:00:00Z"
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
      "preferred_contact": "SMS"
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
    "updated_at": "2026-12-17T10:05:00Z"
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
      "preferred_contact": "SMS"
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
    "updated_at": "2026-12-17T09:00:00Z"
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

### NOTIFICATION

```json
[
  {
    "id": 1,
    "garage_id": 1,
    "customer_id": null,
    "vehicle_id": null,
    "request_id": 1,
    "quote_id": 2,
    "job_id": null,
    "type": "QUOTE_READY",
    "channel": "SMS",
    "recipient": "+447700900004",
    "body": "Test quote Q-0001 v2 EUR210",
    "status": "SENT",
    "dedupe_key": "quote:2:ready",
    "scheduled_at": "2026-12-17T09:00:00Z",
    "next_attempt_at": null,
    "attempt_count": 2,
    "processing_until": null,
    "cancelled_at": null,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:05:00Z"
  },
  {
    "id": 2,
    "garage_id": 1,
    "customer_id": 2,
    "vehicle_id": 1,
    "request_id": null,
    "quote_id": null,
    "job_id": 2,
    "type": "BOOKING_REMINDER",
    "channel": "SMS",
    "recipient": "+447700900002",
    "body": "Test booking tomorrow morning",
    "status": "SCHEDULED",
    "dedupe_key": "job:2:reminder:2026-12-18:g1",
    "scheduled_at": "2026-12-17T17:00:00Z",
    "next_attempt_at": "2026-12-17T17:00:00Z",
    "attempt_count": 0,
    "processing_until": null,
    "cancelled_at": null,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  },
  {
    "id": 3,
    "garage_id": 1,
    "customer_id": 1,
    "vehicle_id": 2,
    "request_id": 4,
    "quote_id": 4,
    "job_id": 3,
    "type": "BOOKING_CONFIRMED",
    "channel": "SMS",
    "recipient": "+447700900001",
    "body": "Test booking confirmed",
    "status": "SENT",
    "dedupe_key": "job:3:confirmed",
    "scheduled_at": "2026-12-17T10:05:00Z",
    "next_attempt_at": null,
    "attempt_count": 1,
    "processing_until": null,
    "cancelled_at": null,
    "created_at": "2026-12-17T10:05:00Z",
    "updated_at": "2026-12-17T10:05:00Z"
  },
  {
    "id": 4,
    "garage_id": 1,
    "customer_id": 1,
    "vehicle_id": 2,
    "request_id": null,
    "quote_id": null,
    "job_id": 3,
    "type": "BOOKING_REMINDER",
    "channel": "SMS",
    "recipient": "+447700900001",
    "body": "Test old booking",
    "status": "CANCELLED",
    "dedupe_key": "job:3:reminder:2026-12-19:g1",
    "scheduled_at": "2026-12-18T17:00:00Z",
    "next_attempt_at": null,
    "attempt_count": 0,
    "processing_until": null,
    "cancelled_at": "2026-12-17T12:00:00Z",
    "created_at": "2026-12-17T10:05:00Z",
    "updated_at": "2026-12-17T12:00:00Z"
  },
  {
    "id": 5,
    "garage_id": 1,
    "customer_id": 1,
    "vehicle_id": 2,
    "request_id": null,
    "quote_id": null,
    "job_id": 3,
    "type": "BOOKING_REMINDER",
    "channel": "SMS",
    "recipient": "+447700900001",
    "body": "Test rescheduled booking",
    "status": "SCHEDULED",
    "dedupe_key": "job:3:reminder:2026-12-21:g1",
    "scheduled_at": "2026-12-20T17:00:00Z",
    "next_attempt_at": "2026-12-20T17:00:00Z",
    "attempt_count": 0,
    "processing_until": null,
    "cancelled_at": null,
    "created_at": "2026-12-17T12:00:00Z",
    "updated_at": "2026-12-17T12:00:00Z"
  },
  {
    "id": 6,
    "garage_id": 1,
    "customer_id": 3,
    "vehicle_id": 1,
    "request_id": null,
    "quote_id": null,
    "job_id": null,
    "type": "NCT_REMINDER",
    "channel": "SMS",
    "recipient": "+447700900003",
    "body": "Test manually confirmed catch-up NCT reminder",
    "status": "SCHEDULED",
    "dedupe_key": "vehicle:1:nct:2026-12-22:customer:3",
    "scheduled_at": "2026-12-18T10:00:00Z",
    "next_attempt_at": "2026-12-18T10:00:00Z",
    "attempt_count": 0,
    "processing_until": null,
    "cancelled_at": null,
    "created_at": "2026-12-17T09:00:00Z",
    "updated_at": "2026-12-17T09:00:00Z"
  }
]
```

### SMS_LOG

```json
[
  {
    "id": 1,
    "garage_id": 1,
    "notification_id": 1,
    "to_phone": "+447700900004",
    "body": "Test quote Q-0001 v2 EUR210",
    "segments": 1,
    "attempt_number": 1,
    "status": "FAILED",
    "provider": "FAKE",
    "provider_message_id": "FAKE-1",
    "error_code": "TEST_TEMPORARY",
    "error_message": "Simulated temporary failure",
    "cost_micros": 0,
    "currency": "EUR",
    "created_at": "2026-12-17T09:00:00Z",
    "sent_at": null,
    "delivered_at": null
  },
  {
    "id": 2,
    "garage_id": 1,
    "notification_id": 1,
    "to_phone": "+447700900004",
    "body": "Test quote Q-0001 v2 EUR210",
    "segments": 1,
    "attempt_number": 2,
    "status": "DELIVERED",
    "provider": "FAKE",
    "provider_message_id": "FAKE-2",
    "error_code": null,
    "error_message": null,
    "cost_micros": 0,
    "currency": "EUR",
    "created_at": "2026-12-17T09:05:00Z",
    "sent_at": "2026-12-17T09:05:00Z",
    "delivered_at": "2026-12-17T09:05:00Z"
  },
  {
    "id": 3,
    "garage_id": 1,
    "notification_id": 3,
    "to_phone": "+447700900001",
    "body": "Test booking confirmed",
    "segments": 1,
    "attempt_number": 1,
    "status": "DELIVERED",
    "provider": "FAKE",
    "provider_message_id": "FAKE-3",
    "error_code": null,
    "error_message": null,
    "cost_micros": 0,
    "currency": "EUR",
    "created_at": "2026-12-17T10:05:00Z",
    "sent_at": "2026-12-17T10:05:00Z",
    "delivered_at": "2026-12-17T10:05:00Z"
  }
]
```

### 10.1 预期结果

- 租户 1 CUSTOMER 3 人、VEHICLE 2 辆；另一租户有独立同号电话及同车牌，搜索结果不能跨租户。Conor 的 Honda/BMW 为两辆长期关联车；Emma 是 Honda DRIVER，Sean 的 J-0002 使用 Honda 但没有长期关联。Honda 维修历史/预约可查 J-0001、J-0002、J-0004。
- R-0001 的 Declan 收到两版报价，最新版 21000 cents，旧版 23000 不可修改；R-0002 的 Aoife 接受 26000 报价但未确定预约，无 CUSTOMER/VEHICLE/JOB；R-0003 预约申请尚未确认，无正式档案；R-0005 拒绝、R-0006 spam 不建档。只有 R-0004 已转化 J-0003，保留接受版明细（25500 cents）。
- J-0002 两条轮胎（200 hundredths，单价 7000）+ 自定义 exhaust bracket 未定价；显示已定价小计 14000，不显示最终价。J-0001 实际里程 112000，历史 snapshot 109000；当前 VEHICLE 112000。
- 报价短信第 1 次模拟失败，第 2 次成功，保留两 SMS_LOG；取消的旧预约短信不得发送，新提醒待发送，NCT 明确指定 Emma。
- Fixture 仅表示状态快照与代表性通知，不要求历史中每个业务事件都有短信记录；状态日志覆盖所有示例 JOB。

## 11. Spring Boot / Hibernate 实现结构

沿用现有 base package（以下是相对路径示意，不猜测本地 package）。如项目按 feature 分包，可保留现有结构但职责不变。

```text
src/main/java/<existing-base-package>/
  controller/
    GarageController, CustomerController, VehicleController
    GarageServiceController, RequestController, QuoteController, JobController
    PortalController, NotificationController
  service/
    GarageService, CustomerService, VehicleService, ServiceCatalogService
    RequestService, QuoteService, JobService, BookingService
    NotificationService, NotificationWorker, SmsGateway
  mapper/
    GarageMapper, CustomerMapper, VehicleMapper, RequestMapper
    QuoteMapper, JobMapper, NotificationMapper
  entity/
    (16 Entity classes as in section 4.1)
  dto/
    (API DTO classes as in section 12; all names end DTO)
  repository/
    (16 Spring Data repositories or repository equivalents)
  enums/
    (section 5.1)
  config/ and exception/ (reuse existing)
src/main/resources/
  db/migration/ (only if existing migration approach uses this location)
src/test/java/<existing-base-package>/
  (unit, persistence, transaction and web integration tests)
```

- **Entity**：JPA @Entity / @Table 显式映射；FK 关联默认 LAZY；可选择单向 ManyToOne，不强制为所有父表建巨型集合。复合 FK 可用单写入映射（garageId + targetId 列，关联只读）避免重复列 writable；不可在同一列配置两个可写属性。若使用纯标量 FK，仍要在 migration 定义真实数据库约束。不得在 equals/hashCode/toString 中递归关联，避免 Lombok @Data 直接用于复杂实体。遵循项目 JPA 版本的 jakarta/javax 包，若当前 Hibernate 支持且 DB 适配可使用其 JSON 映射；不盲目粘贴版本特定注解。@Enumerated(STRING)；数据库列长度与枚举兼容。created/updated 使用已有 auditing 或统一生命周期处理。迁移对 production 使用 schema validation，不依赖 ddl-auto=update。
- **Repository**：每个访问必须带 garageId（系统 worker 领取全局队列例外，处理时恢复具体租户上下文）。可暴露 findByGarageIdAndId、existsByGarageIdAnd...、分页 projection、明确 lock 查询等。不要依赖 Controller 的过滤来保证隔离。按现有 Spring Data JPA 风格编写，复杂查询用 JPQL/native/specification 需测试实际方言。对并发状态、报价和预约使用锁或原子条件更新；业务层不缓存可变状态作为真相。
- **Service**：事务定义在应用服务方法；匹配客户/车辆、快照、价格计算、状态机、容量校验、通知计划全部服务端执行。仅修改与本业务相关的实体；不在 Mapper 中执行 save、外部 API 或事务。事务中数据库锁按一致顺序使用；重试与冲突返回清晰错误。不能持有 DB 事务等待网络。单个事务失败整体回滚。不允许 Controller 按表直接 CRUD 状态字段。
- **Mapper**：纯映射，显式提取响应需要的字段；不返回 Entity、全量 JSON、未授权内部字段。列表优先利用 projection 或预加载所需关联，禁止 mapper 引用懒加载循环。Snapshot mapper 与 API mapper 分离；输入 DTO 不允许覆盖 id、garageId、system timestamps、quote totals、状态日志等。对 JSON 内部 DTO 与存储 schema 显式版本兼容。
- **Controller**：参数校验、取认证主体、解析由授权得到的 garageId，调用 service，统一 API response / error 形式沿用项目。使用 Bean Validation（若已存在），校验嵌套 DTO 和数量/长度；业务校验必须在 service 再做。返回 400 参数错误、404 租户资源不存在（含跨租户，避免泄露）、409 状态/容量/重复冲突、401/403 鉴权失败（具体错误格式以现有项目为准），创建返回 201，查询/命令成功遵循现有 REST 风格。不得信任客户端传入 garageId；公开门户仅通过公开 garage slug/ID 路由到 active garage（如现有项目无 slug 字段，可使用现有公开路由，不擅自加第 17 张表）。公开提交限流/反垃圾。
- **迁移**：如果从旧 ER 迁移，不得按姓名或电话直接合并记录；先报告重复项，使用人工确认的客户/车 ID 映射，保留原始资料及 opt-out，不覆盖非空数据；按顺序补快照、迁移明细、状态、通知，再收紧 NOT NULL 和 FK。旧无明细最终价不得编造项目；在迁移方案报告遗留记录并经明确决定后处理。生产数据备份及迁移审批由项目现有流程管理。

## 12. DTO 契约（前端最小字段）

命名全部以 DTO 结尾；优先使用现有 JSON 命名习惯（Java camelCase，若已有 snake_case 则保持）。以下每行字段为契约建议，按实际前端调用与项目现有 convention 合理调整，但不可返回全量 Entity。Long/Integer/Boolean 按 nullable 使用；嵌套 DTO 列表不得出现持久化对象。金额默认 cents，日期 ISO 8601，事件为 UTC ISO 时间。

### 12.1 响应 DTO

| DTO | 需要的字段 |
|---|---|
| GarageSummaryDTO | id, name, city, phone, timezone, currency |
| GarageDetailDTO（员工） | id, name, phone, email, addressLine1, addressLine2, city, county, eircode, timezone, currency, maxDailyCapacity, leadTimeHours, businessHours, closures, notificationSettings |
| BusinessHoursDTO | id, dayOfWeek, openTime, closeTime |
| GarageClosureDTO | id, startDate, endDate, reason（公开页面可不返回 reason） |
| GarageServiceDTO | id, name, description, category, pricingType, defaultPriceCents, unit, estimatedMinutes, origin, isActive, isVisibleOnline, isBookableOnline（后台） |
| PublicServiceDTO | id, name, description, pricingType, defaultPriceCents, unit, bookableOnline |
| CustomerSummaryDTO | id, name, phone, email |
| CustomerDetailDTO（员工） | id, name, phone, email, preferredContact, serviceSmsEnabled, internalNote, vehicles（VehicleSummaryDTO） |
| VehicleSummaryDTO | id, regNumber, regCountry, make, model, year |
| VehicleDetailDTO（员工） | VehicleSummaryDTO 字段 + vin, variant, fuelType, engineSizeCc, transmission, color, lastOdometerValue, lastOdometerUnit, nctDueDate, lastServiceDate, internalNote, linkedCustomers |
| CustomerVehicleDTO | id, customerId, vehicleId, relationship, nctReminderEnabled, serviceReminderEnabled |
| RequestSummaryDTO | id, requestNumber, type, status, displayStatus, source, customerName, phone（后台）, regNumber, vehicleMake, vehicleModel, vehicleYear, serviceSummary, preferredDate, preferredBucket, latestQuoteStatus, latestQuoteTotalCents, createdAt |
| RequestDetailDTO | id, requestNumber, type, status, displayStatus, source, customerId?, vehicleId?, customer（CustomerSnapshotDTO）, vehicle（VehicleSnapshotDTO）, items, preferredDate, preferredBucket, customerNote, internalNote（后台）, quotes（QuoteSummaryDTO）, createdAt |
| CustomerSnapshotDTO | id?, name, phone, email, preferredContact（不返回完整存储 JSON） |
| VehicleSnapshotDTO | id?, regNumber, regCountry, make, model, year, variant, fuelType, engineSizeCc, transmission, color（必要时员工 VIN） |
| RequestItemDTO | id, serviceId?, description, quantityHundredths, note |
| QuoteSummaryDTO | id, requestId, quoteNumber, version, status, currency, totalCents, validUntil |
| QuoteDetailDTO（员工） | QuoteSummaryDTO 字段 + items, subtotalCents, vatTotalCents, customerNote, sentAt, acceptedAt, declinedAt |
| PublicQuoteDTO | quoteNumber, version, status, vehicleDisplay, items（公开精简明细）, subtotalCents, vatTotalCents, totalCents, currency, customerNote, validUntil |
| QuoteItemDTO | id, serviceId?, description, quantityHundredths, unit, unitPriceCents, vatRateBp, lineTotalCents |
| JobSummaryDTO | id, jobNumber, customerId, customerName, customerPhone, vehicleId, regNumber, make, model, serviceSummary, stage, scheduledDate, scheduledBucket, estimatedTotalCents?, priceIncomplete, finalPriceCents?, currency |
| JobDetailDTO（员工） | JobSummaryDTO 字段 + requestId?, quoteId?, customer（安全快照）, vehicle（安全快照）, estimatedMinutes, odometerValue, odometerUnit, holdReason, customerNote, internalNote, items, timeline, cancellationReason |
| JobItemDTO | id, serviceId?, description, itemType, quantityHundredths, unit, unitPriceCents?, vatRateBp?, lineTotalCents?, status, note |
| JobStatusChangeDTO | fromStage?, toStage, changedAt, changedBy（员工需要时）, note |
| NotificationSummaryDTO（员工） | id, type, channel, maskedRecipient, status, scheduledAt, attemptCount, latestDeliveryStatus |
| SmsLogDTO（员工） | id, attemptNumber, status, sentAt, deliveredAt, errorCode（安全摘要） |
| BookingAvailabilityDTO | date, available, remainingCapacity, availableBuckets |
| DashboardDTO | pendingBookingCount, pendingQuoteCount, awaitingBookingCount, todayBookings, tomorrowBookings, onHoldCount, readyCount, failedNotificationCount |
| PageDTO（已有分页类型则复用） | items, page, size, totalElements, totalPages |

列表 serviceSummary 从项目 descriptions/数量生成，不在 JOB 额外保存。尚未定价 estimatedTotalCents=NULL；可以额外显示 pricedItemsTotalCents 与 priceIncomplete。后台联系人快照与当前信息可分别展示并标明时间，搜索当前及历史值，不把 OWNER 当联系人。公开门户不要包含 internalNote、garageId、customerId、vehicleId、营销授权、publicTokenHash、providerMessageId、完整快照、内部日志等无关信息。公开报价 item 可用独立 PublicQuoteItemDTO（description, quantityHundredths, unit, unitPriceCents, lineTotalCents），不暴露服务实体 ID。Garage 的通知配置仅管理员可见。返回 maskedRecipient 而非完整短信号码，确有权限的消息详情再按现有安全策略处理。

Java 示例（如现有项目支持 records）：

```java
public record JobSummaryDTO(
    Long id, String jobNumber,
    Long customerId, String customerName, String customerPhone,
    Long vehicleId, String regNumber, String make, String model,
    String serviceSummary, JobStage stage,
    LocalDate scheduledDate, BookingBucket scheduledBucket,
    Long estimatedTotalCents, boolean priceIncomplete,
    Long finalPriceCents, String currency
) {}
```

### 12.2 输入 DTO（不允许 Entity 反序列化）

| DTO | 允许输入 |
|---|---|
| CreateCustomerDTO / UpdateCustomerDTO | name, phone, email, preferredContact, serviceSmsEnabled, internalNote；营销授权单独授权操作记录时间/来源 |
| CreateVehicleDTO / UpdateVehicleDTO | regNumber, regCountry, vin, make, model, variant, year, fuelType, engineSizeCc, transmission, color, nctDueDate, lastServiceDate, internalNote；normalized 服务器生成 |
| CustomerVehicleLinkDTO | customerId, vehicleId, relationship, reminder preferences |
| UpsertGarageServiceDTO | name, description, category, pricingType, defaultPriceCents, defaultVatRateBp, unit, estimatedMinutes, visibleOnline, bookableOnline, active, sortOrder；origin 系统控制 |
| SubmitRequestDTO | type, customer（RequestContactDTO）, vehicle（RequestVehicleDTO）, items（RequestItemInputDTO）, preferredDate, preferredBucket, customerNote, contactChannel |
| RequestContactDTO | name?, phone?, email?（至少一个有效联系地址） |
| RequestVehicleDTO | regNumber?, regCountry?, make?, model?, year?, variant?, fuelType?, engineSizeCc?, transmission?, vin?（按所选服务/流程验证） |
| RequestItemInputDTO | serviceId?, description?（自定义必填）, quantityHundredths, note? |
| CreateQuoteDTO | requestId, items（QuoteItemInputDTO）, validUntil, customerNote?；不接收 totals/version/status |
| QuoteItemInputDTO | serviceId?, description, quantityHundredths, unit, unitPriceCents, vatRateBp |
| ConfirmBookingDTO | requestId?, acceptedQuoteId?, scheduledDate, scheduledBucket, existingCustomerId? 或 newCustomer, existingVehicleId? 或 newVehicle, items（直接建单或补充）, estimatedMinutes?, internalNote?, allowOverCapacity（员工权限） |
| CreateJobDTO（直接到店） | 同匹配客户/车辆输入，items，odometerValue?, odometerUnit?, customerNote?, internalNote?；由服务决定初始 CHECKED_IN |
| JobItemInputDTO | serviceId?, description, itemType, quantityHundredths, unit, unitPriceCents?, vatRateBp?, note? |
| RescheduleJobDTO | scheduledDate, scheduledBucket, reason?, allowOverCapacity |
| UpdateJobStageDTO | targetStage, holdReason?, reason?, odometerValue?, odometerUnit? |
| UpdateJobItemsDTO | items（已存在的项目含 itemId；新增没有 id；取消明确标识，不通过缺失项目删除历史） |
| UpdateGarageSettingsDTO | 基础营业/容量/leadTime/通知配置（嵌套 NotificationSettingsDTO，校验） |
| CreateGarageClosureDTO | startDate, endDate, reason? |
| CloseRequestDTO | reason, note? |

新建 vs 选择既有档案必须 mutually exclusive，服务端校验关联是否属于当前 garage；预约转化从已接受报价复制条目，禁止 DTO 任意替换接受价。如果有现成前端接口协议，保留兼容或明确版本迁移。

### 12.3 API 路由（示例，先适配现有路径）

| 方法 | 路径 | 职责 |
|---|---|---|
| GET | /api/garages/{garageId}/customers?search=&page= | 快速客户搜索 |
| GET | /api/garages/{garageId}/vehicles?search=&page= | 车牌 / VIN / 型号搜索 |
| POST/PATCH | /api/garages/{garageId}/customers 等档案资源 | 员工维护档案 |
| GET/POST/PATCH | /api/garages/{garageId}/services | 服务目录 |
| GET | /api/garages/{garageId}/requests?status=&page= | Inbox |
| POST | /api/garages/{garageId}/requests | 电话等未确认需求 |
| POST | /api/garages/{garageId}/requests/{id}/close | 关闭请求 |
| POST | /api/garages/{garageId}/requests/{id}/quotes | 创建报价草稿/版本 |
| POST | /api/garages/{garageId}/quotes/{id}/send | 发布并安排通知 |
| POST | /api/garages/{garageId}/quotes/{id}/accept | 员工代录已确认接受（授权并记录操作来源，禁止冒充客户） |
| POST | /api/garages/{garageId}/bookings | ConfirmBookingDTO / 创建确认 JOB |
| POST | /api/garages/{garageId}/jobs/walk-in | 直接到店 |
| GET | /api/garages/{garageId}/jobs?date=&stage=&search=&page= | Calendar / Workshop / 历史 |
| GET | /api/garages/{garageId}/jobs/{id} | 工单详情 |
| POST | /api/garages/{garageId}/jobs/{id}/reschedule | 改期 |
| POST | /api/garages/{garageId}/jobs/{id}/stage | 合法状态变更 |
| PATCH | /api/garages/{garageId}/jobs/{id}/items | 明细更新 |
| GET | /api/garages/{garageId}/dashboard | 派生待处理事项 |
| GET/PATCH | /api/garages/{garageId}/settings | 营业及提醒配置 |
| GET/POST/DELETE | /api/garages/{garageId}/closures | 临时关闭（删除只影响未来可用性，不自动取消 JOB） |
| GET | /api/garages/{garageId}/notifications | 员工通知历史 |
| GET | /api/public/garages/{publicGarage}/services | 公开服务目录 |
| GET | /api/public/garages/{publicGarage}/availability?from=&to= | 公开可预约日期，非保证名额 |
| POST | /api/public/garages/{publicGarage}/requests | 网站提交，返回最小确认数据 |
| GET | /api/public/quotes/{token} | 安全查看报价 |
| POST | /api/public/quotes/{token}/accept 或 /decline | 仅接受/拒绝价格，绝不创建 JOB |
| POST | /api/webhooks/sms/{provider} | 验证签名/更新回执 |

所有员工路径 garageId 只是路由参数，必须与认证授权匹配。公开响应不能披露客户是否已存在、其他租户信息或内部编号推测能力。若当前任务只要求建立 Entity/DTO，先完成其与配套枚举、迁移、Mapper/Repository 的编译与测试，Controller/Service 按本契约逐项实现；不可宣称未实现的 Endpoint 已经上线。

## 13. 测试与编译验收

### 必测业务场景

| 编号 | 操作 | 预期 |
|---|---|---|
| A01 | 单纯网站询价、新访客 | REQUEST/ITEM 创建，CUSTOMER/VEHICLE/JOB 数量不变 |
| A02 | 拒绝、过期、spam | 保留请求/报价历史，不创建档案 |
| A03 | 修改已发送报价 | 新版本及独立条目；旧版本不可编辑/接受 |
| A04 | 客户接受报价但不选日期 | QUOTE ACCEPTED；派生 AWAITING_BOOKING；未占名额、无 JOB |
| A05 | 确认 A04 预约 | 事务内匹配/建档、JOB、明细、日志、通知；重复提交不产生第二 JOB |
| A06 | 同车朋友送修、一人多车 | 相同 vehicleId、不同 job.customerId；不新增 OWNER；车辆历史完整 |
| A07 | 输入 142 c 8831、142-C-8831 | 匹配同租户同车；其他国家/租户隔离；VIN 冲突不自动合并 |
| A08 | 共享电话 | 返回多个候选，人工选择 |
| A09 | 修改客户电话、车辆车牌 | 主档更新，历史双快照完整保留；当前及历史搜索正确 |
| A10 | 预约后实际里程变化 | actual odometer 单独记录；未知用 NULL；旧记录/MI 不误覆盖新 KM |
| A11 | 预设、自定义、2 条轮胎 | service_id NULL 合法；数量 200；不自动写目录；未知金额不是免费 |
| A12 | 多税率和小数数量 | 按逐行公式核对 subtotal/VAT/total；NULL 不能当 0 |
| A13 | 同时请求最后一个预约名额 | 两事务并发最多一个确认，另一个 409（显式员工超额例外） |
| A14 | closure、lead time、DST、营业空档 | 不可预约日期被正确拒绝；提醒时区正确 |
| A15 | 取消、改期、改回原日期 | 原未发送提醒取消，新计划生成且幂等；已发送记录保留 |
| A16 | 非法状态跳转/重复状态 | 拒绝非法；stage 和日志同事务，重复无新日志 |
| A17 | NCT 多联系人、车主变更、SMS 偏好撤回 | 只对明确有效联系人发送，禁用后取消待发通知 |
| A18 | 两 worker 并发、失败重试、租约超时 | 同一计划不重复领取，attempt 日志正确；未知结果不盲目重发 |
| A19 | 回执重复/乱序/伪造签名 | 幂等更新、拒绝无效签名、不回退已送达 |
| A20 | 跨 garage 的 customer/vehicle/service/quote/child FKs | API 拒绝，DB 复合外键阻止写入 |
| A21 | 令牌过期、错误、旧版本、重复 accept | 不能读取不授权报价；旧版不接受；合法重复不建 JOB |
| A22 | DTO 序列化、分页与搜索 | 无 Entity、敏感字段或 N+1；未转化请求 JSON 可搜；稳定分页 |
| A23 | 事务失败（例如 JOB_ITEM 写入异常） | 不残留 CUSTOMER/VEHICLE/JOB/NOTIFICATION；已有档案不被错误改动 |
| A24 | dev/test seed 重复初始化 | 不污染生产；按本地策略重置测试 DB 或幂等加载；真实 SMS 永不调用 |

### 编译检查步骤

1. 检查当前项目 wrapper 及配置，不假定 Maven 或 Gradle；Maven 优先 ./mvnw test / ./mvnw verify，Gradle 优先 ./gradlew test / ./gradlew build；若没有 wrapper 则使用已有构建方式。若项目要求特定 Java 版本，先确认 java -version。
2. 单元测试聚焦价格、规范化、快照、状态机、DTO 映射；持久层集成测试覆盖实际数据库方言、JSON、组合 FK、索引、锁。如果项目已有 Testcontainers 或测试 DB，优先使用。H2 测试不能证明 PostgreSQL/MySQL 方言的 JSON/索引/并发行为。无真实测试 DB 则明确标记未验证，不强行连接生产。
3. 在干净测试库运行增量迁移，然后重复启动验证 schema；用 fixture 覆盖全部 16 表，检查行数、FK、价格和状态。确认 Hibernate schema validation。若有旧 migration，仅追加，不重写已应用版本。
4. 测试鉴权租户隔离、门户访问、分页 DTO 不泄漏敏感字段。通知 worker 使用 fake provider 与固定 Clock 测试时间。真实供应商配置需单独验收。
5. 输出 git diff --stat、关键文件路径、测试结果（通过/失败/跳过原因）以及尚未实现的业务/API。不要宣称已完成未运行的测试。

## 14. 开发优先级及决策说明

- P0：先读项目 -> schema/迁移 -> 16 Entity + enums -> repository 隔离 -> DTO/mapper -> 数据测试 -> 核心 Request/Quote/Booking/Job service -> 安全 Controller。
- P1：搜索、可用性、改期、状态历史、通知 worker 与 fake 测试；实际上线前必须完成门户授权、租户鉴权、通知可靠性及关闭日期处理。
- Deferred：TASK、APPOINTMENT、GARAGE_BAY、复杂排班、维修追加数字授权、完整营销同意历史、支付与库存、任意联系人角色等。

本规范在原最新 Review 基础上主动补充了子表 garage_id（复合租户 FK）、NOTIFICATION.processing_until 与 UNKNOWN 状态（并发与不确定发送结果）、BOOKING_RESCHEDULED、服务提醒周期配置；维持 16 张业务表。货币字段采用 Java Long，客户默认业务短信偏好关闭，报价必须从 REQUEST 产生。采用派生 AWAITING_BOOKING 而非持久化重复状态。没有新增多员工权限表，需沿用现有项目认证。上述是明确的实现选择而不是已经检查本地源码的结论。当前文档未执行本地 Spring Boot 编译、实际迁移、Mermaid 渲染器或生产短信测试；Codex 应在项目实际环境中完成适配和验收。
