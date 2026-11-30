package org.telegram.friendsgram;

import java.util.Locale;

public final class ServerEndpoint {
    public static final int DEFAULT_PORT = 10443;
    public static final String PREFERENCES = "friendsgram_server";
    public static final String ADDRESS = "address";
    public static final String AUTHENTICATED = "authenticated";
    public final String host;
    public final int port;

    private ServerEndpoint(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public static ServerEndpoint parse(String input) {
        String[] endpoint = input.trim().toLowerCase(Locale.ROOT).split(":", -1);
        String host = endpoint[0];
        if (endpoint.length > 2 || host.isEmpty() || host.length() > 253) {
            throw new IllegalArgumentException("Enter an IPv4 address or domain, optionally followed by :port.");
        }
        String[] labels = host.split("\\.", -1);
        if (host.matches("[0-9.]+")) {
            if (labels.length != 4) {
                throw new IllegalArgumentException("Enter all four parts of the IPv4 address.");
            }
            for (String label : labels) {
                if (!label.matches("0|[1-9][0-9]{0,2}") || Integer.parseInt(label) > 255) {
                    throw new IllegalArgumentException("Enter a valid IPv4 address.");
                }
            }
        } else {
            for (String label : labels) {
                if (!label.matches("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")) {
                    throw new IllegalArgumentException("Enter a valid domain name without a URL scheme.");
                }
            }
        }
        int port = DEFAULT_PORT;
        if (endpoint.length == 2) {
            if (!endpoint[1].matches("[0-9]{1,5}")) {
                throw new IllegalArgumentException("Enter a port between 1 and 65535.");
            }
            port = Integer.parseInt(endpoint[1]);
            if (port < 1 || port > 65535) {
                throw new IllegalArgumentException("Enter a port between 1 and 65535.");
            }
        }
        return new ServerEndpoint(host, port);
    }

    @Override
    public String toString() {
        return port == DEFAULT_PORT ? host : host + ":" + port;
    }
}
