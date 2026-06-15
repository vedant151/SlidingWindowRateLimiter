package com.microservices.RateLImiterSlidingWindwow.Filter;

import com.microservices.RateLImiterSlidingWindwow.Service.RedisSlidingWindowService;
import com.microservices.RateLImiterSlidingWindwow.Service.RedisSlidingWindowServicePratice1;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

@Component
public class SlidingWindowRateLimiterFilter extends AbstractGatewayFilterFactory<SlidingWindowRateLimiterFilter.Config> {


    @Autowired
    private RedisSlidingWindowService redisSlidingWindowService;

    @Autowired
    private RedisSlidingWindowServicePratice1 redisSlidingWindowServicePratice1;

    public SlidingWindowRateLimiterFilter(){
        super(Config.class);
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {

            ServerHttpRequest req = exchange.getRequest();
            ServerHttpResponse res = exchange.getResponse();

            String clientId = getClientId(req);

            if(!redisSlidingWindowServicePratice1.isAllowed(clientId)){

                res.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
                addRateLimiterHeader(res, clientId);


                String errorBody = String.format(
                        "{\"error\":\"Rate limited exceeded\",\"clientId\":\"%s\"}",
                        clientId
                );

                return res.writeWith(
                        Mono.just(res.bufferFactory().wrap(errorBody.getBytes(StandardCharsets.UTF_8)))
                );

            }

            // this is black box
            return  chain.filter(exchange).then(Mono.fromRunnable(() -> {
                addRateLimiterHeader(res, clientId);
            }));

        };
    }


    public static class Config{

    }

    public String getClientId(ServerHttpRequest req){

        String hostAddress = req.getRemoteAddress().getHostName();
        if(hostAddress != null){
            return hostAddress;
        }

        return "UNKNOWN";
    }

    private void addRateLimiterHeader(ServerHttpResponse res, String clientId){
        res.getHeaders().add("X-RateLimit-Limit", String.valueOf(redisSlidingWindowService.getCapacity(clientId)));

        res.getHeaders().add("X-RateLimit-Remaning", String.valueOf(redisSlidingWindowService.getAvailableCapacity(clientId)));

    }
}
