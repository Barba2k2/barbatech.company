package com.githisotry.barbatech.company.controller;

import com.githisotry.barbatech.company.config.AppGithubProperties;
import com.githisotry.barbatech.company.model.AuthorDaily;
import com.githisotry.barbatech.company.model.AuthorSummary;
import com.githisotry.barbatech.company.model.CommitRecord;
import com.githisotry.barbatech.company.model.WorkSession;
import com.githisotry.barbatech.company.client.GitHubClient;
import com.githisotry.barbatech.company.service.SessionEngine;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;
import java.util.*;

@RestController
@RequestMapping("/v1")
@Validated
public class AuthorController {

    public record AuthorDetailResponse(AuthorSummary summary, List<AuthorDaily> daily, List<WorkSession> sessions) {}

    private final GitHubClient gitHubClient
    private final SessionEngine sessionEngine
    private final AppGithubProperties props

    public AuthorController(GitHubClient gitHubClient, SessionEngine sessionEngine, AppGithubProperties props) {
        this.gitHubClient = gitHubClient
        this.sessionEngine = sessionEngine
        this.props = props
    }

    @GetMapping("/author/{authorKey}")
    public AuthorDetailResponse author(
            @PathVariable String authorKey,
            @RequestParam(required = false) String since,
            @RequestParam(required = false) String until,
            @RequestParam(defaultValue = "me") @Pattern(regexp = "me|org|user") String scope,
            @RequestParam(required = false) String org,
            @RequestParam(required = false) String user,
            @RequestParam(required = false) String repos,
            @RequestParam(required = false) Boolean excludeMerges,
            @RequestParam(required = false) @Min(5) @Max(300) Integer gapMinutes,
            @RequestParam(required = false) @Min(1) @Max(480) Integer minSessionMinutes,
            @RequestParam(required = false) @Min(1) @Max(24) Integer maxSessionHours
    ) {
        OffsetDateTime sinceO = since == null ? null : OffsetDateTime.parse(since)
        OffsetDateTime untilO = until == null ? null : OffsetDateTime.parse(until)

        List<String> explicitRepos = (repos == null || repos.isBlank()) ? List.of()
                : Arrays.stream(repos.split(",")).map(String::trim).filter(s -> !s.isBlank()).toList()
        List<String> repoList = gitHubClient.listRepos(scope, org, user, explicitRepos)

        boolean exclM = excludeMerges != null ? excludeMerges : props.isExcludeMerges()
        int gap = gapMinutes != null ? gapMinutes : props.getGapMinutes()
        int min = minSessionMinutes != null ? minSessionMinutes : props.getMinSessionMinutes()
        Integer max = maxSessionHours != null ? maxSessionHours : props.getMaxSessionHours()

        String authorParam = authorKey.startsWith("login:") ? authorKey.substring(6) :
                (authorKey.startsWith("email:") ? authorKey.substring(6) : authorKey)

        List<CommitRecord> commits = repoList.parallelStream()
                .flatMap(r -> gitHubClient.listCommits(r, authorParam, sinceO, untilO, exclM).stream())
                .filter(c -> c.authorKey().equals(authorKey) || c.authorKey().contains(authorParam))
                .toList()

        SessionEngine.Config cfg = new SessionEngine.Config(gap, min, max)
        List<WorkSession> sessions = sessionEngine.buildSessions(commits, cfg)
        Map<String, List<AuthorDaily>> daily = sessionEngine.toDaily(sessions)
        List<AuthorSummary> summaries = sessionEngine.summarize(commits, sessions)
        AuthorSummary summary = summaries.stream().findFirst().orElse(null)

        return new AuthorDetailResponse(summary, daily.getOrDefault(authorKey, List.of()), sessions)
    }
}
