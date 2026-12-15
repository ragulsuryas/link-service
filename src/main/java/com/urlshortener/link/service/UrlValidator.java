package com.urlshortener.link.service;

import static com.urlshortener.link.constant.UrlConstants.ALLOWED_SCHEMES;
import static com.urlshortener.link.constant.UrlConstants.MAX_URL_LENGTH;

import com.urlshortener.link.exception.InvalidUrlException;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class UrlValidator {

    private static final Pattern IPV4_ADDRESS = Pattern.compile("^\\d{1,3}(\\.\\d{1,3}){3}$");

    public void validate(String url) {
        checkNotEmptyAndNotTooLong(url);
        URI uri = parse(url);
        checkScheme(uri);
        checkHostExists(uri);
        checkNoCredentials(uri);
        checkNotLocalhost(uri.getHost());
        checkNotPrivateIpAddress(uri.getHost());
    }

    private void checkNotEmptyAndNotTooLong(String url) {
        if (url == null || url.isBlank()) {
            throw new InvalidUrlException("URL must not be empty");
        }
        if (url.length() > MAX_URL_LENGTH) {
            throw new InvalidUrlException("URL must not be longer than " + MAX_URL_LENGTH + " characters");
        }
    }

    private URI parse(String url) {
        try {
            return new URI(url);
        } catch (URISyntaxException e) {
            throw new InvalidUrlException("URL is not valid");
        }
    }

    // Only http and https links are allowed, so things like javascript: or ftp: are rejected
    private void checkScheme(URI uri) {
        String scheme = uri.getScheme();
        if (scheme == null || !ALLOWED_SCHEMES.contains(scheme.toLowerCase(Locale.ROOT))) {
            throw new InvalidUrlException("URL must start with http:// or https://");
        }
    }

    private void checkHostExists(URI uri) {
        if (uri.getHost() == null) {
            throw new InvalidUrlException("URL must have a host name");
        }
    }

    // Rejects links like https://user:password@example.com
    private void checkNoCredentials(URI uri) {
        if (uri.getUserInfo() != null) {
            throw new InvalidUrlException("URL must not contain a username or password");
        }
    }

    private void checkNotLocalhost(String host) {
        String name = host.toLowerCase(Locale.ROOT);
        if (name.equals("localhost") || name.endsWith(".localhost")) {
            throw new InvalidUrlException("URL must not point to localhost");
        }
    }

    // Rejects internal addresses like 127.0.0.1, 10.x.x.x, 192.168.x.x and 169.254.x.x.
    // Only IP addresses written in the URL are checked here. Host names that resolve to
    // internal IPs are handled later, in the security phase.
    private void checkNotPrivateIpAddress(String host) {
        if (!isIpAddress(host)) {
            return;
        }
        InetAddress address = toAddress(host);
        if (isInternal(address)) {
            throw new InvalidUrlException("URL must not point to an internal address");
        }
    }

    private boolean isIpAddress(String host) {
        return IPV4_ADDRESS.matcher(host).matches() || host.startsWith("[");
    }

    // Safe to call: an IP address is converted directly, no DNS lookup happens
    private InetAddress toAddress(String ipAddress) {
        try {
            return InetAddress.getByName(ipAddress);
        } catch (UnknownHostException e) {
            throw new InvalidUrlException("URL has an invalid IP address");
        }
    }

    private boolean isInternal(InetAddress address) {
        return address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isSiteLocalAddress()
                || address.isLinkLocalAddress();
    }
}
