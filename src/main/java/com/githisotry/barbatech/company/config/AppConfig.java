package com.githisotry.barbatech.company.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Configuration
public class AppConfig {

    @Bean
    public RestTemplate restTemplate(RestTemplateBuilder builder, AppGithubProperties props) {
        List<ClientHttpRequestInterceptor> interceptors = new ArrayList<>()
        interceptors.add((request, body, execution) -> {
            String token = props.getToken()
            if (token != null && !token.isBlank()) {
                request.getHeaders().setBearerAuth(token)
            }
            request.getHeaders().add("Accept", "application/vnd.github+json")
            request.getHeaders().add("User-Agent", "barbatech.company")
            return execution.execute(request, body)
        })
        return builder
                .setConnectTimeout(Duration.ofSeconds(20))
                .setReadTimeout(Duration.ofSeconds(60))
                .additionalInterceptors(interceptors)
                .build()
    }

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager mgr = new CaffeineCacheManager()
        mgr.setCaffeine(Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(java.time.Duration.ofMinutes(30)))
        return mgr
    }

    @Bean
    public WebMvcConfigurer corsConfigurer() {
        // CORS apenas locais (uso pessoal)
        return new WebMvcConfigurer() {
            @Override
            public void addCorsMappings(CorsRegistry registry) {
                registry.addMapping("/**")
                        .allowedOrigins("http://localhost:3000", "http://localhost:5173", "http://127.0.0.1:3000")
                        .allowedMethods("GET")
            }
        }
    }
}
