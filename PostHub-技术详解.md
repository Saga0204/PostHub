# PostHub — 图片社区全栈项目技术详解

## 项目概览

PostHub 是一个仿小红书的图片/帖子分享社区平台，采用 **Spring Cloud 微服务 + Vue3** 前后端分离架构。

| 维度 | 技术选型 |
|------|---------|
| 后端框架 | Spring Boot 2.7.18 + Spring Cloud 2021.0.9 |
| 语言 | Java 8 |
| 服务注册 | Netflix Eureka |
| API 网关 | Spring Cloud Gateway |
| 身份认证 | Sa-Token 1.44.0（基于 Redis 的 Token 认证） |
| 数据库 | MySQL 8.0 |
| 缓存 | Redis（单级缓存） |
| ORM | MyBatis（无 MyBatis-Plus） |
| 消息队列 | RabbitMQ（手动 ACK + 重试） |
| 分布式锁 | Redisson 3.23.5 |
| 密码加密 | BCrypt（Spring Security Crypto） |
| 分布式 ID | 雪花算法（Snowflake），自实现 5+5+12 位 |
| 前端框架 | Vue 3（Composition API）+ Vue Router + Vite |
| 前端状态 | reactive 响应式 store（无 Pinia/Vuex） |
| HTTP 客户端 | Axios（拦截器统一处理 Token 和错误） |

---

## 一、用户系统

### 1.1 注册

**实现类**：`UserServiceImpl.register()`

**流程**：
1. 校验用户名、密码非空
2. 查 `t_user` 表确认用户名未被注册
3. 使用 `BCryptPasswordEncoder.encode()` 对密码进行不可逆哈希
4. `SnowflakeIdGenerator.nextId()` 生成 18 位分布式主键
5. 写入 MySQL `t_user` 表，`status=1`（正常）、`deleted=0`

**技术要点**：
- BCrypt 使用 `$2a$10$` 前缀，10 轮加盐哈希，无法反向破解
- 即使数据库泄露，密码也不会明文暴露
- 雪花 ID 保证分布式环境下主键全局唯一，无需数据库自增

---

### 1.2 登录

**实现类**：`UserServiceImpl.login()`

**流程**：
1. 根据用户名查 `t_user` 表
2. 检查账号状态（`status=0` 为禁用）
3. `BCryptPasswordEncoder.matches()` 比对密码
4. `StpUtil.login(userId)` 生成 Sa-Token
5. Sa-Token 自动将 Token 写入 Redis
6. 返回 Token 和用户信息给前端

**Token 存储链路**：
```
前端 localStorage → Axios 拦截器 → 请求头 satoken → Gateway SaReactorFilter → Redis 校验
```

**关键配置** (`gateway/application.yml`)：
```yaml
sa-token:
  token-name: satoken      # 前端通过此 header 名传递 Token
  timeout: 86400           # Token 有效期 24 小时
  is-read-redis: true      # 必须在 Gateway 端从 Redis 读取校验
```

**为什么不是 JWT**：Sa-Token 将 Token 存在 Redis 服务端，可以随时踢人下线、使 Token 失效；JWT 是无状态的，签发后无法主动失效。

---

### 1.3 个人资料编辑

**实现类**：`UserServiceImpl.updateUser()`

支持修改：昵称、邮箱、手机号、性别、签名。直接更新 MySQL，`updateTime` 自动刷新。

前端编辑面板位于 `Profile.vue`，使用 `reactive` 绑定表单，保存时调用 `PUT /api/user/update`。

---

### 1.4 头像上传

**后端接口**：`POST /api/user/avatar`（`UserController.uploadAvatar()`）

**上传流程**：
1. 接收 `MultipartFile`，校验非空
2. 提取文件后缀，生成文件名：`avatar_{userId}_{timestamp}.{ext}`
3. 保存到本地磁盘：`C:/Users/13061/Desktop/0521/uploads/avatar/`
4. 更新 `t_user.avatar` 字段为相对路径 `avatar/xxx.jpg`
5. 刷新 Redis 用户缓存 `user:profile:{userId}`（JSON 序列化，TTL 30min）

**静态文件访问链路**：
```
浏览器 → /uploads/avatar/xxx.jpg
  → Vite Dev Proxy (/uploads → localhost:8080)
    → Spring Cloud Gateway (/uploads/** → lb://user-service)
      → user-service WebMvcConfig (/uploads/** → file:./uploads/)
```

