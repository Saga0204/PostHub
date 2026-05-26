# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Quick Reference

```bash
# Backend (from backend/)
mvn clean package -DskipTests           # Build all modules
# IMPORTANT: start Eureka first, then other services, Gateway last
# Run each service with java -jar (NOT mvn spring-boot:run — jars get locked on Windows)
java -jar eureka-service/target/eureka-service-1.0.0.jar &
# Wait for Eureka to start (check log for "Started Eureka Server"), then:
java -jar user-service/target/user-service-1.0.0.jar &
java -jar content-service/target/content-service-1.0.0.jar &
java -jar interact-service/target/interact-service-1.0.0.jar &
java -jar gateway/target/gateway-1.0.0.jar &

# Frontend (from frontend/)
npm run dev                             # Dev server (default port 3000, proxy /api → localhost:8080)
npm run build                           # Production build to dist/

# Infrastructure
# MySQL: video_community DB on localhost:3306 (root/1306115058)
# Redis: localhost:6379
# RabbitMQ: localhost:5672 (guest/guest) — Windows service is broken, start manually:
#   set ERLANG_HOME=D:/Environments/Erlang OTP
#   D:/Environments/RabbitMQ/rabbitmq_server-3.11.15/sbin/rabbitmq-server.bat -detached
# Init DB: mysql -uroot -p1306115058 < backend/init.sql
```

## Architecture

Post/Image community platform (仿小红书) — Spring Cloud microservices + Vue3.

**Eureka service discovery** — Gateway routes use `lb://service-name` to load-balance across instances.

| Service | Port | Purpose |
|---|---|---|
| eureka-service | 7777 | Netflix Eureka Server — service registry & discovery |
| gateway | 8080 | Spring Cloud Gateway + Sa-Token auth filter (SaReactorFilter), CORS |
| user-service | 8081 | Register/login (BCrypt + Sa-Token), follow/unfollow, profile, mutual follows |
| content-service | 8082 | Post CRUD, upload, categories, search, recommend, bookmark, read-history, Caffeine+Redis cache |
| interact-service | 8083 | Like/coin/favorite/comment (Redis Lua), notification system |
| common | — | Result<T>, SnowflakeIdGenerator, GlobalExceptionHandler, MqConstants, RedisConstants |

**Gateway routes** (application.yml): `/api/user/**`→8081, `/api/content/**`→8082, `/api/interact/**`→8083, `/api/notification/**`→8083, `/uploads/**`→8081 (static files: avatars, images).

**Frontend:** Vite dev server proxies `/api` → `http://localhost:8080` and `/uploads` → `http://localhost:8080` (gateway). Port may vary (check `netstat -ano | grep LISTENING`).

## Auth (Sa-Token, NOT JWT)

Login issues token via `StpUtil.login(userId)`. Client stores token in localStorage.

**Request flow:** Login → Sa-Token writes token to Redis + returns to client → Axios interceptor sends token as `config.headers.satoken = token` (NOT `Authorization: Bearer`) → Gateway `SaReactorFilter` reads token from Redis via `is-read-redis: true`.

**Critical config** (`gateway/application.yml`):
```yaml
sa-token:
  token-name: satoken
  timeout: 86400
  is-read-redis: true    # REQUIRED — without this, Gateway can't validate tokens
```

**Auth-required paths** are hardcoded in `SaTokenFilterConfig.java` via `SaRouter.match(...).check(r -> StpUtil.checkLogin())`. When adding a new auth-required endpoint, add its path there. The `@LoginCheck` annotation on controllers is decorative (from the custom starter) — the gateway does NOT scan it dynamically.

**401 handling:** SaReactorFilter returns `{"code":401,"message":"Not Login"}` → Axios response interceptor checks `code === 401` → rejects with `Error('AUTH')`. The interceptor does NOT redirect to /login on 401 (just rejects).

## Database

MySQL `video_community`, key tables:
- `t_user`, `t_follow` — user & social
- `t_post`, `t_post_category` — content (replaces old t_video)
- `t_bookmark` — "稍后再看" (replaces old t_watch_later)
- `t_read_history` — reading history (replaces old t_play_history)
- `t_like`, `t_coin`, `t_favorite`, `t_comment` — interactions
- `t_notification` — notification system

