package com.microservices.RateLImiterSlidingWindwow.Config;

import lombok.Data;
import org.springframework.stereotype.Component;

@Data
@Component
public class RateLimiterConfig {
    private int windowLength = 1;

    private long reqProcessing = 3;

    private int timeout = 5000;

}
