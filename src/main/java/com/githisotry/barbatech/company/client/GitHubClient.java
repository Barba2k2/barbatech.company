package com.githisotry.barbatech.company.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.githisotry.barbatech.company.model.CommitRecord;
import com.githisotry.barbatech.company.util.LinkHeaderParser;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Service
public class GitHubClient {

    private static final String API = "https://api.github.com"
    private final RestTemplate restTemplate
    private final ObjectMapper mapper = new ObjectMapper()

    public GitHubClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate
    }

    public List<String> listRepos(String scope, String org, String user, List<String> explicitRepos) {
        if (explicitRepos != null && !explicitRepos.isEmpty()) {
            return explicitRepos
        }
        String url
        switch (scope == null ? "me" : scope) {
            case "org" -> url = API + "/orgs/" + org + "/repos?type=all&per_page=100"
            case "user" -> url = API + "/users/" + user + "/repos?type=all&per_page=100"
            default -> url = API + "/user/repos?affiliation=owner,collaborator,organization_member&visibility=all&per_page=100"
        }
        List<String> repos = new ArrayList<>()
        for (String page = url; page != null; ) {
            ResponseEntity<String> resp = exchangeWithRetry(page, HttpMethod.GET, null)
            if (!resp.getStatusCode().is2xxSuccessful()) break
            String body = resp.getBody()
            try {
                JsonNode arr = mapper.readTree(body)
                for (JsonNode repo : arr) {
                    String fullName = repo.get("full_name").asText()
                    repos.add(fullName)
                }
            } catch (Exception ignored) {}
            page = nextLink(resp.getHeaders())
        }
        return repos
    }

    public List<CommitRecord> listCommits(String repoFullName, String author, OffsetDateTime since, OffsetDateTime until, boolean excludeMerges) {
        String url = API + "/repos/" + repoFullName + "/commits?per_page=100"
        if (author != null && !author.isBlank()) {
            url += "&author=" + author
        }
        if (since != null) {
            url += "&since=" + since.toString()
        }
        if (until != null) {
            url += "&until=" + until.toString()
        }
        List<CommitRecord> commits = new ArrayList<>()
        for (String page = url; page != null; ) {
            ResponseEntity<String> resp = exchangeWithRetry(page, HttpMethod.GET, null)
            if (!resp.getStatusCode().is2xxSuccessful()) break
            try {
                JsonNode arr = mapper.readTree(resp.getBody())
                for (JsonNode node : arr) {
                    boolean isMerge = false
                    JsonNode parents = node.get("parents")
                    if (parents != null && parents.isArray()) {
                        isMerge = parents.size() > 1
                    }
                    if (excludeMerges && isMerge) continue

                    String sha = node.path("sha").asText()
                    JsonNode commit = node.get("commit")
                    JsonNode authorNode = commit.get("author")
                    OffsetDateTime authorDate = OffsetDateTime.parse(authorNode.get("date").asText())
                    String authorName = optText(authorNode, "name")
                    String authorEmail = optText(authorNode, "email")

                    JsonNode ghAuthor = node.get("author")
                    String login = ghAuthor != null && !ghAuthor.isNull() ? optText(ghAuthor, "login") : null

                    String authorKey = (login != null && !login.isBlank())
                            ? "login:" + login
                            : "email:" + (authorEmail == null ? "" : authorEmail.toLowerCase())

                    String message = optText(commit, "message")
                    String messageShort = (message == null) ? "" : message.split("\\R", 2)[0]

                    commits.add(new CommitRecord(
                            repoFullName,
                            sha,
                            authorKey,
                            login,
                            authorName,
                            authorEmail,
                            authorDate,
                            isMerge,
                            messageShort
                    ))
                }
            } catch (Exception ignored) {}
            page = nextLink(resp.getHeaders())
        }
        commits.sort(Comparator.comparing(CommitRecord::authorKey).thenComparing(CommitRecord::authorDate))
        return commits
    }

    private String nextLink(HttpHeaders headers) {
        String link = headers.getFirst("Link")
        Map<String, String> rels = LinkHeaderParser.parse(link)
        return rels.get("next")
    }

    private ResponseEntity<String> exchangeWithRetry(String url, HttpMethod method, HttpEntity<?> requestEntity) {
        int attempts = 0
        long delay = 500
        while (true) {
            try {
                return restTemplate.exchange(URI.create(url), method, requestEntity, String.class)
            } catch (RestClientResponseException ex) {
                int status = ex.getRawStatusCode()
                if (status == 304) {
                    return new ResponseEntity<>(ex.getResponseBodyAsString(), HttpStatus.NOT_MODIFIED)
                }
                if ((status == 429 || status >= 500) && attempts < 5) {
                    attempts++
                    sleep(delay)
                    delay = Math.min(delay * 2, 8000)
                    continue
                }
                throw ex
            }
        }
    }

    private static String optText(JsonNode node, String field) {
        if (node == null) return null
        JsonNode v = node.get(field)
        return (v == null || v.isNull()) ? null : v.asText()
    }

    private static void sleep(long millis) {
        try { TimeUnit.MILLISECONDS.sleep(millis); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
    }
}
