package com.academy.order;

import com.academy.order.observability.CorrelationIdFilter;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class CorrelationIdFilterTest {
    final CorrelationIdFilter filter = new CorrelationIdFilter();

    @Test void suppliedIdAndCleanupOnException() {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        request.addHeader("X-Correlation-ID", "client-123");
        assertThrows(ServletException.class, () ->
            filter.doFilter(request, response, (req, res) -> {
                assertEquals("client-123", MDC.get("correlationId"));
                throw new ServletException("test");
            }));
        assertEquals("client-123", response.getHeader("X-Correlation-ID"));
        assertNull(MDC.get("correlationId"));
    }

    @Test void generatedIdAndPriorContextRestored() throws Exception {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        request.addHeader("X-Correlation-ID", "invalid spaces");
        MDC.put("correlationId", "outer");
        try {
            filter.doFilter(request, response, (req, res) -> {
                String id = MDC.get("correlationId");
                assertEquals(id, UUID.fromString(id).toString());
                assertEquals(id, response.getHeader("X-Correlation-ID"));
            });
            assertEquals("outer", MDC.get("correlationId"));
        } finally { MDC.remove("correlationId"); }
    }

    @Test void missingAndDuplicateHeadersGenerateIds() throws Exception {
        for (boolean duplicate : new boolean[]{false, true}) {
            var request = new MockHttpServletRequest();
            var response = new MockHttpServletResponse();
            if (duplicate) {
                request.addHeader("X-Correlation-ID", "one");
                request.addHeader("X-Correlation-ID", "two");
            }
            filter.doFilter(request, response, (req, res) ->
                assertEquals(MDC.get("correlationId"),
                    response.getHeader("X-Correlation-ID")));
            UUID.fromString(response.getHeader("X-Correlation-ID"));
            assertNull(MDC.get("correlationId"));
        }
    }
}