user-service 和 content-service 各自有 `WebMvcConfig` 将 `/uploads/**` URL 映射到同一物理目录，通过 Gateway 统一路由对外暴露。

**前端交互**：
- 编辑面板内虚线框区域，点击触发 `<input type="file" accept="image/*">`
- 选择文件后**立即上传**（不等保存按钮），使用 `FormData` 包装
- 上传成功后调用 `loadProfile()` 刷新页面数据和 auth store
- 全局 CSS `.avatar-img`：圆形裁剪 + `object-fit: cover`

**头像展示策略**（全站统一）：
```html
<!-- 有头像显示图片，无头像退化为首字母 -->
<div class="avatar" :style="item.avatar ? {} : { background: color }">
  <img v-if="item.avatar" :src="'/uploads/' + item.avatar" class="avatar-img" />
  <span v-else>{{ initial }}</span>
</div>
```
此模式应用于：导航栏、个人主页、他人主页、帖子卡片、帖子详情、评论区、关注/粉丝列表、共同关注、推荐用户。

---

## 二、关注系统

### 2.1 核心架构：Redis 优先 + MQ 异步持久化

**设计原则**：关注/取关操作以 Redis 为**唯一真实数据源**，MySQL 仅作为异步持久化备份。前端读取**只查 Redis，不查 MySQL**。

**Redis 数据结构**：
| Key | 类型 | 含义 |
|-----|------|------|
| `user:following:{userId}` | Set | 该用户关注了哪些人 |
| `user:followers:{userId}` | Set | 该用户被哪些人关注 |

### 2.2 关注流程

**实现类**：`UserServiceImpl.follow()`

1. 校验不能关注自己
2. 查 `user:following:{userId}` Set 是否已包含目标用户（防重复关注）
3. `SADD user:following:{userId} followUserId` — 记录"我关注了谁"
4. `SADD user:followers:{followUserId} userId` — 记录"谁关注了我"
5. 发送 RabbitMQ 消息 `{userId}:{followUserId}:1` → `FollowPersistenceListener` 消费写入 MySQL

### 2.3 取关流程

1. `SREM` 两个 Redis Set
2. 发送 MQ 消息 `{userId}:{followUserId}:0` → 消费者删除 MySQL 行

### 2.4 读取流程

- `getFollowingList()` / `getFollowerList()` / `isFollowed()` / `getMutualFollows()`
- **全部只读 Redis**，通过 `SMEMBERS` / `SISMEMBER` / `SINTER` 实现
- 如果 Redis 数据丢失 → 返回空列表（即使 MySQL 有数据）

### 2.5 Redis 重启后的恢复

**恢复机制**（`UserServiceImpl.restoreFollowingSetIfNeeded()`）：与互动系统相同模式——在 `follow()` 和 `unfollow()` 开头检查 `user:following:{userId}` 是否存在。若不存在，获取 Redisson 分布式锁，从 `t_follow` 查出该用户的所有关注关系，恢复到 Redis（同时恢复 `user:following:` 和 `user:followers:` 双向数据）。

---

### 2.6 共同关注

**原理**：取"我关注的人"和"目标用户关注的人"的**交集**（`SINTER`）。

```java
Set<String> mutualIds = stringRedisTemplate.opsForSet()
    .intersect(KEY_FOLLOWING + userId, KEY_FOLLOWING + targetUserId);
```

得到共同关注用户 ID 后，批量查 `t_user` 获取头像、昵称。

---

### 2.7 推荐用户（可能认识的人）

**实现类**：`UserServiceImpl.getSuggestedUsers()`

**算法**：基于**二度人脉**的协同过滤

1. 获取我的所有关注者 `user:following:{userId}`
2. 遍历每个关注者，获取他们的关注者 `user:following:{eachFolloweeId}`
3. 统计每个"候选用户"出现的次数（被几个我的关注者共同关注）
4. 排除：我自己、我已经关注的
5. 按共同关注人数降序排列
6. 不足时用随机用户补齐（`ORDER BY RAND()` 查询未关注的用户）

---

## 三、内容发布系统

### 3.1 帖子上传

**实现类**：`PostServiceImpl.upload()`

