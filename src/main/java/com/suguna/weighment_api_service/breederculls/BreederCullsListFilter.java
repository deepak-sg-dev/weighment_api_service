package com.suguna.weighment_api_service.breederculls;

import java.util.Locale;

/**
 * Detects breeder-culls list requests on {@code GET /weighment/schedules}.
 * {@code source=BREEDER}, {@code ordertype=BREEDER}, or {@code saleType=BRCULLS} selects this flow.
 */
public final class BreederCullsListFilter {

    private BreederCullsListFilter() {}

    public static boolean matches(String saleType, String source, String orderType) {
        return isToken(source, BreederCullsConstants.SOURCE)
                || isToken(orderType, BreederCullsConstants.ORDER_TYPE_ALIAS)
                || isToken(saleType, BreederCullsConstants.SALE_TYPE);
    }

    private static boolean isToken(String raw, String expected) {
        return raw != null && expected.equalsIgnoreCase(raw.trim().toUpperCase(Locale.ROOT));
    }
}
