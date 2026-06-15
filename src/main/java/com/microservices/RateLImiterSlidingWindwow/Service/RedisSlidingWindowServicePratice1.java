package com.microservices.RateLImiterSlidingWindwow.Service;

import com.microservices.RateLImiterSlidingWindwow.Config.RateLimiterConfig;
import com.microservices.RateLImiterSlidingWindwow.Config.RedisConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;

@Component
public class RedisSlidingWindowServicePratice1 {

    @Autowired
    private JedisPool jedisPool;

    @Autowired
    private RateLimiterConfig rateLimiterConfig;

    private final String KeyPrefix = "rate:limiter";
    private final long windowLength = 1000L;
    private final long limit = 3;

    public boolean isAllowed(String clientId){

        try(Jedis jedis = new JedisPool().getResource()){

            String clientKey = KeyPrefix + clientId;
            long now = System.currentTimeMillis();
            long elaspedTime = now - windowLength;

            // remove all the entries which are prior to elaspedTime
            jedis.zremrangeByScore(clientKey, 0, elaspedTime);

            // Get the limit
            long cnt = jedis.zcard(clientKey);

            if(cnt < limit){
                jedis.zadd(clientKey, now, String.valueOf(now));
                cnt = cnt + 1;
                return  cnt <= limit;
            }
            else {
                return false;
            }
        }

    }

    public long getAvailableCapacity(String clientId){
        try(Jedis jedis = jedisPool.getResource()){
            long keyOccurence = jedis.zcard(KeyPrefix + clientId);

            return keyOccurence;
        }
    }

    public long getCapacity(String clientId){
        return rateLimiterConfig.getReqProcessing();
    }
}