All PKs are Snowflake `BIGINT` (18 digits). **CRITICAL: Snowflake IDs exceed JavaScript's Number.MAX_SAFE_INTEGER (2^53 ≈ 9×10^15). Never use `Number()` on IDs in frontend — pass them as strings.**

**Column name gotcha:** `t_like`, `t_favorite`, and `t_coin` use `video_id` column (legacy name from video platform days). Queries referencing these tables must use `video_id`, NOT `post_id`.

## Key Design Patterns

**Caching:** Post detail → Redis (30min + random jitter for avalanche prevention); Hot ranking → Redis ZSet `post:hot` (preheated at startup via `CachePreheater`, new posts added on upload); Bookmark/ReadHistory → Redis ZSet with MQ async persistence to MySQL.

**Redis Lua scripts** (`InteractServiceImpl`): Like, coin, favorite toggle use Lua scripts atomically. Each also maintains an inverse index Set (e.g., `user:likedPosts:{userId}`) for efficient lookups.

**MQ async consistency:** Interact events, bookmark/read-history writes, and play-count updates go through RabbitMQ. HTTP response returns immediately from Redis state; consumers persist to MySQL asynchronously. Manual ACK with retry (`basicNack` on failure).

**Snowflake IDs:** `SnowflakeIdGenerator` in common module — 5-bit worker + 5-bit datacenter + 12-bit sequence.

**File uploads:** Stored locally under `C:/Users/13061/Desktop/0521/uploads/`. Both content-service (post images) and user-service (avatars) serve static files via `WebMvcConfig` mapping `/uploads/**` → the upload directory. Gateway routes `/uploads/**` → `lb://user-service` for unified access.

**Idempotency:** `RedisIdempotentUtil` checks operation keys before every write. Pattern: `{type}:{userId}:{targetId}`.

## Important Implementation Details

- **Java 8** + Spring Boot 2.7.18 + Spring Cloud 2021.0.9
- **Sa-Token 1.44.0** — gateway uses `sa-token-reactor-spring-boot-starter`, services use `sa-token-spring-boot-starter` + `sa-token-redis-template`
- **Redisson 3.23.5** — MUST use `redisson-spring-data-27` (exclude `redisson-spring-data-31` which requires Spring Data 3.x)
- **MyBatis** (no MyBatis-Plus), **Lombok**, **Hutool**, **Knife4j**
- `JdbcTemplate` used in content-service and interact-service for cross-table queries
- Use `jdbcTemplate.queryForList()` instead of `queryForMap()`/`queryForObject()` for queries that may return empty results
- Keep the project lightweight: no SEATA, no read-write splitting, no link tracing
- `t_follow` uses columns `user_id` + `follow_user_id` (not follower/followee)
- Gateway `allow-bean-definition-overriding: true` and `web-application-type: reactive` are required to resolve Sa-Token bean conflicts

## Redis Restart & Data Recovery

Redis has no persistence configured — all keys are lost on restart. This creates a **consistency gap** because the Lua scripts in `InteractServiceImpl` operate exclusively on Redis data, while MySQL retains the ground truth.

**What survives a restart:**
- MySQL tables (`t_like`, `t_favorite`, `t_coin`, `t_post`) — intact
- `CachePreheater` (runs on content-service startup) — restores **counter keys only** (`video:likeCount:`, `video:coinCount:`, `video:favoriteCount:`) for hot posts

**What is lost and NOT auto-restored:**
- `user:like:video:{videoId}` Set — who liked each video
- `user:favorite:video:{videoId}` Set — who favorited each video
- `user:coin:video:{videoId}` Hash — userId → coin amount per video
- `user:likedPosts:{userId}` and `user:favoritedPosts:{userId}` inverse index Sets

**Recovery mechanism (`InteractServiceImpl`):** Before executing each toggle Lua script, `restoreXxxSetIfNeeded(videoId)` checks `hasKey()` — if the Redis key is missing, it loads data from MySQL under a Redisson distributed lock and repopulates the Set/Hash. This ensures the Lua script always sees correct membership state, preventing duplicate likes/favorites/coins after restarts.

