package com.microservices.RateLImiterSlidingWindwow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
public class RateLImiterSlidingWindwowApplication {

	public static void main(String[] args) {
		SpringApplication.run(RateLImiterSlidingWindwowApplication.class, args);
	}

}
