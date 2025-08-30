package com.githisotry.barbatech.company.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.github")
public class AppGithubProperties {

    private String token = ""
    private String defaultScope = "me"; // me|org|user
    private String org = ""
    private String user = ""
    private boolean excludeMerges = true

    @Min(5) @Max(300)
    private int gapMinutes = 90

    @Min(1) @Max(480)
    private int minSessionMinutes = 15

    @Min(1) @Max(24)
    private int maxSessionHours = 8

    // getters/setters (sem Lombok)
    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }

    public String getDefaultScope() { return defaultScope; }
    public void setDefaultScope(String defaultScope) { this.defaultScope = defaultScope; }

    public String getOrg() { return org; }
    public void setOrg(String org) { this.org = org; }

    public String getUser() { return user; }
    public void setUser(String user) { this.user = user; }

    public boolean isExcludeMerges() { return excludeMerges; }
    public void setExcludeMerges(boolean excludeMerges) { this.excludeMerges = excludeMerges; }

    public int getGapMinutes() { return gapMinutes; }
    public void setGapMinutes(int gapMinutes) { this.gapMinutes = gapMinutes; }

    public int getMinSessionMinutes() { return minSessionMinutes; }
    public void setMinSessionMinutes(int minSessionMinutes) { this.minSessionMinutes = minSessionMinutes; }

    public int getMaxSessionHours() { return maxSessionHours; }
    public void setMaxSessionHours(int maxSessionHours) { this.maxSessionHours = maxSessionHours; }
}
