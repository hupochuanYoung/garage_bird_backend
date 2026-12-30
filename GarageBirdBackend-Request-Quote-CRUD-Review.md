# Request 与 Quote 的 CRUD 缺陷审查

审查基线为 [codex/job-intake · 7f4957b](https://github.com/hupochuanYoung/garage_bird_backend/commit/7f4957b12fb5aec96d01df1fe9220135a749f1cf)。对照 [V7 目标规范](GarageBirdBackend-Spec-V7.md) 的 §2.6、§5.2.4、§6 和 §8。下文的旧行为和代码行号固定在该基线，回归步骤用于验证同分支的修订实现。

**本轮修订**　Q01 改为按 ID 增量同步。Q02 在发布时追加版本，移除 REVISE 整单归档。Q03 固定创建快照。R01 返回请求行的历史目录属性。Q04 分离当前预览与正式版本读取。Q05 将工单绑定到已接受版本。Q06 在两条删除路径中检查正式版本。实际 PostgreSQL 事务、权限及并发仍需集成验证。

## 1. CRUD 覆盖

员工路径省略 `/api/v1/garages/{garageId}`。

| 操作 | Request 基线行为 | Quote 基线行为 |
|---|---|---|
| 创建 | POST /requests 与公开提交共用 submit，保存客户、车辆与所选目录快照。见 [RequestQuoteService.java L153–196](https://github.com/hupochuanYoung/garage_bird_backend/blob/7f4957b12fb5aec96d01df1fe9220135a749f1cf/src/main/java/com/tothemoon/service/RequestQuoteService.java#L153-L196) | POST /requests/{requestId}/quotes 默认保存草稿，主表缺三份快照。见 Q03 |
| 查询 | GET /requests 允许省略明细。GET /requests/{id} 读取客户和车辆快照，但项目展示信息不完整。见 R01 | GET /quotes 和 GET /quotes/{id} 只反映当前记录，没有正式版本查询。见 Q04、Q05 |
| 修改 | PATCH /requests/{id} 只改内部备注或关闭。已接受报价阻止直接关闭，草稿或已发布报价会被业务取消。见 [RequestQuoteService.java L198–216](https://github.com/hupochuanYoung/garage_bird_backend/blob/7f4957b12fb5aec96d01df1fe9220135a749f1cf/src/main/java/com/tothemoon/service/RequestQuoteService.java#L198-L216) | PUT /quotes/{id} 替换所有行。POST /quotes/{id}/actions 负责发布、决定、取消、重发。见 Q01–Q03 |
| 删除 | DELETE /requests 校验工单及关联报价，标记请求本身。见 [RequestQuoteService.java L374–399](https://github.com/hupochuanYoung/garage_bird_backend/blob/7f4957b12fb5aec96d01df1fe9220135a749f1cf/src/main/java/com/tothemoon/service/RequestQuoteService.java#L374-L399) | DELETE /quotes 校验草稿、发布时间和下游引用。新版本表落地后增加防护。见 Q06 |

## 2. 基线实现中的缺陷

### Q01 · 高 · 报价明细全量替换导致历史属性漂移

- **证据**　[RequestQuoteService.java L240–253](https://github.com/hupochuanYoung/garage_bird_backend/blob/7f4957b12fb5aec96d01df1fe9220135a749f1cf/src/main/java/com/tothemoon/service/RequestQuoteService.java#L240-L253) 对全部旧行写入 deleted_at，再创建新行并从当前服务目录 capture。[QuoteDTO.java L42–55](https://github.com/hupochuanYoung/garage_bird_backend/blob/7f4957b12fb5aec96d01df1fe9220135a749f1cf/src/main/java/com/tothemoon/dto/quote/QuoteDTO.java#L42-L55) 将明细 ID 标成只读。
- **复现**　保存两行报价并记录行 ID。修改目录分类和预计耗时。按原值回传全部明细，仅修改 customerNote，再执行 PUT。
- **实际影响**　两条旧行都被软删除，两条新行重新读取目录。即使金额相同，行身份、历史分类及预计时长也可能改变。这里没有证据表明单价会被目录价格自动替换。
- **验收**　原行 ID、目录快照和行数保持稳定。只改一行单价时只更新该行并重算汇总。遗漏的行才软删除。重复 ID 返回 400，跨报价、跨车行和已删除的 ID 返回 404，整批不写入。

### Q02 · 高 · 未发布草稿可能混入正式报价历史

- **证据**　[RequestQuoteService.java L269–292](https://github.com/hupochuanYoung/garage_bird_backend/blob/7f4957b12fb5aec96d01df1fe9220135a749f1cf/src/main/java/com/tothemoon/service/RequestQuoteService.java#L269-L292) 只检查 firstPublishedAt。[QuoteEntity.java L116–127](https://github.com/hupochuanYoung/garage_bird_backend/blob/7f4957b12fb5aec96d01df1fe9220135a749f1cf/src/main/java/com/tothemoon/entity/QuoteEntity.java#L116-L127) 重置当前发布时间但保留首次发布时间。[QuoteRepository.java L17–31](https://github.com/hupochuanYoung/garage_bird_backend/blob/7f4957b12fb5aec96d01df1fe9220135a749f1cf/src/main/java/com/tothemoon/repository/QuoteRepository.java#L17-L31) 以 REVISE 记录替换前内容。
- **复现**　发布 €230 的报价，PUT 保存 €250 草稿，再 PUT 保存 €260 草稿，均不发布。检查审计记录。
- **实际影响**　第二次保存也会归档 €250 的未发布内容。REVISE 只能证明发生过编辑。首次发布后若从未编辑，也不会产生对应的完整 REVISE 快照。
- **验收**　正式历史仍只有 €230 的第 1 版。发布 €260 后新增第 2 版，客户端比较两版总额得到 +€30。普通编辑仅记录操作，再次生成分享链接不增版。

## 3. 新版契约差距

以下行为有些符合旧规范，按新版验收时才需要改变。

### Q03 · 高 · 快照生命周期设计缺陷

[RequestQuoteService.java L255–266](https://github.com/hupochuanYoung/garage_bird_backend/blob/7f4957b12fb5aec96d01df1fe9220135a749f1cf/src/main/java/com/tothemoon/service/RequestQuoteService.java#L255-L266) 先保存报价，[RequestQuoteService.java L295–305](https://github.com/hupochuanYoung/garage_bird_backend/blob/7f4957b12fb5aec96d01df1fe9220135a749f1cf/src/main/java/com/tothemoon/service/RequestQuoteService.java#L295-L305) 在发布时才设置三份快照。[QuoteController.java L43–55](https://github.com/hupochuanYoung/garage_bird_backend/blob/7f4957b12fb5aec96d01df1fe9220135a749f1cf/src/main/java/com/tothemoon/controller/QuoteController.java#L43-L55) 中 POST 和 PUT 的 publish 默认均为 false。

**修订后的快照契约**

| 对象 | 写入来源 | 更新规则 |
|---|---|---|
| `quote.customer_snapshot_json` | 复制同车行 Request 的 `customer_snapshot_json` | 客户未建档也可创建。原请求和客户档案后续变动不回写报价。 |
| `quote.vehicle_snapshot_json` | 复制同车行 Request 的 `vehicle_snapshot_json` | 不依赖车辆 ID，不从当前车辆档案补值。 |
| `quote.garage_snapshot_json` 及币种 | 创建时锁定的 Garage | 固定当时的地址、联系方式和币种。公开端仅投影 GarageSnapshot 允许的字段。 |
| `quote_item.service_snapshot` | 新行有 `serviceId` 时读取本车行未删除目录，保存名称、分类、计价方式、预计分钟数。手工行无目录属性。 | 不按服务 ID 猜测关联哪条 request_item。交易描述、单位、数量、单价和税率来自报价输入。保留行 ID 时不刷新目录，换服务或单位须另建行。 |
| `quote_revision.snapshot_json` | 发布时将当前报价、有效行及服务端计价结果按展示顺序一次性保存 | 数组下标表达行顺序。每次正式发布只追加一版，公开读取当前版本，历史查询按指定版本读取。 |

首次 INSERT 前一次性写入三份主表快照，`snapshot_at` 记录报价创建时刻，Request 保留自己的提交时间。编辑、发布、重发和客户决定均不刷新三份主表快照。MVP 不提供手动修正这些快照的 API。所有快照字段只读，客户端传入的同名内容不生效。

**回归场景**　创建草稿后检查三列，随后更改车行地址再发布。新版要求首次 INSERT 前生成车行、客户和车辆快照。客户和车辆来自请求提交内容，允许尚无档案 ID。发布后地址、明细、价格应与发布前预览一致。直接创建并发布失败时，主表、明细、版本和请求状态均回滚。

### R01 · 中 · 需求详情未映射历史服务属性

[RequestMapper.java L22–25](https://github.com/hupochuanYoung/garage_bird_backend/blob/7f4957b12fb5aec96d01df1fe9220135a749f1cf/src/main/java/com/tothemoon/mapper/RequestMapper.java#L22-L25) 未返回服务名称、分类、计价方式、预计分钟数和单位。[RequestQuoteService.java L109–117](https://github.com/hupochuanYoung/garage_bird_backend/blob/7f4957b12fb5aec96d01df1fe9220135a749f1cf/src/main/java/com/tothemoon/service/RequestQuoteService.java#L109-L117) 动态读取目录建议税率。修改目录后再次 GET，`serviceSnapshot` 中的名称、分类、计价方式和预计耗时与独立的 `unit` 均保持提交时的值。defaultVatRateBp 仅为当前报价建议，不得解释为提交时税率。

### Q04 · 中 · 员工端与公开端读取来源不统一

[QuoteMapper.java L18–42](https://github.com/hupochuanYoung/garage_bird_backend/blob/7f4957b12fb5aec96d01df1fe9220135a749f1cf/src/main/java/com/tothemoon/mapper/QuoteMapper.java#L18-L42) 未映射员工端三份主表快照及明细目录属性。[RequestQuoteService.java L358–372](https://github.com/hupochuanYoung/garage_bird_backend/blob/7f4957b12fb5aec96d01df1fe9220135a749f1cf/src/main/java/com/tothemoon/service/RequestQuoteService.java#L358-L372) 公开端在车辆快照为空时回退请求，并从当前明细计算展示数据。

员工查看当前草稿时应从 Quote 和有效明细读取。历史详情和客户链接应从对应正式版本还原金额与展示内容。客户链接另行校验当前令牌、有效期和决定状态。禁止通过公开接口读取其他版本、内部备注或操作人快照。

### Q05 · 高 · 缺少正式版本与工单的确定关联

基线只有报价 ID 和来源明细 ID，无法按发布序号检索历史。修订后复用员工端 `GET /quotes/{id}`，可选 `?revision=2`，两种查询均返回 `QuoteDTO`，见 V7 §2.6.1。接受第 2 版并建单后，验证 job.quoted_revision 为 2，来源报价与车行一致。变更工单明细不改写原版报价。无报价建单时 quote_id 与 quoted_revision 同时为空。

### Q06 · 中 · 版本表落地后需补充删除校验

[RequestQuoteService.java L401–424](https://github.com/hupochuanYoung/garage_bird_backend/blob/7f4957b12fb5aec96d01df1fe9220135a749f1cf/src/main/java/com/tothemoon/service/RequestQuoteService.java#L401-L424) 当前检查状态、首次与最近发布时间、工单及明细引用。新增版本表后，在同一事务内批量查询是否已有正式版本。即使时间戳异常为空，有版本记录也返回 409 QUOTE_PUBLISHED。通过请求间接删除时复用同一规则。保留现有批量错误外层 code = DELETE_CONFLICT，具体原因写入 conflicts。

## 4. 联调回归顺序

| 用例 | 期望 |
|---|---|
| 请求提交后修改客户、车辆或目录，再查看请求 | 提交快照不变，内部备注仅员工可见 |
| 初次发布后改备注，价格不变，再次正式发布 | 两个版本的总额相同，原有效明细 ID 未变 |
| 连续改价后按版本读取 | 仅正式发布增版，前端可比较同币种的两版 pricing.totalCents |
| 发布后编辑草稿，不再发布 | 无参数读取草稿，指定最近版号仍读取已发布内容。不可返回草稿备注或当前操作链接。 |
| 并发发布同一草稿，或发布后重试 PUBLISH | 一条正式记录，版本号连续，不重复生成正式记录 |
| 发布中途失败 | 无残留版本，无半更新的链接、请求状态或报价金额 |
| 旧链接确认、跨车行查看版本、读取不存在版本 | 拒绝访问，不改变决定及工单 |
| 同一批删除中包含曾发布报价 | 全批回滚，父子表删除标记均不变 |

回归测试见 [QuoteWorkflowTest](src/test/java/com/tothemoon/QuoteWorkflowTest.java) 与 [V7ContractTest](src/test/java/com/tothemoon/V7ContractTest.java)。事务、并发、JSONB 约束及复合外键需在 PostgreSQL 验证。按 AGENTS.md 将访问路径放在现有 Controller，业务规则放在 RequestQuoteService，查询放在 Repository。
