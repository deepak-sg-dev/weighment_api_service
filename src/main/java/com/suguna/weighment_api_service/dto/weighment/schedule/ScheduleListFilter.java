package com.suguna.weighment_api_service.dto.weighment.schedule;

import com.suguna.weighment_api_service.config.OracleErpProperties;
import com.suguna.weighment_api_service.modules.AppModuleCodes;
import com.suguna.weighment_api_service.util.ScheduleIdSupport;
import com.suguna.weighment_api_service.util.VehicleRegistrationSupport;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Optional list API filters. Existing callers that omit the new params keep the previous lookback /
 * scheduleIds behavior.
 */
public final class ScheduleListFilter {

    private static final int MAX_SCHEDULE_IDS = 50;
    private static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter DMY_DASH =
            DateTimeFormatter.ofPattern("dd-MM-uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter DMY_SLASH =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    private final Integer lookbackDaysOverride;
    private final Set<String> scheduleIds;
    private final boolean requireOrderRequestDate;
    private final String scheduleType;
    private final LocalDate fromDate;
    private final LocalDate toDate;
    private final String deliveryStatus;
    private final String farmCode;
    private final String vehicleNo;
    private final String birdType;
    private final String query;

    private ScheduleListFilter(
            Integer lookbackDaysOverride,
            Set<String> scheduleIds,
            boolean requireOrderRequestDate,
            String scheduleType,
            LocalDate fromDate,
            LocalDate toDate,
            String deliveryStatus,
            String farmCode,
            String vehicleNo,
            String birdType,
            String query) {
        this.lookbackDaysOverride = lookbackDaysOverride;
        this.scheduleIds = scheduleIds == null ? Set.of() : Set.copyOf(scheduleIds);
        this.requireOrderRequestDate = requireOrderRequestDate;
        this.scheduleType = scheduleType;
        this.fromDate = fromDate;
        this.toDate = toDate;
        this.deliveryStatus = deliveryStatus;
        this.farmCode = farmCode;
        this.vehicleNo = vehicleNo;
        this.birdType = birdType;
        this.query = query;
    }

    public static ScheduleListFilter fromQuery(Integer lookbackDays, String scheduleIdsCsv) {
        return fromQuery(
                lookbackDays, scheduleIdsCsv, null, null, null, null, null, null, null, null, null);
    }

    public static ScheduleListFilter fromQuery(
            Integer lookbackDays,
            String scheduleIdsCsv,
            String scheduleType,
            String scheduleNo,
            String fromDate,
            String toDate,
            String deliveryStatus,
            String farmCode,
            String vehicleNo,
            String birdType,
            String query) {
        Integer lookback = lookbackDays;
        Set<String> ids = parseScheduleIds(scheduleIdsCsv);
        String exactScheduleNo = blankToNull(scheduleNo);
        if (exactScheduleNo != null) {
            ids = Set.of(ScheduleIdSupport.normalize(exactScheduleNo));
        }
        LocalDate from = parseDate(fromDate, "fromDate");
        LocalDate to = parseDate(toDate, "toDate");
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("fromDate must be on or before toDate");
        }
        String type = normalizeScheduleType(scheduleType);
        boolean requireDate = lookback != null || from != null || to != null;
        if (lookback == null
                && ids.isEmpty()
                && type == null
                && from == null
                && to == null
                && blankToNull(deliveryStatus) == null
                && blankToNull(farmCode) == null
                && blankToNull(vehicleNo) == null
                && blankToNull(birdType) == null
                && blankToNull(query) == null) {
            return none();
        }
        return new ScheduleListFilter(
                lookback,
                ids,
                requireDate,
                type,
                from,
                to,
                upperOrNull(deliveryStatus),
                blankToNull(farmCode),
                compactVehicleOrNull(vehicleNo),
                upperOrNull(birdType),
                blankToNull(query));
    }

    public static ScheduleListFilter none() {
        return new ScheduleListFilter(
                null, Set.of(), false, null, null, null, null, null, null, null, null);
    }

