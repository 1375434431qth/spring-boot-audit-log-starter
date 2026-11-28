# spring-boot-audit-log-starter

给 Spring Boot 后台系统用的**注解式操作审计**：一个 `@AuditLog` 注解，自动记录「谁、什么时候、对哪个业务对象、做了什么、成功了没有、耗时多久」，并对密码、身份证、手机号、token 这类字段自动脱敏。业务线程永远不被审计拖慢。

[![build](https://github.com/1375434431qth/spring-boot-audit-log-starter/actions/workflows/ci.yml/badge.svg)](https://github.com/1375434431qth/spring-boot-audit-log-starter/actions/workflows/ci.yml)

```xml
<dependency>
  <groupId>com.qintianhong</groupId>
  <artifactId>spring-boot-audit-log-starter</artifactId>
  <version>1.0.0</version>
</dependency>
```

## 为什么需要它

后台系统迟早会遇到这三个问题：

1. 出事之后要查「这条订单是谁改的」，但业务表里没有操作人；
2. 手写审计代码变成每个 service 方法里重复的 20 行 `try/catch + insert`；
3. 审计写库一旦变慢或库挂了，业务接口跟着超时。

这个 starter 的做法是：**注解声明 + AOP 织入 + 内存队列异步批量落库**，业务代码只多一行注解，审计写库和业务彻底解耦。

## 架构

```mermaid
flowchart LR
    A["业务方法<br/>@AuditLog"] -->|AOP Around| B["AuditLogAspect"]
    B -->|"SpEL 解析 bizKey<br/>args JSON 序列化"| C["AuditMasker<br/>敏感字段脱敏"]
    C --> D["AuditDispatcher<br/>有界队列 + 单线程批量"]
    D -->|每 batchSize 条 或 flushIntervalMs| E{"AuditStore"}
    E -->|有 DataSource| F["JdbcAuditStore<br/>batchUpdate 批量写"]
    E -->|无 DataSource| G["LoggingAuditStore<br/>落到日志"]
    D -.->|队列满| H["丢弃并计数<br/>不阻塞业务"]
```

关键取舍：

- **有界队列 + 丢弃**：审计是旁路，宁可丢日志也不能卡业务线程。丢弃数量会打 WARN 日志。
- **单线程消费**：审计写库不需要并行，单线程批量反而吞吐最高，也避免连接池被打满。
- **SpEL 业务键**：`key = "#request.orderNo"` 直接从入参取业务键，不用在业务代码里另写一行。
- **脱敏在序列化之后、入库之前**：JSON 和 query-string 两种形态都能命中。

## 快速开始

1）建表（`src/main/resources/audit_log.sql`，MySQL / PostgreSQL 通用）：

```sql
CREATE TABLE IF NOT EXISTS audit_log (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    module      VARCHAR(64)   NOT NULL,
    action      VARCHAR(128)  NOT NULL,
    biz_key     VARCHAR(256),
    operator    VARCHAR(128),
    args        TEXT,
    result      TEXT,
    success     TINYINT(1)    NOT NULL DEFAULT 1,
    error       VARCHAR(512),
    cost_ms     BIGINT        NOT NULL DEFAULT 0,
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_audit_module_time (module, created_at),
    KEY idx_audit_operator (operator, created_at)
);
```

2）写注解：

```java
@Service
public class OrderService {

    @AuditLog(module = "order", action = "create", key = "#request.orderNo")
    public OrderVO create(OrderRequest request) {
        // 正常业务，一行注释都不用多写
        return orderMapper.insert(request);
    }

    @AuditLog(module = "order", action = "cancel", key = "#orderNo", recordResult = true)
    public void cancel(String orderNo) { ... }
}
```

3）注入当前操作人（默认读 MDC，也可以自己实现）：

```java
@Component
public class SecurityOperatorProvider implements OperatorProvider {
    @Override
    public String currentOperator() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }
}
```

自动装配遵守 `@ConditionalOnMissingBean`，你自己的 `OperatorProvider` / `AuditStore` / `AuditArgumentFormatter` 都会覆盖默认实现。

## 配置项

| 配置 | 默认 | 说明 |
| --- | --- | --- |
| `qth.audit.enabled` | `true` | 总开关 |
| `qth.audit.store` | `jdbc` | `jdbc` 走库，`log` 只打日志 |
| `qth.audit.queue-capacity` | `10000` | 有界队列容量，满了丢弃 |
| `qth.audit.batch-size` | `200` | 单批最多写多少条 |
| `qth.audit.flush-interval-ms` | `1000` | 攒批的最长等待时间 |
| `qth.audit.mask-fields` | password、token、idCard、phone… | 脱敏字段 |
| `qth.audit.table` | `audit_log` | 目标表名 |
| `qth.audit.max-payload-length` | `2000` | 单字段最长字符，超长截断 |

## 扩展开关

| 想做的事 | 做法 |
| --- | --- |
| 写 ES / Kafka / OSS | 实现 `AuditStore`，注册成 Bean |
| 换序列化方式（跳过文件流） | 实现 `AuditArgumentFormatter` |
| 操作人来自 JWT 而不是 MDC | 实现 `OperatorProvider` |
| 审计查询页 | 直接查 `audit_log`，或另建 `AuditQueryService` 走 CQRS |

## 已知边界

- 只支持 Spring AOP 能代理到的调用（同类内部自调用不生效），和 `@Transactional` 的坑一模一样。
- 强一致场景（合规审计必须一条不丢）不适合本 starter 的丢弃策略，应把队列换成本地文件/本地消息表。
- 异步落库意味着「接口返回时审计可能还没入库」，做实时审计大盘需要配合读自己的写延迟。

## Roadmap

- [ ] 审计事件按 `traceId` 关联链路追踪
- [ ] 内置 `audit_log` 归档任务（按月份分区/迁移）
- [ ] 支持 `@AuditLog` 声明 `before/after` 快照 diff

## License

MIT
