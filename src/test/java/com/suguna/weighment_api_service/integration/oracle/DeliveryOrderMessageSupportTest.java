package com.suguna.weighment_api_service.integration.oracle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DeliveryOrderMessageSupportTest {

    @Test
    void isComplete_whenAllFlagsPresent() {
        String message =
                DeliveryOrderMessageSupport.PREFIX
                        + "ORDER:1001|FLAGS:WEIGHMENT,SHOP_PHOTO,CUSTOMER_ACK";
        assertTrue(DeliveryOrderMessageSupport.isComplete(message));
    }

    @Test
    void isComplete_falseUntilCustomerAck() {
        String base = DeliveryOrderMessageSupport.mergeWeighmentPayload(null, "1001", "{\"ok\":true}");
        base = DeliveryOrderMessageSupport.mergeShopPhoto(base, "1001", "shop-key");
        assertFalse(DeliveryOrderMessageSupport.isComplete(base));
    }

    @Test
    void signatureAloneSetsCustomerAck() {
        String message = DeliveryOrderMessageSupport.mergeSignatureKey(null, "1001", "sig-key");
        assertTrue(DeliveryOrderMessageSupport.hasCustomerAck(message));
        assertFalse(DeliveryOrderMessageSupport.hasShopPhoto(message));
    }

    @Test
    void customerImageUsesShopPhotoFlag() {
        String message = DeliveryOrderMessageSupport.mergeCustomerPhotoKey(null, "1001", "shop-key");
        assertTrue(DeliveryOrderMessageSupport.hasShopPhoto(message));
        assertFalse(DeliveryOrderMessageSupport.hasCustomerAck(message));
    }

    @Test
    void isComplete_whenShopPhotoDisabled_signatureCompletes() {
        String message = DeliveryOrderMessageSupport.mergeWeighmentPayload(null, "1001", "{}");
        message = DeliveryOrderMessageSupport.mergeSignatureKey(message, "1001", "sig-key");
        assertTrue(DeliveryOrderMessageSupport.isComplete(message, false, true));
        assertFalse(DeliveryOrderMessageSupport.isComplete(message, true, true));
    }

    @Test
    void isComplete_whenSignatureDisabled_shopPhotoCompletes() {
        String message = DeliveryOrderMessageSupport.mergeWeighmentPayload(null, "1001", "{}");
        message = DeliveryOrderMessageSupport.mergeShopPhoto(message, "1001", "shop-key");
        assertTrue(DeliveryOrderMessageSupport.isComplete(message, true, false));
        assertFalse(DeliveryOrderMessageSupport.isComplete(message, true, true));
    }

    @Test
    void mergeWeighment_setsWeighmentFlag() {
        String message = DeliveryOrderMessageSupport.mergeWeighmentPayload(null, "1001", "{}");
        assertTrue(DeliveryOrderMessageSupport.hasWeighmentReceived(message));
    }

    @Test
    void parseDeliveredQtyFromCompleteMessageTokens() {
        String message = "IDEMPOTENCY:k|COMPLETED:t|WT:28.5|BIRDS:30";
        assertEquals(28.5, DeliveryOrderMessageSupport.parseDeliveredWeightKg(message));
        assertEquals(30, DeliveryOrderMessageSupport.parseDeliveredBirdCount(message));
    }
}