    public boolean restrictsScheduleIds() {
        return !scheduleIds.isEmpty();
    }

    public Set<String> scheduleIds() {
        return scheduleIds;
    }

    public String scheduleType() {
        return scheduleType;
    }

    public boolean includeAllScheduleTypes() {
        return "ALL".equals(scheduleType);
    }

    public boolean requestsBreederOnly() {
        return AppModuleCodes.BREEDER_CULLS.equals(scheduleType);
    }

    public boolean requestsRetailOnly() {
        return AppModuleCodes.RETAIL_BROILER.equals(scheduleType);
    }

    public boolean requestsWholesaleOnly() {
        return AppModuleCodes.WHOLESALE_BROILER.equals(scheduleType);
    }

    public LocalDate fromDate() {
        return fromDate;
    }

    public LocalDate toDate() {
        return toDate;
    }

    public boolean hasDateRange() {
        return fromDate != null || toDate != null;
    }

    public String deliveryStatus() {
        return deliveryStatus;
    }

    public String farmCode() {
        return farmCode;
    }

    public String vehicleNo() {
        return vehicleNo;
    }

    public String birdType() {
        return birdType;
    }

    public String query() {
        return query;
    }

    /** {@code 0} = no order_request_date lookback clause. Date range replaces lookback. */
    public int effectiveLookbackDays(OracleErpProperties erpProperties) {
        if (hasDateRange()) {
            return 0;
        }
        if (lookbackDaysOverride != null) {
            return lookbackDaysOverride;
        }
        return erpProperties.getScheduleListLookbackDays();
    }

    public boolean requireOrderRequestDate() {
        return requireOrderRequestDate;
    }

    private static String normalizeScheduleType(String raw) {
        String value = blankToNull(raw);
        if (value == null) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        return switch (normalized) {
            case "ALL", "*" -> "ALL";
            case "RETAIL", "RETAIL_BROILER" -> AppModuleCodes.RETAIL_BROILER;
            case "WHOLESALE", "WHOLESALE_BROILER" -> AppModuleCodes.WHOLESALE_BROILER;
            case "BRCULLS", "BREEDER", "BREEDER_CULLS" -> AppModuleCodes.BREEDER_CULLS;
            default -> throw new IllegalArgumentException(
                    "scheduleType must be ALL, RETAIL_BROILER, WHOLESALE_BROILER, or BREEDER_CULLS");
        };
    }

    private static LocalDate parseDate(String raw, String field) {
        String value = blankToNull(raw);
        if (value == null) {
            return null;
        }
        String datePart = value.length() >= 10 && value.charAt(4) == '-' ? value.substring(0, 10) : value;
        try {
            if (datePart.indexOf('-') == 2) {
                return LocalDate.parse(datePart, DMY_DASH);
            }
            if (datePart.indexOf('/') == 2) {
                return LocalDate.parse(datePart, DMY_SLASH);
            }
            return LocalDate.parse(datePart, ISO_DATE);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(field + " must be yyyy-MM-dd or dd-MM-yyyy");
        }
    }

    private static Set<String> parseScheduleIds(String csv) {
        if (csv == null || csv.isBlank()) {
            return Set.of();
        }
        LinkedHashSet<String> ids = Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(ScheduleIdSupport::normalize)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (ids.size() > MAX_SCHEDULE_IDS) {
            throw new IllegalArgumentException(
                    "scheduleIds supports at most " + MAX_SCHEDULE_IDS + " ids");
        }
        return ids;
    }

    private static String compactVehicleOrNull(String vehicleNo) {
        String compact = VehicleRegistrationSupport.normalizeOrNull(vehicleNo);
        if (compact != null) {
            return compact;
        }
        return blankToNull(vehicleNo) == null
                ? null
                : vehicleNo.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    private static String upperOrNull(String value) {
        String trimmed = blankToNull(value);
        return trimmed == null ? null : trimmed.toUpperCase(Locale.ROOT);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
