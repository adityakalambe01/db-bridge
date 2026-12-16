package com.innodaredevil.dbbridge.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class HttpsDeploymentValidator implements ApplicationRunner {
    private final boolean requireHttps;
    private final boolean sslEnabled;

    public HttpsDeploymentValidator(
        @Value("${dbbridge.require-https:false}") boolean requireHttps,
        @Value("${server.ssl.enabled:false}") boolean sslEnabled
    ) {
        this.requireHttps = requireHttps;
        this.sslEnabled = sslEnabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (requireHttps && !sslEnabled) {
            throw new IllegalStateException(
                "HTTPS must be enabled in production deployments; configure server.ssl");
        }
    }
}
