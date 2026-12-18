package com.innodaredevil.dbbridge.engine.connector;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class DestinationPolicy {
    private static volatile String configuredAllowlist;

    private DestinationPolicy() {
    }

    static void setAllowlist(String allowlist) {
        configuredAllowlist = allowlist == null ? "" : allowlist.trim();
    }

    static void validate(
        String connectorId,
        String host,
        ConnectionConfigNormalizer.HostResolver resolver
    ) {
        resolveAndValidate(connectorId, host, resolver);
    }

    static String resolveAndPin(
        String connectorId,
        String host,
        ConnectionConfigNormalizer.HostResolver resolver
    ) {
        return resolveAndValidate(connectorId, host, resolver);
    }

    private static String resolveAndValidate(
        String connectorId,
        String host,
        ConnectionConfigNormalizer.HostResolver resolver
    ) {
        if ("sqlite".equals(connectorId)) return "";
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Connection host is required");
        }
        String lower = host.toLowerCase(Locale.ROOT);
        List<String> addresses;
        if (isIpLiteral(lower)) {
            addresses = List.of(stripBrackets(lower));
        } else {
            try {
                addresses = resolver.resolve(lower).stream()
                    .map(InetAddress::getHostAddress)
                    .toList();
            } catch (UnknownHostException error) {
                throw new IllegalArgumentException(
                    "Connection host could not be resolved");
            }
        }
        if (addresses.isEmpty()) {
            throw new IllegalArgumentException(
                "Connection host resolved to no addresses");
        }
        List<AllowEntry> allowlist = allowlist();
        boolean hostAllowed = allowlist.stream()
            .anyMatch(entry -> entry.matchesHostname(lower));
        for (String address : addresses) {
            boolean addressAllowed = allowlist.stream()
                .anyMatch(entry -> entry.matchesAddress(address));
            boolean privateAddress = isPrivateOrLocal(address);
            if (!allowlistConfigured()) {
                if (privateAddress) {
                    throw new IllegalArgumentException(
                        "Private or local destinations are not allowed");
                }
            } else if (!hostAllowed && !addressAllowed) {
                throw new IllegalArgumentException(
                    "Connection destination is not in the configured allowlist");
            }
        }
        return addresses.get(0);
    }

    private static boolean isIpLiteral(String host) {
        try {
            InetAddress.getByName(stripBrackets(host));
            return true;
        } catch (UnknownHostException error) {
            return false;
        }
    }

    private static String stripBrackets(String host) {
        return host.startsWith("[") && host.endsWith("]")
            ? host.substring(1, host.length() - 1) : host;
    }

    private static boolean isPrivateOrLocal(String address) {
        String lower = stripBrackets(address).toLowerCase(Locale.ROOT);
        if (lower.equals("::") || lower.equals("::1")
            || lower.startsWith("fc") || lower.startsWith("fd")
            || lower.startsWith("fe8") || lower.startsWith("fe9")
            || lower.startsWith("fea") || lower.startsWith("feb")
            || lower.startsWith("127.")
            || lower.startsWith("10.")
            || lower.startsWith("0.")
            || lower.startsWith("169.254.")
            || lower.startsWith("192.168.")
            || lower.matches("^172\\.(?:1[6-9]|2[0-9]|3[01])\\..*$")) {
            return true;
        }
        try {
            InetAddress parsed = InetAddress.getByName(address);
            return parsed.isAnyLocalAddress()
                || parsed.isLoopbackAddress()
                || parsed.isLinkLocalAddress()
                || parsed.isSiteLocalAddress()
                || parsed.isMulticastAddress();
        } catch (UnknownHostException error) {
            return true;
        }
    }

    private static boolean allowlistConfigured() {
        return !allowlistRaw().isBlank();
    }

    private static String allowlistRaw() {
        String property = System.getProperty("dbbridge.destination.allowlist");
        if (property != null) return property;
        if (configuredAllowlist != null) return configuredAllowlist;
        return System.getenv().getOrDefault(
            "DBBRIDGE_DESTINATION_ALLOWLIST", "");
    }

    private static List<AllowEntry> allowlist() {
        List<AllowEntry> entries = new ArrayList<>();
        for (String raw : allowlistRaw().split(",")) {
            String value = raw.trim();
            if (!value.isEmpty()) entries.add(new AllowEntry(value));
        }
        return entries;
    }

    private record AllowEntry(String value) {
        boolean matchesHostname(String host) {
            if (value.contains("/")) return false;
            String expected = value.toLowerCase(Locale.ROOT);
            if (expected.startsWith("[") && expected.endsWith("]")) {
                expected = stripBrackets(expected);
            }
            return host.equals(expected);
        }

        boolean matchesAddress(String address) {
            if (!value.contains("/") && isIpLiteral(value)) {
                return stripBrackets(value)
                    .equalsIgnoreCase(stripBrackets(address));
            }
            return value.contains("/") && Cidr.matches(address, value);
        }
    }

    private static final class Cidr {
        static boolean matches(String address, String cidr) {
            try {
                String[] parts = cidr.split("/", 2);
                InetAddress network = InetAddress.getByName(
                    stripBrackets(parts[0]));
                InetAddress target = InetAddress.getByName(address);
                int prefix = Integer.parseInt(parts[1]);
                byte[] networkBytes = network.getAddress();
                byte[] targetBytes = target.getAddress();
                if (networkBytes.length != targetBytes.length
                    || prefix < 0 || prefix > networkBytes.length * 8) {
                    return false;
                }
                int fullBytes = prefix / 8;
                int remaining = prefix % 8;
                for (int index = 0; index < fullBytes; index++) {
                    if (networkBytes[index] != targetBytes[index]) return false;
                }
                if (remaining > 0) {
                    int mask = 0xff << (8 - remaining);
                    if ((networkBytes[fullBytes] & mask)
                        != (targetBytes[fullBytes] & mask)) return false;
                }
                return true;
            } catch (RuntimeException | UnknownHostException error) {
                return false;
            }
        }
    }
}
