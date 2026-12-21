package com.novibe.dns.next_dns.http;

import com.novibe.common.exception.DnsHttpError;
import com.novibe.dns.next_dns.http.dto.response.NextDnsResponse;
import org.junit.jupiter.api.Test;

import javax.net.ssl.SSLSession;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NextDnsRateLimitedApiProcessorTest {
    @Test
    void retriesTheSameOperationOn429Or524BeforeMovingToTheNextOne() {
        List<String> calls = new ArrayList<>();
        AtomicInteger waits = new AtomicInteger();
        NextDnsRateLimitedApiProcessor.callApi(List.of("first", "second"), operation -> {
            calls.add(operation);
            if (calls.size() == 1) throw error(429);
            if (calls.size() == 2) throw error(524);
            return new NextDnsResponse<>();
        }, waits::incrementAndGet);

        assertEquals(List.of("first", "first", "first", "second"), calls);
        assertEquals(2, waits.get());
    }

    @Test
    void propagatesTheLastErrorWithoutAdvancingAfterThreeAttempts() {
        List<String> calls = new ArrayList<>();
        AtomicInteger waits = new AtomicInteger();
        DnsHttpError last = error(429);
        var observed = assertThrows(DnsHttpError.class, () -> NextDnsRateLimitedApiProcessor.callApi(
                List.of("first", "second"), operation -> {
                    calls.add(operation);
                    if (calls.size() < 3) throw error(524);
                    throw last;
                }, waits::incrementAndGet));

        assertSame(last, observed);
        assertEquals(List.of("first", "first", "first"), calls);
        assertEquals(2, waits.get());
    }

    @Test
    void doesNotAddRetriesForOtherFailedWrites() {
        AtomicInteger calls = new AtomicInteger();
        AtomicInteger waits = new AtomicInteger();
        DnsHttpError failure = error(500);
        var observed = assertThrows(DnsHttpError.class, () -> NextDnsRateLimitedApiProcessor.callApi(
                List.of("first"), operation -> {
                    calls.incrementAndGet();
                    throw failure;
                }, waits::incrementAndGet));

        assertSame(failure, observed);
        assertEquals(1, calls.get());
        assertEquals(0, waits.get());
    }

    private static DnsHttpError error(int statusCode) {
        return new DnsHttpError(new StubResponse(statusCode), null);
    }

    private record StubResponse(int statusCode) implements HttpResponse<String> {
        private static final URI URI = java.net.URI.create("https://example.com/rewrites");

        @Override public HttpRequest request() { return HttpRequest.newBuilder(URI).DELETE().build(); }
        @Override public Optional<HttpResponse<String>> previousResponse() { return Optional.empty(); }
        @Override public HttpHeaders headers() { return HttpHeaders.of(Map.of(), (name, value) -> true); }
        @Override public String body() { return "{}"; }
        @Override public Optional<SSLSession> sslSession() { return Optional.empty(); }
        @Override public URI uri() { return URI; }
        @Override public HttpClient.Version version() { return HttpClient.Version.HTTP_1_1; }
    }
}
