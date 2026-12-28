package com.academy.order;
import com.academy.order.dto.*;
import com.academy.order.idempotency.RequestFingerprint;
import com.academy.order.exception.OrderRuleException;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class FingerprintTest {
    static CreateOrderRequest req(CreateOrderItemRequest... items) {
        return new CreateOrderRequest(List.of(items));
    }
    static CreateOrderItemRequest item(String p,int q) {
        return new CreateOrderItemRequest(p,q);
    }
    @Test void canonicalGroupingAndOrdering() {
        var a=req(item("Mouse",1),item("Laptop",2),item("Mouse",3));
        var b=req(item("Mouse",4),item("Laptop",2));
        assertEquals(RequestFingerprint.hash(a),RequestFingerprint.hash(b));
        assertEquals(List.of(item("Laptop",2),item("Mouse",4)),
            RequestFingerprint.normalize(a).items());
        assertNotEquals(RequestFingerprint.hash(a),
            RequestFingerprint.hash(req(item("Mouse",5),item("Laptop",2))));
    }
    @Test void framingAndVector() {
        String hash=RequestFingerprint.hash(req(item("Laptop",2)));
        assertEquals("147bc393f63f9d5baf9b2c8fae8d4ce0d951339a132510c3568659e595fe86fb",hash);
        assertNotEquals(RequestFingerprint.hash(req(item("A1",2))),
            RequestFingerprint.hash(req(item("A",12))));
        assertNotEquals(RequestFingerprint.hash(req(item("a",1))),
            RequestFingerprint.hash(req(item("A",1))));
        assertNotEquals(RequestFingerprint.hash(req(item("A ",1))),
            RequestFingerprint.hash(req(item("A",1))));
        System.out.println("fingerprint Laptop x2: "+hash);
    }
    @Test void lowercaseHexAndDeterminism() {
        var request = req(item("Laptop", 2));
        String hash = RequestFingerprint.hash(request);
        assertTrue(hash.matches("[0-9a-f]{64}"));
        assertEquals(hash, RequestFingerprint.hash(request));
    }
    @Test void overflowAndInvalidText() {
        assertThrows(OrderRuleException.class,()->RequestFingerprint.hash(
            req(item("A",Integer.MAX_VALUE),item("A",1))));
        assertThrows(OrderRuleException.class,()->RequestFingerprint.hash(
            req(item("A\u0000",1))));
        assertThrows(OrderRuleException.class,()->RequestFingerprint.hash(
            req(item("\ud800",1))));
    }
}
