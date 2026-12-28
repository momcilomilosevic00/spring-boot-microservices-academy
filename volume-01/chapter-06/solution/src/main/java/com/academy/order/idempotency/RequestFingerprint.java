package com.academy.order.idempotency;
import com.academy.order.dto.*;
import com.academy.order.exception.OrderRuleException;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

public final class RequestFingerprint {
    private RequestFingerprint() {}
    public static CreateOrderRequest normalize(CreateOrderRequest request) {
        var grouped = new TreeMap<String, Integer>();
        if (request == null || request.items() == null || request.items().isEmpty())
            throw new OrderRuleException("Order must contain an item");
        for (var i : request.items()) {
            if (i == null || i.product() == null || i.product().isBlank()
                    || i.product().length() > 255 || i.quantity() < 1
                    || i.product().indexOf(0) >= 0
                    || !StandardCharsets.UTF_8.newEncoder().canEncode(i.product()))
                throw new OrderRuleException("Invalid item");
            try {
                grouped.merge(i.product(), i.quantity(), Math::addExact);
            } catch (ArithmeticException ex) {
                throw new OrderRuleException("Quantity overflow");
            }
        }
        return new CreateOrderRequest(grouped.entrySet().stream()
            .map(e -> new CreateOrderItemRequest(e.getKey(), e.getValue()))
            .toList());
    }
    public static String hash(CreateOrderRequest request) {
        var normalized = normalize(request);
        try {
            var bytes = new ByteArrayOutputStream();
            var out = new DataOutputStream(bytes);
            out.writeInt(1); // fingerprint format version
            out.writeInt(normalized.items().size());
            for (var item : normalized.items()) {
                byte[] name = item.product().getBytes(StandardCharsets.UTF_8);
                out.writeInt(name.length);
                out.write(name);
                out.writeInt(item.quantity());
            }
            return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray()));
        } catch (IOException | NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
