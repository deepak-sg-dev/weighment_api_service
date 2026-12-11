package com.suguna.weighment_api_service.offline.repository;

import com.suguna.weighment_api_service.admin.Projection.FarmerReportProjection;
import com.suguna.weighment_api_service.offline.entity.OfflineBirdsLiftingOrder;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface OfflineFarmerReportRepository
        extends JpaRepository<OfflineBirdsLiftingOrder, Long> {

    @Query(value = """
        SELECT
            blo.farmercode AS "site",
            CASE
                WHEN blo.customercode IS NOT NULL THEN blo.customercode || '-' || blo.cus_name
                ELSE blo.cus_name
            END AS "customer",
            COALESCE(dev.emp_name, CAST(blo.mobileuserempid AS TEXT)) AS "supervisor",
            CAST(wm.ref_id AS TEXT) AS "dcNo",
            TO_CHAR(wm.dc_date, 'DD/MM/YYYY') AS "startDate",
            TO_CHAR(wm.wm_start_time, 'HH24MI') AS "startTime",
            TO_CHAR(wm.wm_end_time, 'HH24MI') AS "endTime",
            wm.vehicle_no AS "vehicleNo",
            blo.no_of_kgs AS "weight",
            blo.no_of_birds AS "birds",
            wm.avg_wt AS "avgWeight",
            wm.errorcount AS "errCount",
            TO_CHAR(wm.order_date, 'DD-MM-YY') AS "schDate"
        FROM tbl_birds_weighment wm
        INNER JOIN tbl_birds_lifting_order blo
            ON CAST(CAST(wm.schedule_no AS BIGINT) AS TEXT) = CAST(blo.erpindentid AS TEXT)
        LEFT JOIN (
            SELECT DISTINCT ON (emp_code)
                   emp_code,
                   emp_name
            FROM tbl_device_data
            ORDER BY emp_code, creation_date DESC NULLS LAST
        ) dev
            ON CAST(blo.mobileuserempid AS TEXT) = dev.emp_code
        WHERE blo.source = 'RETAIL'
          AND DATE(wm.dc_date) BETWEEN :fromDate AND :toDate
          AND (:branchCode IS NULL OR :branchCode = '' OR blo.branchcode = :branchCode)
          AND (:farmCode IS NULL OR :farmCode = '' OR blo.farmercode = :farmCode)
        ORDER BY wm.dc_date ASC, wm.wm_start_time ASC
        """,
            countQuery = """
        SELECT COUNT(*)
        FROM tbl_birds_weighment wm
        INNER JOIN tbl_birds_lifting_order blo
            ON CAST(CAST(wm.schedule_no AS BIGINT) AS TEXT) = CAST(blo.erpindentid AS TEXT)
        WHERE blo.source = 'RETAIL'
          AND DATE(wm.dc_date) BETWEEN :fromDate AND :toDate
          AND (:branchCode IS NULL OR :branchCode = '' OR blo.branchcode = :branchCode)
          AND (:farmCode IS NULL OR :farmCode = '' OR blo.farmercode = :farmCode)
        """,
            nativeQuery = true)
    Page<FarmerReportProjection> findFarmerReport(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("branchCode") String branchCode,
            @Param("farmCode") String farmCode,
            Pageable pageable
    );

    @Query(value = """
        SELECT
            blo.farmercode AS "site",
            CASE
                WHEN blo.customercode IS NOT NULL THEN blo.customercode || '-' || blo.cus_name
                ELSE blo.cus_name
            END AS "customer",
            COALESCE(dev.emp_name, CAST(blo.mobileuserempid AS TEXT)) AS "supervisor",
            CAST(wm.ref_id AS TEXT) AS "dcNo",
            TO_CHAR(wm.dc_date, 'DD/MM/YYYY') AS "startDate",
            TO_CHAR(wm.wm_start_time, 'HH24MI') AS "startTime",
            TO_CHAR(wm.wm_end_time, 'HH24MI') AS "endTime",
            wm.vehicle_no AS "vehicleNo",
            blo.no_of_kgs AS "weight",
            blo.no_of_birds AS "birds",
            wm.avg_wt AS "avgWeight",
            wm.errorcount AS "errCount",
            TO_CHAR(wm.order_date, 'DD-MM-YY') AS "schDate"
        FROM tbl_birds_weighment wm
        INNER JOIN tbl_birds_lifting_order blo
            ON CAST(CAST(wm.schedule_no AS BIGINT) AS TEXT) = CAST(blo.erpindentid AS TEXT)
        LEFT JOIN (
            SELECT DISTINCT ON (emp_code)
                   emp_code,
                   emp_name
            FROM tbl_device_data
            ORDER BY emp_code, creation_date DESC NULLS LAST
        ) dev
            ON CAST(blo.mobileuserempid AS TEXT) = dev.emp_code
        WHERE blo.source = 'RETAIL'
          AND DATE(wm.dc_date) BETWEEN :fromDate AND :toDate
          AND (:branchCode IS NULL OR :branchCode = '' OR blo.branchcode = :branchCode)
          AND (:farmCode IS NULL OR :farmCode = '' OR blo.farmercode = :farmCode)
        ORDER BY wm.dc_date ASC, wm.wm_start_time ASC
        """,
            nativeQuery = true)
    List<FarmerReportProjection> findAllFarmerReport(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("branchCode") String branchCode,
            @Param("farmCode") String farmCode
    );
}
