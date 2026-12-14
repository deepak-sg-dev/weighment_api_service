package com.suguna.weighment_api_service.offline.sync;

import com.suguna.weighment_api_service.offline.ConditionalOnOfflineEnabled;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@ConditionalOnOfflineEnabled
public class GenericOracleToPostgresTransfer {

    private final JdbcTemplate oracleJdbc;
    private final JdbcTemplate postgresJdbc;

    public GenericOracleToPostgresTransfer(
            @Qualifier("primaryDataSource") DataSource oracleDs,
            @Qualifier("offlineDataSource") DataSource postgresDs) {
        this.oracleJdbc = new JdbcTemplate(oracleDs);
        this.postgresJdbc = new JdbcTemplate(postgresDs);
    }

    @Transactional("offlineTransactionManager")
    public int transferTable(
            String oracleSelectSql,
            String postgresTableName,
            List<String> postgresColumns,
            boolean clearBeforeInsert) {

        if (clearBeforeInsert) {
            postgresJdbc.execute("TRUNCATE TABLE " + postgresTableName + " RESTART IDENTITY");
        }

        // 1. Fetch all rows from Oracle in exact column order
        List<Object[]> rows = oracleJdbc.query(oracleSelectSql, (rs, rowNum) -> {
            int colCount = postgresColumns.size();
            Object[] values = new Object[colCount + 2]; // +2 for ref_source and sync_at
            for (int i = 0; i < colCount; i++) {
                values[i] = rs.getObject(i + 1);
            }
            values[colCount] = "ORACLE";
            values[colCount + 1] = Timestamp.valueOf(LocalDateTime.now());
            return values;
        });

        if (rows.isEmpty()) {
            log.info("No rows found in Oracle for table {}", postgresTableName);
            return 0;
        }

        // 2. Build dynamic INSERT SQL for PostgreSQL
        List<String> allCols = new ArrayList<>(postgresColumns);
        allCols.add("ref_source");
        allCols.add("sync_at");

        String colNames = String.join(", ", allCols);
        String placeholders = String.join(", ", allCols.stream().map(c -> "?").toList());
        String insertSql = "INSERT INTO " + postgresTableName + " (" + colNames + ") VALUES (" + placeholders + ")";

        // 3. Batch insert into PostgreSQL
        postgresJdbc.batchUpdate(insertSql, rows);
        log.info("Transferred {} rows into {}", rows.size(), postgresTableName);

        return rows.size();
    }
}