**流程**：
1. 接收标题、描述、标签、分类、正文、图片数组（`MultipartFile[]`）
2. 图片逐个保存到 `uploads/images/`，生成 JSON 数组 `["img_xxx.jpg", "img_yyy.jpg"]`
3. `SnowflakeIdGenerator` 生成帖子 ID
4. 写入 `t_post` 表，`status=1`（直接发布，无需审核）
5. 帖子加入 Redis 热门 ZSet `post:hot`（初始 score=0，靠浏览量后续提升排名）

**图片存储**：本地文件系统，路径 `C:/Users/13061/Desktop/0521/uploads/images/`，通过 content-service 的 `WebMvcConfig` 对外提供静态服务。

---

### 3.2 帖子详情与缓存策略

**缓存 Key**：`video:detail:{postId}`（历史命名，沿用自视频平台时期）

**读取流程（Cache-Aside 模式）**：
1. 查 Redis 缓存 `video:detail:{postId}`
2. 命中 → 解析 JSON 直接返回
3. 未命中 → 获取 Redisson 分布式锁 → 双重检查 → 查 MySQL → 写入 Redis → 返回

**缓存雪崩防护**：
```java
// CACHE_EXPIRE_BASE = 30 (分钟)
// jitter = random(0, baseTtlMinutes/5) = random(0, 6) 分钟
long ttl = baseTtlMinutes + ThreadLocalRandom.current().nextInt((int)(baseTtlMinutes / 5));
// 30分钟 + 随机 0~6 分钟抖动，避免大量缓存同时过期
```

**缓存穿透防护**：对不存在的帖子缓存特殊标记 `"NULL"`，TTL 60 秒 + 随机 0~10 秒。

**缓存击穿防护**：未命中时获取 Redisson 分布式锁 `cache:lock:post:{id}`（`lock.lock(5, TimeUnit.SECONDS)` 5 秒超时），只有获取锁的线程回源查 MySQL。锁释放前检查 `isHeldByCurrentThread()` 避免锁过期抛异常。

---

### 3.3 分类系统

帖子分为预设分区（生活、美食、旅行、科技等），存储在 `t_post_category` 表。

分类列表做了 Redis 缓存：`categories:all` → JSON 字符串，TTL 60 分钟。

---

### 3.4 全文搜索

**实现**：SQL `LIKE` 模糊匹配（`WHERE title LIKE '%keyword%' OR description LIKE '%keyword%'`）

支持排序方式：`create_time`（最新）、`view_count`（最热）。

搜索历史：存储于 Redis List `user:searchHistory:{userId}`，`LPUSH` + `LTRIM` 保持最多 20 条，去重后插入头部。不写 MySQL。

---

## 四、推荐系统

### 4.1 首页推荐 (`/api/content/recommend`)

**实现类**：`RecommendServiceImpl.recommend()`（从 `PostExtController` 中抽出，Controller 仅 9 行委派代码）

**三阶段推荐逻辑**：

**阶段一：未登录 → 热门兜底**
```
recommendForGuest() → Redis ZSet post:hot 按分数降序
```

**阶段二：已登录但无历史互动 → 热门兜底**
```
查询 Redis Set user:likedPosts:{userId} 和 user:favoritedPosts:{userId}
二者均为空 → 返回热门
```

**阶段三：已登录且有互动 → 标签匹配**
```
1. 从 Redis 获取用户点赞/收藏过的帖子 ID
2. 查 MySQL 获取这些帖子的 tags 字段
3. 提取所有标签（按逗号/分号/空格分割）
4. SQL 查询: WHERE tags LIKE '%tag1%' OR tags LIKE '%tag2%' ...
5. 排除: 自己发的帖子、已互动过的帖子
6. 结果不足一页 → 用热门帖子补齐
7. 统一内存分页
```

**关键 SQL 防注入**：使用 `JdbcTemplate` 参数化查询，`?` 占位符 + 参数数组。

---

### 4.2 关注流 (`/api/content/following`)

获取当前用户关注的所有人 → 查这些人的帖子 → 按时间倒序分页。

### 4.3 热门榜单

**Redis ZSet 实现**：`post:hot`（Sorted Set）
- Score = `view_count`（浏览量），按浏览量降序排名
- 服务启动时 `CachePreheater` 从 MySQL 加载已有帖子预热（同时恢复计数器 key）
- 新帖子上传时自动加入 ZSet（初始 score=0）
- 每 10 分钟全量重建一次（`@Scheduled(cron = "0 */10 * * * *")`）：先写临时 key `post:hot:temp` → 再 `RENAME` 原子切换，避免 `DELETE` 到重建之间的空窗期。`CachePreheater` 启动预热同此机制

