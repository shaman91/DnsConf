package com.novibe.common.data_sources;

import com.novibe.common.base_structures.BypassRoute;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HostsOverrideListsLoaderTest {
    @Test
    void preservesFirstSourceAndLinePriorityIncludingHostnameTargets() {
        var routes = new HostsOverrideListsLoader().parseLists(List.of(
                "# header\nai-pool.comss.one openai.com\n1.2.3.4 other.example\n0.0.0.0 blocked.example",
                "5.6.7.8 openai.com\n9.8.7.6 child.openai.com\n8.8.8.8 other.example"));
        assertEquals(List.of(
                new BypassRoute("ai-pool.comss.one", "openai.com"),
                new BypassRoute("1.2.3.4", "other.example"),
                new BypassRoute("9.8.7.6", "child.openai.com")), routes);
    }

    @Test
    void hostnameRedirectDoesNotBecomeABlockRule() {
        assertEquals(List.of("ads.example"), new HostsBlockListsLoader().parseLists(List.of(
                "pool.example openai.com\n0.0.0.0 ads.example\n1.2.3.4 allowed.example")));
    }

    @Test
    void expandsIpv4AndIpv6AliasesInSourceOrderWithoutChangingCnameHandling() {
        var routes = new HostsOverrideListsLoader().parseLists(List.of(
                "192.0.2.1 www.first.example\tsecond.example # ignore.example\r\n"
                        + "2001:db8::1 third.example fourth.example\r\n"
                        + "pool.example fifth.example",
                "192.0.2.9 second.example sixth.example"));
        assertEquals(List.of(
                new BypassRoute("192.0.2.1", "first.example"),
                new BypassRoute("192.0.2.1", "second.example"),
                new BypassRoute("2001:db8::1", "third.example"),
                new BypassRoute("2001:db8::1", "fourth.example"),
                new BypassRoute("pool.example", "fifth.example"),
                new BypassRoute("192.0.2.9", "sixth.example")), routes);
    }

    @Test
    void expandsOnlyBlockAddressAliasesForBlockLists() {
        assertEquals(List.of("first.example", "second.example", "third.example"),
                new HostsBlockListsLoader().parseLists(List.of(
                        "0.0.0.0 www.first.example second.example # ignored.example\n"
                                + "192.0.2.1 allowed.example also-allowed.example\nthird.example")));
    }
}
