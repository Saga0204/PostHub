package com.videocommunity.gateway.config;

import cn.dev33.satoken.reactor.filter.SaReactorFilter;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Collections;
import java.util.Set;

@Configuration
public class SaTokenFilterConfig {

    @Bean
    public SaReactorFilter saReactorFilter(@Autowired(required = false) Set<String> pathSet) {
        final Set<String> paths = pathSet != null ? pathSet : Collections.emptySet();
        return new SaReactorFilter()
                .addInclude("/**")
                .setError(e -> "{\"code\":401,\"message\":\"Not Login\",\"data\":null}")
                .setAuth(obj -> {
                    for (String pathPattern : paths) {
                        SaRouter.match(pathPattern, r -> StpUtil.checkLogin());
                    }
                });
    }
}
