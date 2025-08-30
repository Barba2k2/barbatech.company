package com.githisotry.barbatech.company.service;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestTemplate;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.junit.jupiter.api.Assertions.*;

public class GitHubClientWireMockTest {

    static WireMockServer server;
    static GitHubClient client;

    @BeforeAll
    static void setup() {
        server = new WireMockServer(0);
        server.start();

        RestTemplate rest = new RestTemplateBuilder()
                .rootUri(server.baseUrl())
                .build();
        client = new GitHubClient(rest);
    }

    @AfterAll
    static void tearDown() {
        server.stop();
    }

    @Test
    void paginatesViaLinkHeader() {
        // First page with Link: next
        server.stubFor(get(urlPathEqualTo("/repos/owner/repo/commits"))
                .withQueryParam("per_page", equalTo("100"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .withHeader("Link", "<"+server.baseUrl()+"/repos/owner/repo/commits?page=2&per_page=100>; rel=\"next\"")
                        .withBody("[{\"sha\":\"1\",\"commit\":{\"author\":{\"date\":\"2025-01-01T00:00:00Z\",\"name\":\"N\",\"email\":\"e@e\"},\"message\":\"m1\"}}, {\"sha\":\"2\",\"commit\":{\"author\":{\"date\":\"2025-01-01T00:10:00Z\",\"name\":\"N\",\"email\":\"e@e\"},\"message\":\"m2\"}}]")));

        server.stubFor(get(urlPathEqualTo("/repos/owner/repo/commits"))
                .withQueryParam("page", equalTo("2"))
                .withQueryParam("per_page", equalTo("100"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .withBody("[{\"sha\":\"3\",\"commit\":{\"author\":{\"date\":\"2025-01-01T00:20:00Z\",\"name\":\"N\",\"email\":\"e@e\"},\"message\":\"m3\"}}]")));

        var commits = client.listCommits("owner/repo", null, null, null, true);
        assertEquals(3, commits.size());
    }
}
