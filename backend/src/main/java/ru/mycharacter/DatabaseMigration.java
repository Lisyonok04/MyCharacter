package ru.mycharacter;

import liquibase.integration.spring.SpringLiquibase;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.nio.file.Files;
import java.nio.file.Path;

/** One-shot job. The web process never mounts the database owner password. */
final class DatabaseMigration {
    static void run() throws Exception {
        var source = new DriverManagerDataSource(System.getenv("SPRING_DATASOURCE_URL"),
                System.getenv("DB_USERNAME"), Files.readString(Path.of("/run/secrets/db_admin")).strip());
        var migration = new SpringLiquibase();
        migration.setDataSource(source);
        migration.setChangeLog("classpath:db/changelog/db.changelog-master.yaml");
        migration.afterPropertiesSet();
    }
}
