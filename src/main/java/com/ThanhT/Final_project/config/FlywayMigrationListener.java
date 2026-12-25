package com.ThanhT.Final_project.config;

import org.flywaydb.core.Flyway;
import org.springframework.boot.context.event.ApplicationPreparedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.core.env.Environment;

/**
 * Spring Boot 4.x no longer auto-configures Flyway (the autoconfigure module was removed from
 * core). Run migrate() manually here - ApplicationPreparedEvent fires BEFORE any singleton bean
 * (including entityManagerFactory) is initialized during refresh(), so it guarantees the schema
 * already exists before Hibernate validates it.
 */
public class FlywayMigrationListener implements ApplicationListener<ApplicationPreparedEvent> {

    @Override
    public void onApplicationEvent(ApplicationPreparedEvent event) {
        Environment env = event.getApplicationContext().getEnvironment();

        String url = env.getProperty("spring.datasource.url");
        String username = env.getProperty("spring.datasource.username");
        String password = env.getProperty("spring.datasource.password");

        Flyway flyway = Flyway.configure()
                .dataSource(url, username, password)
                .locations("classpath:db/migration")
                .baselineOnMigrate(false)
                .load();

        flyway.migrate();
    }
}
