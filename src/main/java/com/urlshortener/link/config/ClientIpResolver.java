package com.urlshortener.link.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

// Works out the real client address for rate limiting.
// Behind a proxy (such as Cloudflare), the connection comes from the proxy, so the real address is in a header.
// A header can be faked by any client, so only name one when requests can only arrive through your proxy.
// Proxies such as Cloud Run add the real address at the END of X-Forwarded-For, so we use the last entry.
@Component
public class ClientIpResolver {

    private static final String IPV6_LOOPBACK = "0:0:0:0:0:0:0:1";
    private static final String IPV4_LOOPBACK = "127.0.0.1";

    private final String headerName;

    public ClientIpResolver(@Value("${app.client-ip-header:}") String headerName) {
        this.headerName = headerName;
    }

    public String resolve(HttpServletRequest request) {
        String fromHeader = headerValue(request);
        if (fromHeader != null) {
            return fromHeader;
        }
        return normalize(request.getRemoteAddr());
    }

    // The configured header, or null when none is set or it is missing
    private String headerValue(HttpServletRequest request) {
        if (headerName.isBlank()) {
            return null;
        }
        String value = request.getHeader(headerName);
        if (value == null || value.isBlank()) {
            return null;
        }
        return lastEntry(value);
    }

    // The final comma-separated entry: the one our own proxy added, which the client cannot fake
    private String lastEntry(String value) {
        String[] parts = value.split(",");
        return parts[parts.length - 1].trim();
    }

    // Local IPv4 and IPv6 addresses count as the same client
    private String normalize(String address) {
        if (IPV6_LOOPBACK.equals(address)) {
            return IPV4_LOOPBACK;
        }
        return address;
    }
}
