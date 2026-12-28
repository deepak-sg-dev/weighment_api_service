package com.suguna.weighment_api_service.util;

import com.suguna.weighment_api_service.breederculls.BreederCullsConstants;
import com.suguna.weighment_api_service.constants.ErrorCodes;
import com.suguna.weighment_api_service.exception.BusinessValidationException;
import java.util.Locale;

/**
 * Resolves {@code sug_mai_birds_weighment.item_id} / {@code bird_type}.
 *
 * <p>All sources copy {@code sug_mai_birds_lifting_order.item_id} when it is present. Retail,
 * wholesale, and broiler fall back to the configured live-bird item ({@code 26001}) when that
 * value is empty. Breeder culls copy {@code bird_type}; when breeder {@code item_id} is empty,
 * {@code PSCULLM} maps to {@code 25986} and {@code PSCULLF} maps to {@code 26075}.
 */
public final class WeighmentItemIdSupport {

    public static final long DEFAULT_ITEM_ID = 26001L;

    private WeighmentItemIdSupport() {}

    public static boolean isBreederSource(String source) {
        return source != null && BreederCullsConstants.SOURCE.equalsIgnoreCase(source.trim());
    }

    public static Long resolveItemId(String source, String birdType, Long orderItemId, Long defaultItemId) {
        long fallbackDefault = defaultItemId == null ? DEFAULT_ITEM_ID : defaultItemId;
        if (orderItemId != null && orderItemId > 0L) {
            return orderItemId;
        }
        if (!isBreederSource(source)) {
            return fallbackDefault;
        }
        Long mapped = fallbackItemId(birdType);
        if (mapped != null) {
            return mapped;
        }
        throw new BusinessValidationException(
                ErrorCodes.BUSINESS_VALIDATION_FAILED,
                "Breeder culls item_id is missing on the lifting order and bird_type is not PSCULLM or PSCULLF");
    }

    public static String resolveBirdType(String source, String orderBirdType, String requestBirdType) {
        if (isBreederSource(source)) {
            String fromOrder = blankToNull(orderBirdType);
            if (fromOrder == null) {
                throw new BusinessValidationException(
                        ErrorCodes.BUSINESS_VALIDATION_FAILED,
                        "Breeder culls bird_type is required on the lifting order");
            }
            return fromOrder;
        }
        return requestBirdType;
    }

    public static Long fallbackItemId(String birdType) {
        String normalized = blankToNull(birdType);
        if (normalized == null) {
            return null;
        }
        return switch (normalized.toUpperCase(Locale.ROOT)) {
            case BreederCullsConstants.BIRD_TYPE_MALE -> BreederCullsConstants.ITEM_ID_MALE;
            case BreederCullsConstants.BIRD_TYPE_FEMALE -> BreederCullsConstants.ITEM_ID_FEMALE;
            default -> null;
        };
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
