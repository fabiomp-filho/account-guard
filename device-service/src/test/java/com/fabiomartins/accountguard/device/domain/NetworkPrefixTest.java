package com.fabiomartins.accountguard.device.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NetworkPrefixTest {

    @Test
    void groupsIpv4ByTwentyFourBitPrefix() {
        assertThat(NetworkPrefix.of("201.17.88.140")).contains("v4:201.17.88");
        assertThat(NetworkPrefix.of("201.17.88.7")).isEqualTo(NetworkPrefix.of("201.17.88.140"));
    }

    @Test
    void groupsIpv6ByFortyEightBitPrefix() {
        assertThat(NetworkPrefix.of("2804:14c:65:1::10")).contains("v6:2804014c0065");
    }

    @Test
    void neverResolvesHostNames() {
        assertThat(NetworkPrefix.of("example.com")).isEmpty();
        assertThat(NetworkPrefix.of("")).isEmpty();
    }
}
