package io.roadmap.tasktracker.backend.configuration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

//пул потоков для работы с БД
@Configuration
public class SchedulerConfig {

    @Bean(destroyMethod = "dispose")
    public Scheduler dbScheduler(
            @Value("${spring.datasource.hikari.maximum-pool-size}") int poolSize) {

        return Schedulers.newBoundedElastic(
                poolSize,
                500,
                "db");
    }
}
