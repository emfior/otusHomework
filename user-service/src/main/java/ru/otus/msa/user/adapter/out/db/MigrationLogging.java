package ru.otus.msa.user.adapter.out.db;

import liquibase.integration.spring.SpringLiquibase;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

@Slf4j
@Component
class MigrationLogging implements BeanPostProcessor {

    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) {
        if (bean instanceof SpringLiquibase) {
            log.atInfo().addKeyValue("event", "migration_started").log("Database migrations started");
        }
        return bean;
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        if (bean instanceof SpringLiquibase) {
            log.atInfo().addKeyValue("event", "migration_completed").log("Database migrations completed");
        }
        return bean;
    }
}
