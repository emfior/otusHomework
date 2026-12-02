package ru.otus.msa.user;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;

@Slf4j
@SpringBootApplication
public class UserServiceApplication {

    public static void main(String[] args) {
        ConfigurableApplicationContext context = SpringApplication.run(UserServiceApplication.class, args);
        if (context.getEnvironment().matchesProfiles("migrations")) {
            context.close();
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    void logApplicationStarted() {
        log.atInfo().addKeyValue("event", "application_started").log("Application ready");
    }

    @EventListener(ContextClosedEvent.class)
    void logApplicationStopping() {
        log.atInfo().addKeyValue("event", "application_stopping").log("Application stopping");
    }
}
