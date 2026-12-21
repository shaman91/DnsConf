package com.novibe.dns.next_dns;

import com.novibe.common.util.DataParser;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class HermesWorkingRuleTest {
    private static final String TARGET = "dns.bezmezhau.com";
    private static final String OLD_IP = "31.58.216.201";
    private static final String AGENT = "hermes-agent.nousresearch.com";
    private static final String CATALOG = "hermesagent.com";
    private static final String PORTAL = "portal.nousresearch.com";
    private static final String ASSETS = "web-assets.nousresearch.com";

    @Test
    void movesAgentAndPortalAndAddsOnlyTheCatalogRedirect() throws Exception {
        String source = Files.readString(Path.of("openai-working")).replace("\r\n", "\n");
        String before = source.replace(rule(source, AGENT), OLD_IP + " " + AGENT + "\n")
                .replace(rule(source, PORTAL), OLD_IP + " " + PORTAL + "\n")
                .replace(rule(source, CATALOG), "");
        assertTransition(before, source, 1, List.of(
                new RewriteDryRun.Change(AGENT, OLD_IP, TARGET),
                new RewriteDryRun.Change(PORTAL, OLD_IP, TARGET),
                new RewriteDryRun.Change(CATALOG, null, TARGET)));
    }

    @Test
    void addsOnlyHermesAndSharedAssetsWithReversibleIdempotentRules() throws Exception {
        String source = Files.readString(Path.of("openai-working")).replace("\r\n", "\n");
        String before = source.replace(rule(source, AGENT), "").replace(rule(source, ASSETS), "");
        assertTransition(before, source, 2, List.of(
                new RewriteDryRun.Change(AGENT, null, TARGET),
                new RewriteDryRun.Change(ASSETS, null, TARGET)));
    }

    private static String rule(String source, String domain) {
        // The loader deduplicates by domain, hiding conflicting targets as well as duplicates.
        assertEquals(List.of(TARGET), source.lines()
                .flatMap(line -> DataParser.parseRedirectLine(line).stream())
                .filter(entry -> domain.equals(entry.domain()))
                .map(entry -> entry.ip()).toList(), domain);
        return TARGET + " " + domain + "\n";
    }

    private static void assertTransition(String before, String source, int additions,
                                         List<RewriteDryRun.Change> changes) {
        var baseline = RewriteDryRun.plan(List.of(), List.of(), List.of(before), true);
        var updated = RewriteDryRun.plan(baseline.expected(), List.of(), List.of(source), true);
        assertEquals(baseline.afterCount() + additions, updated.afterCount());
        assertEquals(changes, updated.changes());
        assertTrue(RewriteDryRun.plan(updated.expected(), List.of(), List.of(source), true).changes().isEmpty());
        assertEquals(baseline.expected(), RewriteDryRun.plan(updated.expected(), List.of(), List.of(before), true).expected());
    }
}
