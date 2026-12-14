package com.suguna.weighment_api_service.integration.oracle;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.suguna.weighment_api_service.dto.delivery.SubmitDeliveryWeighmentRequest;
import com.suguna.weighment_api_service.dto.transaction.SubmitCompletedWeighmentRequest;
import com.suguna.weighment_api_service.dto.transaction.SubmitCompletedWeighmentRequest.WeighmentEntry;
import com.suguna.weighment_api_service.util.OracleJsonMapper;

final class WeighmentDtlHistoryJson {

    private static final com.fasterxml.jackson.databind.ObjectMapper MAPPER = OracleJsonMapper.INSTANCE;

    private WeighmentDtlHistoryJson() {}

    private static void appendLiveReadings(ObjectNode root, WeighmentEntry entry) {
        if (entry.getLiveReadings() != null && !entry.getLiveReadings().isEmpty()) {
            root.set("liveReadings", MAPPER.valueToTree(entry.getLiveReadings()));
        }
    }

    /**
     * Line weights, times, average, device, and sequence stay in detail columns.
     * {@code ext_json} keeps the five live readings, which have no column.
     * The first lifting line also keeps header values that have no column and are returned on submission read.
     */
    static String entryJson(
            SubmitCompletedWeighmentRequest request, WeighmentEntry entry, boolean includeHeaderPayload) {
        try {
            ObjectNode root = MAPPER.createObjectNode();
            appendLiveReadings(root, entry);
            if (includeHeaderPayload) {
                appendUnstoredLiftingHeader(root, request);
            }
            if (root.isEmpty()) {
                return null;
            }
            return MAPPER.writeValueAsString(root);
        } catch (JsonProcessingException ex) {
            return "{\"serializationError\":true}";
        }
    }

    /** Delivery lines store live readings only. Header totals and location are weighment columns. */
    static String deliveryEntryJson(
            SubmitDeliveryWeighmentRequest request, WeighmentEntry entry, boolean includeHeaderPayload) {
        try {
            ObjectNode root = MAPPER.createObjectNode();
            appendLiveReadings(root, entry);
            if (root.isEmpty()) {
                return null;
            }
            return MAPPER.writeValueAsString(root);
        } catch (JsonProcessingException ex) {
            return "{\"serializationError\":true}";
        }
    }

    private static void appendUnstoredLiftingHeader(ObjectNode root, SubmitCompletedWeighmentRequest request) {
        SubmitCompletedWeighmentRequest.FeedStockInfo feed = request.getFeedStock();
        if (feed != null && hasText(feed.getUnit())) {
            root.putObject("feedStock").put("unit", feed.getUnit().trim());
        }
        SubmitCompletedWeighmentRequest.ScaleInfo scale = request.getScale();
        if (scale != null && (hasText(scale.getScaleType()) || hasText(scale.getPcbId()) || hasText(scale.getFirmwareVersion()))) {
            ObjectNode node = root.putObject("scale");
            putText(node, "scaleType", scale.getScaleType());
            putText(node, "pcbId", scale.getPcbId());
            putText(node, "firmwareVersion", scale.getFirmwareVersion());
        }
        appendFarmFlags(root, request.getFarmValidation());
        SubmitCompletedWeighmentRequest.VehicleInfo vehicle = request.getVehicle();
        if (vehicle != null && hasText(vehicle.getDriverMobile())) {
            root.putObject("vehicle").put("driverMobile", vehicle.getDriverMobile().trim());
        }
        appendCompletionExtras(root, request.getCompletion());
        SubmitCompletedWeighmentRequest.AuditInfo audit = request.getAudit();
        if (hasAudit(audit)) {
            root.set("audit", MAPPER.valueToTree(audit));
        }
    }

    private static void appendFarmFlags(ObjectNode root, SubmitCompletedWeighmentRequest.FarmValidation farm) {
        if (farm == null) {
            return;
        }
        ObjectNode node = MAPPER.createObjectNode();
        if (farm.getFarmLatitude() != null) {
            node.put("farmLatitude", farm.getFarmLatitude());
        }
        if (farm.getFarmLongitude() != null) {
            node.put("farmLongitude", farm.getFarmLongitude());
        }
        if (farm.getConfiguredGeofenceRadiusMeters() != null) {
            node.put("configuredGeofenceRadiusMeters", farm.getConfiguredGeofenceRadiusMeters());
        }
        if (farm.getGeofencePassed() != null) {
            node.put("geofencePassed", farm.getGeofencePassed());
        }
        if (farm.getValidatedLocally() != null) {
            node.put("validatedLocally", farm.getValidatedLocally());
        }
        if (farm.getValidatedAt() != null) {
            node.put("validatedAt", farm.getValidatedAt().toString());
        }
        if (farm.getFarmerOtpVerified() != null) {
            node.put("farmerOtpVerified", farm.getFarmerOtpVerified());
        }
        if (!node.isEmpty()) {
            root.set("farmValidation", node);
        }
    }

    private static void appendCompletionExtras(ObjectNode root, SubmitCompletedWeighmentRequest.CompletionInfo completion) {
        if (completion == null) {
            return;
        }
        ObjectNode node = MAPPER.createObjectNode();
        if (completion.getClaimedBirds() != null) {
            node.put("claimedBirds", completion.getClaimedBirds());
        }
        if (completion.getReplacementBirds() != null) {
            node.put("replacementBirds", completion.getReplacementBirds());
        }
        if (completion.getLameBirds() != null) {
            node.put("lameBirds", completion.getLameBirds());
        }
        putText(node, "remarks", completion.getRemarks());
        if (completion.getAcknowledgements() != null && !completion.getAcknowledgements().isEmpty()) {
            node.set("acknowledgements", MAPPER.valueToTree(completion.getAcknowledgements()));
        }
        if (!node.isEmpty()) {
            root.set("completion", node);
        }
    }

    private static boolean hasAudit(SubmitCompletedWeighmentRequest.AuditInfo audit) {
        if (audit == null) {
            return false;
        }
        return notEmpty(audit.getAbortedRows())
                || notEmpty(audit.getStabilityErrors())
                || notEmpty(audit.getToleranceAlerts())
                || notEmpty(audit.getOverrides());
    }

    private static boolean notEmpty(java.util.List<?> values) {
        return values != null && !values.isEmpty();
    }

    private static void putText(ObjectNode node, String field, String value) {
        if (hasText(value)) {
            node.put(field, value.trim());
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
