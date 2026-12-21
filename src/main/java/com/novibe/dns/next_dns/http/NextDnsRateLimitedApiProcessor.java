package com.novibe.dns.next_dns.http;

import com.novibe.common.exception.DnsHttpError;
import com.novibe.common.util.Log;
import com.novibe.dns.next_dns.http.dto.response.NextDnsResponse;
import lombok.experimental.UtilityClass;

import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.Function;

import static java.util.Optional.ofNullable;

@UtilityClass
public class NextDnsRateLimitedApiProcessor {

    private final int MAX_ATTEMPTS = 3;

    public <D, R extends NextDnsResponse<?>> void callApi(List<D> requestList, Function<D, R> request) {
        callApi(requestList, request, NextDnsRateLimitedApiProcessor::runRateLimiterResetWaitTimer);
    }

    <D, R extends NextDnsResponse<?>> void callApi(List<D> requestList, Function<D, R> request, Runnable waitForRetry) {
        for (int i = 0; i < requestList.size(); i++) {
            R response = callWithRetry(requestList.get(i), request, waitForRetry);
            if (ofNullable(response).map(NextDnsResponse::getErrors).isPresent()) {
                Log.fail("Failed request: " + response.getErrors());
            } else {
                Log.progress("Current success progress: " + (i + 1) + "/" + requestList.size());
            }
        }
        Log.common("\nCompleted");
    }

    private <D, R> R callWithRetry(D requestDto, Function<D, R> request, Runnable waitForRetry) {
        int attempt = 1;
        while (true) {
            try {
                return request.apply(requestDto);
            } catch (DnsHttpError e) {
                if (attempt == MAX_ATTEMPTS || (e.getCode() != 429 && e.getCode() != 524)) {
                    throw e;
                }
                Log.common("NextDNS returned HTTP %s (attempt %s/%s); waiting before retry."
                        .formatted(e.getCode(), attempt, MAX_ATTEMPTS));
                waitForRetry.run();
                attempt++;
            }
        }
    }

    private void runRateLimiterResetWaitTimer() {
        final int WAIT_SECONDS = 60;
        for (int timer = WAIT_SECONDS; timer > 0; timer--) {
            try {
                Thread.sleep(Duration.of(1, ChronoUnit.SECONDS));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting to retry NextDNS", e);
            }
            Log.progress("Waiting for reset: " + timer + " seconds");
        }
    }

}