---

## 五、互动系统（点赞、投币、收藏）

### 5.1 核心架构：Redis Lua 原子操作

**设计原则**：所有互动操作通过 **Redis Lua 脚本** 原子执行，保证"判断 + 写入"的原子性。结果立即返回前端，MQ 异步持久化到 MySQL。

### 5.2 点赞（Like）

**Lua 脚本逻辑**：
```lua
-- KEYS[1] = user:like:video:{postId}  (该帖子被哪些人点赞)
-- KEYS[2] = video:likeCount:{postId}  (点赞计数)
-- KEYS[3] = user:likedPosts:{userId}  (该用户点赞了哪些帖子，反向索引)
-- ARGV[1] = userId, ARGV[2] = postId

local exists = redis.call('SISMEMBER', KEYS[1], userId)
if exists == 1 then
    redis.call('SREM', KEYS[1], userId)    -- 取消点赞
    redis.call('DECR', KEYS[2])            -- 计数 -1
    redis.call('SREM', KEYS[3], postId)    -- 移除反向索引
    return 0  -- 返回新状态: 未点赞
else
    redis.call('SADD', KEYS[1], userId)    -- 点赞
    redis.call('INCR', KEYS[2])            -- 计数 +1
    redis.call('SADD', KEYS[3], postId)    -- 添加反向索引
    return 1  -- 返回新状态: 已点赞
end
```

**为什么用 Lua**：`SISMEMBER` 检查 + `SADD/SREM` 写入是两个 Redis 命令，不用 Lua 会有竞态条件——两个并发请求都判断为"未点赞"，导致重复点赞。Lua 在 Redis 服务端原子执行，天然线程安全。

**反向索引的作用**：`user:likedPosts:{userId}` 记录了用户点赞的所有帖子，用于：
- 前端判断帖子是否已点赞（批量查询）
- 推荐系统排除已互动的帖子
- "我点赞的帖子"列表

### 5.3 投币（Coin）

**Lua 脚本逻辑**：
```lua
-- KEYS[1] = user:coin:video:{postId}  (Hash: userId → coinAmount)
-- KEYS[2] = video:coinCount:{postId}  (投币计数)
local total = redis.call('HINCRBY', KEYS[1], userId, amount)
if total > 2 then
    redis.call('HINCRBY', KEYS[1], userId, -amount)  -- 回滚
    return -1  -- 超过单用户投币上限(2)
else
    redis.call('INCRBY', KEYS[2], amount)
    return total
end
```

每个用户对同一帖子最多投 2 个币。

### 5.4 收藏（Favorite）

逻辑与点赞相同，采用独立的 Set/计数器/反向索引：
- `user:favorite:video:{postId}` — 谁收藏了该帖子
- `video:favoriteCount:{postId}` — 收藏计数
- `user:favoritedPosts:{userId}` — 该用户收藏了哪些帖子

### 5.5 幂等性保障

除 Lua 脚本外，还有 `RedisIdempotentUtil` 作为前置幂等检查：
- Key 格式：`idempotent:{userId}:{bizId}`
- 写入 `SET key 1 NX EX 10`（10 秒内同一操作不可重复）
- 业务执行完毕后调用 `releaseLock()` 主动删除幂等标记

### 5.6 MQ 异步持久化

Lua 脚本执行成功后立即返回 HTTP 200，同时发送 RabbitMQ 消息。消费者 `InteractListener` 异步写入 MySQL。每个消费者方法加 `@Transactional(rollbackFor = Exception.class)`，保证 insert + 更新计数 + 创建通知在同一事务中——任一步失败则全部回滚，配合 `basicNack` 重新入队重试。

**双写一致性**：Redis 是"真实状态"，MySQL 是"最终一致"。即使 MQ 消息丢失，Redis 中的数据依然正确，不影响用户体验。

### 5.7 Redis 重启后的恢复机制

**问题**：Redis 无持久化，重启后所有互动 Set/Hash 丢失，但 MySQL 保留了完整数据。

