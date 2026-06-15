# 🪟 Sliding Window Rate Limiter

> **Spring Cloud Gateway + Redis + Jedis**
> Precise, fair, burst-proof rate limiting using rolling timestamp windows.

---

## 📖 Overview

The Sliding Window Rate Limiter restricts the number of requests a client can make within a **rolling time window**. Unlike fixed window rate limiting, the sliding window tracks **exact timestamps** of each request — giving precise and fair enforcement with no boundary-burst exploits.

---

## ⚙️ How It Works

For each incoming request:

1. 🔍 **Extract** client identity (IP address or JWT user ID)
2. 🗑️ **Remove** all timestamps from Redis Sorted Set older than current window
3. 📊 **Count** remaining entries — if `count >= limit`, reject with `429`
4. ✅ **Add** current timestamp to the set and allow the request
5. ⏱️ **Set TTL** on the key to auto-cleanup inactive users

---

## 🔄 Request Flow

```
Request hits Gateway
        │
        ▼
SlidingWindowRateLimiterFilter.apply()
        │
        ▼
Extract userId (IP / JWT subject)
        │
        ▼
Redis: ZREMRANGEBYSCORE sliding_log:userId 0 (now - windowSize)
        │
        ▼
Redis: ZCARD sliding_log:userId
        │
        ├── count >= limit? ──► 429 Too Many Requests ❌
        │
        └── count < limit?  ──► ZADD sliding_log:userId now now
                                chain.filter(exchange)
                                Forward to microservice ✅
```

---

## 🛠️ Configuration

All rate limiter parameters are centralized in a single Spring-managed config bean:

```java
@Data
@Component
public class RateLimiterConfig {

    private int windowLength = 1;       // window size in seconds
    private long reqProcessing = 3;     // max requests per window
    private int timeout = 10;           // Redis key TTL in seconds

}
```

| Property | Default | Description |
|---|---|---|
| `windowLength` | `1` | Sliding window size in seconds |
| `reqProcessing` | `3` | Max requests allowed per window |
| `timeout` | `10` | Redis key TTL — auto-expires inactive user buckets |

---

## 🗄️ Redis Data Structure

Each client gets its **own Redis Sorted Set** — auto-created on first request:

```
KEY:   sliding_log:<userId>
TYPE:  Sorted Set
```

```
score (timestamp ms)  │  member (timestamp as string)
──────────────────────┼──────────────────────────────
1718123456100         │  "1718123456100"
1718123456500         │  "1718123456500"
1718123456900         │  "1718123456900"
```

> 💡 Redis Sorted Set behaves like a Java `TreeMap<Long, String>` — ordered by score (timestamp), enabling efficient range deletion via `ZREMRANGEBYSCORE`.

### Key Redis Commands

| Command | Purpose |
|---|---|
| `ZADD key score member` | Add request timestamp to sorted set |
| `ZREMRANGEBYSCORE key 0 windowStart` | Remove expired entries outside window |
| `ZCARD key` | Count requests inside current window |
| `EXPIRE key ttl` | Auto-cleanup inactive user keys |

---

## 💻 Core Implementation

### `isAllowed()` — Rate Check Logic

```java
public boolean isAllowed(String userId) {
    String key         = "sliding_log:" + userId;
    long   now         = System.currentTimeMillis();
    long   windowStart = now - (rateLimiterConfig.getWindowLength() * 1000L);
    long   limit       = rateLimiterConfig.getReqProcessing();

    // remove timestamps outside the window
    jedis.zremrangeByScore(key, 0, windowStart);

    // count requests inside window
    long count = jedis.zcard(key);

    if (count >= limit) {
        return false;  // ❌ reject
    }

    // log this request
    jedis.zadd(key, now, String.valueOf(now));
    jedis.expire(key, rateLimiterConfig.getTimeout());

    return true;  // ✅ allow
}
```

### `apply()` — Gateway Filter

```java
@Override
public GatewayFilter apply(Config config) {
    return (exchange, chain) -> {
        String userId = exchange.getRequest()
                               .getRemoteAddress()
                               .getAddress()
                               .getHostAddress();

        if (!isAllowed(userId)) {
            exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
            return exchange.getResponse().setComplete();  // ❌ block
        }

        return chain.filter(exchange);  // ✅ forward
    };
}

// Empty config — parameters come from RateLimiterConfig bean, not yml
public static class Config { }
```

---

## 📊 Algorithm Comparison

| | 🪣 Token Bucket | 🪟 Sliding Window Log | 📦 Fixed Window |
|---|---|---|---|
| **Redis Structure** | Hash | Sorted Set | String |
| **Memory per user** | O(1) | O(n requests) | O(1) |
| **Accuracy** | Approximate | ✅ Exact | ❌ Boundary exploits |
| **Burst handling** | Allows bursts | Precise tracking | Allows boundary burst |
| **Best for** | High traffic, memory efficiency | Accuracy-critical APIs | Simple use cases |

---

## 🚀 Production Scale Considerations

### Memory at Scale

```
Token Bucket:    1M users × 2 fields     = ~200MB        ← O(1) per user
Sliding Window:  1M users × n timestamps = can be GBs    ← O(n) per user
```

> Use **Sliding Window** when accuracy is critical.
> Use **Token Bucket** when memory efficiency is the priority.

### Redis Scaling Strategy

| Scale | Strategy |
|---|---|
| `< 100K users` | Single Redis instance |
| `100K – 1M users` | Redis Sentinel (high availability) |
| `1M+ users` | Redis Cluster (sharded across nodes) |
| Extreme scale | Regional Redis clusters per geography |

---

## 🤔 Why Redis over Java In-Memory (TreeMap)?

```
// ❌ Without Redis — each Gateway has its own TreeMap
Gateway-1 TreeMap: { c1: [t0.1, t0.5, t0.9] }  // sees 3 requests
Gateway-2 TreeMap: { c1: [t0.2, t0.6] }         // sees 2 requests
// c1 bypasses limit by splitting requests across instances!

// ✅ With Redis — all Gateways share one Sorted Set
Gateway-1 ──┐
Gateway-2 ──┼──► Redis: sliding_log:c1 [t0.1, t0.2, t0.5, t0.6, t0.9]
Gateway-3 ──┘    // all 5 requests counted correctly across all nodes
```

| Benefit | Why it matters |
|---|---|
| 🔗 **Shared state** | Counts requests correctly across multiple Gateway instances |
| 💾 **Persistent** | Rate limit state survives service restarts |
| ⚡ **Fast** | Redis ops run in microseconds |
| 🧹 **Auto-cleanup** | TTL expires inactive user keys — no memory leak |

---

## 🏗️ Tech Stack

![Spring Boot](https://img.shields.io/badge/Spring_Boot-6DB33F?style=flat&logo=spring-boot&logoColor=white)
![Spring Cloud Gateway](https://img.shields.io/badge/Spring_Cloud_Gateway-6DB33F?style=flat&logo=spring&logoColor=white)
![Redis](https://img.shields.io/badge/Redis-DC382D?style=flat&logo=redis&logoColor=white)
![Java](https://img.shields.io/badge/Java-ED8B00?style=flat&logo=openjdk&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=flat&logo=docker&logoColor=white)
