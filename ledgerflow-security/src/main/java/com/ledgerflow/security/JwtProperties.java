package com.ledgerflow.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "ledgerflow.security.jwt")
public class JwtProperties {

    private String secret;
    private long expirationMs = 3600000L;
}