**恢复机制**（`InteractRecoveryService`，从 `InteractServiceImpl` 中抽出）：
```java
// 每次执行 Lua 脚本前调用
restoreLikeSetIfNeeded(videoId) {
    if (!redisTemplate.hasKey("user:like:video:" + videoId)) {
        RLock lock = redissonClient.getLock("restore:like:" + videoId);
        lock.lock(5, TimeUnit.SECONDS);          // 5 秒超时
        try {
            if (!redisTemplate.hasKey(key)) {    // 双重检查
                List<Like> likes = likeMapper.selectByVideoId(videoId);
                for (Like like : likes) {
                    redisTemplate.opsForSet().add(key, like.getUserId());
                }
            }
        } finally {
            if (lock.isHeldByCurrentThread()) {  // 安全检查
                lock.unlock();
            }
        }
    }
}
```

分布式锁确保多实例并发恢复时只有一个执行，`hasKey()` 双重检查避免重复恢复，`isHeldByCurrentThread()` 防止锁过期抛异常。

**恢复范围**：
- 自动恢复：点赞/收藏/投币/关注，全部支持从 MySQL 恢复

---

## 六、评论系统

### 6.1 架构

评论不走 Redis Lua，直接写 MySQL。因为评论是新增记录而非状态切换，不涉及并发竞态。

**写入流程**：
1. 校验登录 + 内容非空
2. Snowflake 生成评论 ID
3. 写入 `t_comment` 表（`parent_id=0` 为一级评论，非 0 为回复）
4. 更新 `t_post.comment_count`
5. 发送 MQ 消息创建通知给帖子作者

**查询**：`t_comment` JOIN `t_user` 获取评论者用户名、昵称、头像，按时间倒序分页。

### 6.2 评论头像

`CommentMapper.xml` 中 SELECT 语句通过 `LEFT JOIN t_user` 一并查出 `u.avatar`，使评论区的头像也能展示真实图片。

---

## 七、通知系统

### 7.1 通知类型

- 点赞通知（type=1）
- 投币通知（type=2）
- 收藏通知（type=3）
- 评论通知（由 `InteractListener` 消费评论 MQ 消息时创建）

关注操作不产生通知。

### 7.2 实现

**写入**：MQ 消费者（`InteractListener`）处理互动消息时同步调用 `NotificationService.createNotification()`，直接写入 `t_notification` 表，同时 `INCR` Redis key `user:unreadCount:{userId}`。通知不经过二次 MQ 投递。

**自通知过滤**：`createNotification()` 中判断 `userId.equals(senderId)`，跳过给自己的操作发通知。

**读取**：查 MySQL `t_notification` 分页获取列表。未读数从 Redis `user:unreadCount:{userId}` 读取。

**标记已读**：点击通知后调用 `/api/notification/read/{id}` 更新 `is_read = 1`，并 `DECR` Redis 未读计数。

---

## 八、稍后再看（Bookmark）与阅读历史

### 8.1 稍后再看

**存储**：Redis ZSet `user:bookmark:{userId}`（Score = 添加时间戳）+ MQ 异步持久化到 `t_bookmark`。

**读取**：查 Redis ZSet → 按 Score 倒序 → 批量获取帖子详情。

**去重**：`ZADD` 天然覆盖同一 member（帖子 ID），不会重复。

### 8.2 阅读历史

**记录**：`ReadHistoryService.recordRead()` → ZSet `user:readHistory:{userId}` → MQ 异步落库 `t_read_history`。MQ 发送失败时降级为同步写 MySQL。

**读取**：按时间倒序分页（`ZREVRANGE`）。同时自动从书签中移除已读帖子。

---

## 九、高并发设计

### 9.1 Redis Lua 原子操作

点赞/投币/收藏的"判断+写入"复合操作在 Redis 服务端单线程原子执行，消除竞态条件。每次操作只需一次网络往返。

### 9.2 缓存策略（防雪崩/穿透/击穿）

| 问题 | 解决方案 |
|------|---------|
| 缓存雪崩 | TTL 加随机抖动（30min + 0~6min），TimeUnit.MINUTES |
| 缓存穿透 | 空值缓存 60 秒 |
| 缓存击穿 | Redisson 分布式锁，仅一个线程回源查 MySQL |

### 9.3 MQ 削峰

互动操作、浏览计数等高频写操作不直接写 MySQL，通过 RabbitMQ 异步批量写入，避免数据库压力。

### 9.4 接口幂等

`RedisIdempotentUtil` 通过 `SET key 1 NX EX 10`（Redis `SETNX` + 过期时间）为每个写操作设置 10 秒的幂等标记，重复请求直接拦截。

Key 格式：`idempotent:{userId}:{bizId}`。`tryLock()` 返回 true 才执行业务，执行完调用 `releaseLock()` 删除标记。

