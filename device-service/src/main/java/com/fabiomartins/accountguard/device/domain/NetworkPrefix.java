package com.fabiomartins.accountguard.device.domain;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Optional;

/**
 * Groups addresses of the same network: /24 for IPv4, /48 for IPv6. A device that
 * lost its cookie is only re-identified among devices seen on the same network.
 */
public final class NetworkPrefix {

    private static final int IPV6_PREFIX_BYTES = 6;

    private NetworkPrefix() {
    }

    public static Optional<String> of(String ipAddress) {
        if (ipAddress == null || ipAddress.isBlank() || !looksLikeIpLiteral(ipAddress)) {
            return Optional.empty();
        }
        try {
            InetAddress address = InetAddress.getByName(ipAddress);
            byte[] bytes = address.getAddress();
            if (address instanceof Inet4Address) {
                return Optional.of("v4:%d.%d.%d".formatted(bytes[0] & 0xff, bytes[1] & 0xff, bytes[2] & 0xff));
            }
            if (address instanceof Inet6Address) {
                StringBuilder prefix = new StringBuilder("v6:");
                for (int index = 0; index < IPV6_PREFIX_BYTES; index++) {
                    prefix.append("%02x".formatted(bytes[index] & 0xff));
                }
                return Optional.of(prefix.toString());
            }
            return Optional.empty();
        } catch (UnknownHostException invalid) {
            return Optional.empty();
        }
    }

    /** Never resolve host names: only numeric literals are accepted. */
    private static boolean looksLikeIpLiteral(String value) {
        return value.chars().allMatch(ch -> Character.digit(ch, 16) >= 0 || ch == '.' || ch == ':');
    }
}
