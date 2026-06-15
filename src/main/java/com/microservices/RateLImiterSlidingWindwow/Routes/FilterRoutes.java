package com.microservices.RateLImiterSlidingWindwow.Routes;

import com.microservices.RateLImiterSlidingWindwow.Filter.SlidingWindowRateLimiterFilter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

@Component
public class FilterRoutes {

    @Autowired
    private SlidingWindowRateLimiterFilter slidingWindowRateLimiterFilter;

    @Bean
    private RouteLocator routeLocator(RouteLocatorBuilder routeLocatorBuilder){
        return routeLocatorBuilder.routes()
                .route(r -> r.path("/restaurant-service/**")
                             .filters(f -> f
                                            .stripPrefix(1)
                                            .filter(slidingWindowRateLimiterFilter.apply(new SlidingWindowRateLimiterFilter.Config()))
                             )
                        .uri("lb://RestaurantService")
                )

                .route(r -> r.path("/swiggy-service/**")
                        .filters(f -> f
                                .stripPrefix(1)
                                .filter(slidingWindowRateLimiterFilter.apply(new SlidingWindowRateLimiterFilter.Config()))
                        )
                        .uri("lb://SwiggyService")
                )

                .build();
    }
}
