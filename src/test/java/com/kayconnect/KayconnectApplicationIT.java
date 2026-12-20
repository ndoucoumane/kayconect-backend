package com.kayconnect;

import static org.assertj.core.api.Assertions.assertThat;

import com.kayconnect.support.AbstractIntegrationTest;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

class KayconnectApplicationIT extends AbstractIntegrationTest {

    @Autowired
    private ApplicationContext context;

    @Autowired
    private DataSource dataSource;

    @Test
    void contextLoads() {
        assertThat(context.getBean(KayconnectApplication.class)).isNotNull();
    }

    @Test
    void connectsToPostgresql16() {
        String version = new JdbcTemplate(dataSource).queryForObject("SHOW server_version", String.class);

        assertThat(version).startsWith("16.");
    }
}
