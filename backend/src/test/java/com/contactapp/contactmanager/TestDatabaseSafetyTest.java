package com.contactapp.contactmanager;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** Even with the sqlserver profile on, tests must use the throw-away in-memory database. */
@SpringBootTest
@ActiveProfiles("sqlserver")
class TestDatabaseSafetyTest {

    @Autowired
    private DataSource dataSource;

    @Test
    void sqlServerProfileDoesNotMoveTestsToARealDatabase() throws Exception {
        try (var connection = dataSource.getConnection()) {
            assertThat(connection.getMetaData().getURL()).startsWith("jdbc:h2:mem:");
        }
    }
}
