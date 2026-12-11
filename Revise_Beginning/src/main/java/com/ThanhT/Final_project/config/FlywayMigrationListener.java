package com.ThanhT.Final_project.config;

import org.flywaydb.core.Flyway;
import org.springframework.boot.context.event.ApplicationPreparedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.core.env.Environment;

/**
 * Spring Boot 4.x khong con tu dong cau hinh Flyway (autoconfigure module bi bo khoi core).
 * Chay migrate() thu cong tai day - ApplicationPreparedEvent no ra TRUOC khi bat ky singleton
 * bean nao (bao gom entityManagerFactory) duoc khoi tao trong refresh(), nen dam bao schema
 * da co truoc khi Hibernate validate.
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
