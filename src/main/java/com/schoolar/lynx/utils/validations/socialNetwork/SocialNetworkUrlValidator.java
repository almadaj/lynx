package com.schoolar.lynx.utils.validations.socialNetwork;

import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
public class SocialNetworkUrlValidator {

    private static final Map<String, Set<String>> ALLOWED_DOMAINS = Map.of(
            "instagram", Set.of("instagram.com"),
            "facebook", Set.of("facebook.com", "fb.com"),
            "youtube", Set.of("youtube.com", "youtu.be"),
            "tiktok", Set.of("tiktok.com"),
            "linkedin", Set.of("linkedin.com"),
            "whatsapp", Set.of("whatsapp.com", "wa.me"),
            "telegram", Set.of("t.me", "telegram.me"),
            "pinterest", Set.of("pinterest.com", "pin.it"),
            "vk", Set.of("vk.com"),
            "x", Set.of("x.com", "twitter.com")
    );

    public boolean isValid(String socialNetworkName, String url) {
        if (socialNetworkName == null || url == null || url.isBlank()) {
            return false;
        }

        Set<String> allowedDomains = ALLOWED_DOMAINS.get(
                socialNetworkName.trim().toLowerCase(Locale.ROOT)
        );

        if (allowedDomains == null) {
            return false;
        }

        try {
            URI uri = URI.create(url);
            String host = uri.getHost();

            if (!"https".equalsIgnoreCase(uri.getScheme())
                    || host == null
                    || uri.getUserInfo() != null
                    || (uri.getPort() != -1 && uri.getPort() != 443)) {
                return false;
            }

            host = host.toLowerCase(Locale.ROOT);

            String finalHost = host;
            return allowedDomains.stream().anyMatch(domain ->
                    finalHost.equals(domain) || finalHost.endsWith("." + domain)
            );

        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}

