package com.kayconnect;

import static org.assertj.core.api.Assertions.assertThat;

import com.kayconnect.support.AbstractIntegrationTest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Indexation : chaque clé étrangère est couverte par un index dont elle est la première colonne
 * (jointures, contrôles d'intégrité à la suppression, filtres d'isolation par propriétaire).
 */
class DatabaseIndexesIT extends AbstractIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void everyForeignKeyIsIndexed() {
        List<String> unindexed = jdbcTemplate.queryForList("""
                select c.conrelid::regclass || '.' || a.attname
                from pg_constraint c
                join pg_attribute a on a.attrelid = c.conrelid and a.attnum = c.conkey[1]
                where c.contype = 'f' and c.connamespace = 'public'::regnamespace
                  and not exists (select 1 from pg_index i
                                  where i.indrelid = c.conrelid and i.indkey[0] = c.conkey[1])
                order by 1
                """, String.class);
        assertThat(unindexed).isEmpty();
    }

    @Test
    void noTableIsWithoutPrimaryKey() {
        List<String> withoutPrimaryKey = jdbcTemplate.queryForList("""
                select t.tablename from pg_tables t
                where t.schemaname = 'public'
                  and not exists (select 1 from pg_constraint c
                                  where c.conrelid = ('public.' || t.tablename)::regclass and c.contype = 'p')
                order by 1
                """, String.class);
        assertThat(withoutPrimaryKey).isEmpty();
    }
}
