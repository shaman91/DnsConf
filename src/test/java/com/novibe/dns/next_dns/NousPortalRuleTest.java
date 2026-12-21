package com.novibe.dns.next_dns;

import com.novibe.common.util.DataParser;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class NousPortalRuleTest {
    @Test
    void portalRuleIsIsolatedIdempotentAndReversible() throws Exception {
        String source = Files.readString(Path.of("openai-working")).replace("\r\n", "\n");
        String domain = "portal.nousresearch.com";
        String target = "dns.bezmezhau.com";
        assertEquals(List.of(target), source.lines()
                .flatMap(line -> DataParser.parseRedirectLine(line).stream())
                .filter(entry -> domain.equals(entry.domain()))
                .map(entry -> entry.ip()).toList(), domain);
        String before = source.replace(target + " " + domain + "\n", "");
        var baseline = RewriteDryRun.plan(List.of(), List.of(), List.of(before), true);
        var updated = RewriteDryRun.plan(baseline.expected(), List.of(), List.of(source), true);
        assertEquals(List.of(new RewriteDryRun.Change(domain, null, target)), updated.changes());
        assertTrue(RewriteDryRun.plan(updated.expected(), List.of(), List.of(source), true).changes().isEmpty());
        assertEquals(baseline.expected(), RewriteDryRun.plan(updated.expected(), List.of(), List.of(before), true).expected());
    }
}

