package com.videocommunity.gateway.config;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Mono;

@Configuration
public class GatewayConfig {

    @Bean
    public KeyResolver ipKeyResolver() {
        return exchange -> {
            String ip = exchange.getRequest().getRemoteAddress().getAddress().getHostAddress();
            if (ip == null) {
                ip = "unknown";
            }
            String path = exchange.getRequest().getURI().getPath();
            return Mono.just(ip + ":" + path);
        };
    }
}
