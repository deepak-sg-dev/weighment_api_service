package com.suguna.weighment_api_service.offline.sync;

import com.suguna.weighment_api_service.offline.ConditionalOnOfflineEnabled;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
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

    private static final int BATCH_SIZE = 1000;

    private final JdbcTemplate oracleJdbc;
    private final JdbcTemplate postgresJdbc;

    public GenericOracleToPostgresTransfer(
            @Qualifier("primaryDataSource") DataSource oracleDs,
            @Qualifier("offlineDataSource") DataSource postgresDs) {
        this.oracleJdbc = new JdbcTemplate(oracleDs);
        this.oracleJdbc.setFetchSize(BATCH_SIZE);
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

        Timestamp syncTime = Timestamp.valueOf(LocalDateTime.now());

        // 1. Build dynamic INSERT SQL for PostgreSQL
        List<String> allCols = new ArrayList<>(postgresColumns);
        allCols.add("ref_source");
        allCols.add("sync_at");

        String colNames = String.join(", ", allCols);
        String placeholders = String.join(", ", allCols.stream().map(c -> "?").toList());
        String insertSql = "INSERT INTO " + postgresTableName + " (" + colNames + ") VALUES (" + placeholders + ")";

        int colCount = postgresColumns.size();
        List<Object[]> batchBuffer = new ArrayList<>(BATCH_SIZE);
        AtomicInteger totalTransferred = new AtomicInteger(0);

        // 2. Stream rows from Oracle and flush every 1000 rows to avoid OutOfMemoryError
        oracleJdbc.query(oracleSelectSql, rs -> {
            Object[] values = new Object[colCount + 2]; // +2 for ref_source and sync_at
            for (int i = 0; i < colCount; i++) {
                values[i] = rs.getObject(i + 1);
            }
            values[colCount] = "ORACLE";
            values[colCount + 1] = syncTime;

            batchBuffer.add(values);

            if (batchBuffer.size() >= BATCH_SIZE) {
                postgresJdbc.batchUpdate(insertSql, batchBuffer);
                int count = totalTransferred.addAndGet(batchBuffer.size());
                batchBuffer.clear();
                if (count % 50000 == 0) {
                    log.info("Transferred {} rows into {} so far...", count, postgresTableName);
                }
            }
        });

        // 3. Flush remaining rows
        if (!batchBuffer.isEmpty()) {
            postgresJdbc.batchUpdate(insertSql, batchBuffer);
            totalTransferred.addAndGet(batchBuffer.size());
            batchBuffer.clear();
        }

        int finalCount = totalTransferred.get();
        if (finalCount == 0) {
            log.info("No rows found in Oracle for table {}", postgresTableName);
        } else {
            log.info("Transferred {} rows into {}", finalCount, postgresTableName);
        }

        return finalCount;
    }
}
