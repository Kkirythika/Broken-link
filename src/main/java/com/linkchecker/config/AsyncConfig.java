package com.linkchecker.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
public class AsyncConfig {

    /**
     * Thread pool for parallel link checking.
     * Core: 50, Max: 200 threads → handles 50k+ links efficiently
     */
    @Bean(name = "linkCheckerExecutor")
    public Executor linkCheckerExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(50);          // Always-alive threads
        executor.setMaxPoolSize(200);           // Burst capacity
        executor.setQueueCapacity(10000);       // Links waiting in queue
        executor.setThreadNamePrefix("LinkChecker-");
        executor.setKeepAliveSeconds(60);
        executor.initialize();
        return executor;
    }
}
