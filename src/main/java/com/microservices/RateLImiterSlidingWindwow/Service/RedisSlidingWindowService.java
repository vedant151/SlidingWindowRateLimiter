package com.microservices.RateLImiterSlidingWindwow.Service;

import com.microservices.RateLImiterSlidingWindwow.Config.RateLimiterConfig;
import com.microservices.RateLImiterSlidingWindwow.Config.RedisConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;

@Component
public class RedisSlidingWindowService {

    @Autowired
    private JedisPool jedisPool;

    @Autowired
    private RateLimiterConfig rateLimiterConfig;

    private static final String KEY_PREFIX = "rate:limiter";

    public long getAvailableCapacity(String clientId){
        try(Jedis jedis = jedisPool.getResource()){
            long keyOccurence = jedis.zcard(KEY_PREFIX + clientId);

            return keyOccurence;
        }
    }

    public long getCapacity(String clientId){
        return rateLimiterConfig.getReqProcessing();
    }


    public boolean isAllowed(String userId) {
        String key        = "sliding_log:" + userId;
        long   now        = System.currentTimeMillis();
        long   windowSize = 1000;  // 1 second in ms
        long   limit      = 3;     // 3 requests per second
        long   windowStart = now - windowSize;

        try(Jedis jedis = new JedisPool().getResource()){

            // zmergeByScore is a TreeMap<String, String> treeMp = new TreeMap<>();

            // 1. remove timestamps outside the window
            jedis.zremrangeByScore(key, 0, windowStart);

            // 2. count requests inside current window
            long count = jedis.zcard(key);

            if (count >= limit) {
                return false;  //
            }

            // 3. log this request timestamp (auto-creates key if first request)
            jedis.zadd(key, now, String.valueOf(now));

            // 4. set TTL so inactive user keys auto-cleanup
            jedis.expire(key, 10);

            return true;  //

        }

    }


}