---

## 十、分布式基础设施

### 10.1 Snowflake 雪花 ID

**自实现**（`SnowflakeIdGenerator`）：5-bit worker + 5-bit datacenter + 12-bit 序列号。

生成的 ID 为 18 位 `BIGINT`。**关键注意事项**：JavaScript `Number` 类型最大安全整数为 `2^53 ≈ 9×10^15`，Snowflake ID 超出此范围。前端必须将 ID 作为**字符串**传递，不能使用 `Number()` 转换。

### 10.2 Eureka 服务注册与发现

- Eureka Server 运行在 7777 端口
- 各微服务启动后向 Eureka 注册
- Gateway 通过 `lb://service-name` 实现客户端负载均衡
- content-service 通过 `@LoadBalanced RestTemplate` + `UserClient` 调用 user-service 的批量查询接口（替代了原来的直读 `t_user` 表）

**启动顺序**：Eureka → 业务服务（user/content/interact）→ Gateway

### 10.3 Spring Cloud Gateway

**路由配置**：
| 路径 | 目标服务 |
|------|---------|
| `/api/user/**` | user-service:8081 |
| `/api/content/**` | content-service:8082 |
| `/api/interact/**` | interact-service:8083 |
| `/api/notification/**` | interact-service:8083 |
| `/uploads/**` | user-service:8081 |

**Sa-Token 认证过滤器**（`SaReactorFilter`）：
- 拦截所有请求 `/**`
- 从请求头 `satoken` 读取 Token
- 从 Redis 校验 Token 有效性（`is-read-redis: true`）
- 需登录的路径由 `pathcollect-spring-boot-starter` 在启动时收集（扫描 `@LoginCheck` 注解），注入到过滤器的 `pathSet` 中。`@LoginCheck` 注解在运行时不起作用——Gateway 不会动态扫描它

**令牌桶限流**：全局 `RequestRateLimiter` 过滤器，基于 Redis 实现。按 IP + 接口路径维度限流，每秒补充 10 个令牌、突发容量 20。超限返回 429，防止恶意刷接口。

**优雅下线**：所有服务配置 `server.shutdown: graceful`，收到终止信号后等待正在处理的请求完成再退出。

### 10.4 RabbitMQ 异步通信

**交换机**：3 个 Topic Exchange（`true, false` = 持久化、不自动删除）
| 交换机 | 用途 |
|--------|------|
| `video.interact.exchange` | 互动操作（点赞/投币/收藏/评论/关注） |
| `video.video.exchange` | 视频/内容操作（播放量、书签、阅读历史） |
| `video.barrage.exchange` | 弹幕（历史遗留，已废弃） |

**队列与路由**：

| 队列 | Routing Key | 消费者 |
|------|-----------|--------|
| `video.interact.like.queue` | `interact.like` | `InteractListener` (interact-service) |
| `video.interact.coin.queue` | `interact.coin` | `InteractListener` |
| `video.interact.favorite.queue` | `interact.favorite` | `InteractListener` |
| `video.interact.comment.queue` | `interact.comment` | `InteractListener` |
| `video.interact.follow.queue` | `interact.follow` | `FollowPersistenceListener` (user-service) |
| `video.play.count.queue` | `video.play.count` | `ViewCountListener` (content-service) |
| `video.content.bookmark.queue` | `content.bookmark` | `ContentPersistenceListener` (content-service) |
| `video.content.readhistory.queue` | `content.readhistory` | `ContentPersistenceListener` |

**可靠性保障**：
- 所有队列声明为 `durable`（持久化）
- 每条队列配置了**死信交换机**（`video.dlx.exchange` + `video.dlx.queue`），失败消息进入 DLQ
- 消费者**手动 ACK**：成功 `channel.basicAck(deliveryTag, false)`，失败 `channel.basicNack(deliveryTag, false, true)`（拒绝单条 + 重新入队）

---

## 十一、数据库设计要点

### 11.1 核心表

| 表名 | 用途 |
|------|------|
| `t_user` | 用户（BCrypt 密码、头像、昵称、性别等） |
| `t_follow` | 关注关系（`user_id` + `follow_user_id`） |
| `t_post` | 帖子主表（标题、内容、图片 JSON、标签、各计数器） |
| `t_post_category` | 帖子分区 |
| `t_like` | 点赞记录（**列名 `video_id`，历史遗留**） |
| `t_coin` | 投币记录（同上，`video_id`） |
| `t_favorite` | 收藏记录（同上，`video_id`） |
| `t_comment` | 评论（支持 `parent_id` 楼中楼回复） |
| `t_bookmark` | 稍后再看 |
| `t_read_history` | 阅读历史 |
| `t_notification` | 通知 |
| `t_search_history` | 搜索历史（**未被代码使用**，实际存储在 Redis List） |

