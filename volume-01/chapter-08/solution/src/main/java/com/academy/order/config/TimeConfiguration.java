package com.academy.order.config;
import java.time.Clock;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.EnableScheduling;
@Configuration
@EnableScheduling
public class TimeConfiguration {
    @Bean public Clock clock() { return Clock.systemUTC(); }
}