**Read path vs Write path:**
- `getInteractStatus()` has MySQL fallback for like/favorite/coin **status** (correctly shows "liked" even when Redis is empty), but count fields (`likeCount`, `coinCount`, `favoriteCount`) read directly from Redis with **no MySQL fallback** — counts may show 0 for non-hot posts until first interaction triggers a restore.
- `getUserLikedVideoIds()` / `getUserFavoritedVideoIds()` — have MySQL fallback when the inverse index Set is empty.

**MQ consumer double-count risk:** `InteractListener.handleLike()` and `handleFavorite()` call `postStatMapper.incrementXxxCount()` unconditionally for status=1, even when the row already existed in MySQL (via `ON DUPLICATE KEY UPDATE`). The restore mechanism above prevents this scenario, but if you modify the Lua scripts or MQ flow, ensure you don't reintroduce this path.

## Recommendation Logic

`PostExtController.recommend()`:
1. Not logged in → returns `buildHotPage()` (hot posts from Redis ZSet)
2. Logged in but no interactions → hot posts
3. Logged in with likes/favorites → extracts tags from interacted posts, queries posts with matching tags (excluding own and already-interacted). **If tag-based results < page size, supplements with hot posts to fill the page.**

## Follow System

Follow/unfollow is **Redis-first, MQ async to MySQL**. The frontend reads exclusively from Redis — MySQL is only the async persistence layer.

**Redis keys:**
- `user:following:{userId}` — Set of IDs this user follows
- `user:followers:{userId}` — Set of IDs following this user

**Write flow:** `follow()` → `SADD` both keys → MQ message `{userId}:{followUserId}:{status}` → consumer persists to MySQL. `unfollow()` → `SREM` both keys → MQ with status=0 → consumer deletes MySQL row.

**Read flow:** `getFollowingList()` / `getFollowerList()` / `isFollowed()` / `getMutualFollows()` — all read from Redis only, **never MySQL**. If inserting follow data directly into MySQL, you must also populate the Redis keys or the frontend will show empty.

**Sync MySQL→Redis on restart:** There is no auto-recovery for follow keys (unlike interact counters). If Redis is wiped, follow data must be manually synced: query `t_follow` rows → `SADD user:following:{userId}` + `SADD user:followers:{followUserId}`.

## Avatar System

**Upload:** `POST /user/avatar` (user-service) — receives `MultipartFile`, saves to `{upload-path}/avatar/{filename}`, returns `{"avatar": "avatar/xxx.jpg"}`. File stored under `C:/Users/13061/Desktop/0521/uploads/avatar/`.

**Access URL:** Backend stores relative path (e.g. `avatar/xxx.jpg`). Frontend constructs URL as `/uploads/{avatarPath}`. Static files served via user-service `WebMvcConfig` → Gateway `/uploads/**` route → Vite `/uploads` proxy → browser.

**Frontend display pattern:** All avatar elements use conditional rendering:
```html
<div class="avatar" :style="item.avatar ? {} : { background: color }">
  <img v-if="item.avatar" :src="'/uploads/' + item.avatar" class="avatar-img" />
  <span v-else>{{ initial }}</span>
</div>
```
Global `.avatar-img` CSS in `style.css`: `width:100%; height:100%; border-radius:50%; object-fit:cover`.

**Auth store:** `auth.state.avatar` persisted in localStorage, updated on login (`setLogin`) and profile edit (`updateProfile`).

**Backend data:** Following/followers/mutual/suggested APIs already include `avatar` field. Comments include `avatar` via JOIN (`CommentMapper.xml`). Posts include `authorAvatar` in `PostVO`.

## Frontend Structure

```
src/
├── api/          request.js, post.js, user.js, interact.js, notification.js
├── router/       index.js — routes with meta.requiresAuth guard
├── store/        auth.js — reactive login state (useAuth)
├── utils/        toast.js, post.js (shared coverUrl, fmt helpers)
├── components/   BookmarkDrawer.vue
├── views/        Home, Hot, Search, Login, Register, Upload, PostDetail, Profile, UserProfile
```

`request.js` Axios: attaches token as `satoken` header, unwraps `Result<T>` (checks `code === 200`), quietly rejects on 401.

`utils/post.js`: Shared `coverUrl(post)` extracts first image from post's `images` JSON array. `fmt(n)` formats numbers (10k+ → "1.0万").