### 11.2 设计规范

- 所有主键使用 Snowflake `BIGINT`（18 位）
- 通用字段：`create_time`、`update_time`、`deleted`（逻辑删除）
- 密码 BCrypt 加密存储
- 互动表使用 `user_id` + `video_id` 联合唯一索引防重

---

## 十二、前端架构

### 12.1 路由

| 路径 | 页面 | 需登录 |
|------|------|--------|
| `/` | 首页（推荐/关注流） | 否 |
| `/hot` | 热门榜单 | 否 |
| `/search` | 搜索结果 | 否 |
| `/login` | 登录 | — |
| `/register` | 注册 | — |
| `/upload` | 投稿 | 是 |
| `/post/:id` | 帖子详情 | 否 |
| `/profile` | 个人中心 | 是 |
| `/user/:userId` | 他人主页 | 否 |

### 12.2 Axios 拦截器

**请求拦截器**：从 localStorage 读取 Token → 设置 `config.headers.satoken = token`

**响应拦截器**：
```javascript
// 成功: 检查 code === 200 → 返回 res.data
// 失败: 检查 code === 401 → reject('AUTH')（不跳转，由各页面自行处理）
```

### 12.3 状态管理

不使用 Pinia/Vuex，采用 Vue 3 `reactive` + `localStorage` 的轻量方案。

`store/auth.js` 的 `useAuth()` 返回 `{ state, setLogin, setLogout, updateProfile }`，各组件通过 `const auth = useAuth()` 获取响应式登录状态。

### 12.4 头像显示

全站统一的条件渲染模式：有 `avatar` 字段 → `<img>` 显示真实图片（`/uploads/{avatar}`），无 → 首字母圆圈。全局 CSS `.avatar-img` 控制圆形裁剪和填充。

---

## 十三、关键面试问答角度

### Q: 为什么用 Sa-Token 而不是 JWT？
JWT 无状态，签发后无法主动失效；Sa-Token 将 Token 存在 Redis，支持随时踢人下线、角色权限变更即时生效。

### Q: 点赞为什么用 Redis Lua？
`SISMEMBER` + `SADD` 是"先查后写"，非原子操作。高并发下两个请求同时判断"未点赞"都会执行 `SADD`，导致重复点赞。Redis 单线程执行 Lua 脚本保证原子性。

### Q: Redis 重启后数据丢失怎么办？
互动数据（点赞/收藏/投币）和关注数据都有自动恢复机制：每次写操作前检查 `hasKey()`，若 key 不存在则从 MySQL 加载数据，通过 Redisson 分布式锁 + 双重检查保证单线程恢复。恢复逻辑统一抽取到 `InteractRecoveryService` 和 `UserServiceImpl.restoreFollowingSetIfNeeded()`。

### Q: 推荐算法怎么做的？
基于内容的标签匹配 + 二度人脉协同过滤 + 热门兜底。已登录用户提取互动帖子的标签，匹配相似帖子，不足时用热门补齐。

### Q: 缓存雪崩怎么防？
每个 key 的 TTL 加随机抖动（30 分钟 + `random(0, 6)` 分钟），避免大量缓存同时过期。热点帖子在启动时通过 `CachePreheater` 预热到 Redis ZSet。另外还做了空值缓存防穿透、分布式锁防击穿。

### Q: 分布式 ID 为什么不用 UUID？
UUID 无序，MySQL InnoDB 插入时页分裂严重，性能差。Snowflake 自增趋势更友好。

### Q: 怎么防止接口被刷？
Gateway 有全局 `RequestRateLimiter` 令牌桶限流，基于 Redis 实现，按 IP + 接口路径维度，每秒 10 个令牌、突发 20 个。超限返回 429。

### Q: 微服务之间怎么通信？直接查别的服务的数据库可以吗？
不可以。content-service 不直查 `t_user` 表，通过 `@LoadBalanced RestTemplate` 调 user-service 的 `POST /api/user/batch` 批量接口。跨服务只能走 API，避免数据库层面耦合。
