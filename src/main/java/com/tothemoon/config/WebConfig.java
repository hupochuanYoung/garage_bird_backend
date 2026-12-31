package com.tothemoon.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {
  private final PortalRateLimit limiter;
  private final String[] corsOriginPatterns;

  public WebConfig(PortalRateLimit limiter, @Value("${garagebird.cors-allowed-origin-patterns}") String[] corsOriginPatterns) {
    this.limiter = limiter;
    this.corsOriginPatterns = corsOriginPatterns;
  }

  /**
   * Browser clients (Flutter web, portal). Origins come from garagebird.cors-allowed-origin-patterns;
   * there is no cookie auth, so credentials stay off.
   */
  @Override
  public void addCorsMappings(CorsRegistry registry) {
    registry.addMapping("/vehicle-makes/**").allowedOriginPatterns(corsOriginPatterns).allowedMethods("GET");
    registry.addMapping("/api/**")
        .allowedOriginPatterns(corsOriginPatterns)
        .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
        .allowedHeaders("Authorization", "Content-Type", "Accept", "Idempotency-Key")
        .exposedHeaders("Location", "Cache-Control")
        .maxAge(3600);
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(limiter).addPathPatterns("/api/v1/public/**");
  }
}
