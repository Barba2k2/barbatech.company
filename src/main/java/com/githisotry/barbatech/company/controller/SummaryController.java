package com.githisotry.barbatech.company.controller;

import com.githisotry.barbatech.company.model.SummaryResponse;
import com.githisotry.barbatech.company.config.AppGithubProperties;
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
import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/v1")
@Validated
public class SummaryController {

    private final GitHubClient gitHubClient
    private final SessionEngine sessionEngine
    private final AppGithubProperties props

    public SummaryController(GitHubClient gitHubClient, SessionEngine sessionEngine, AppGithubProperties props) {
        this.gitHubClient = gitHubClient
        this.sessionEngine = sessionEngine
        this.props = props
    }

    @GetMapping("/summary")
    public SummaryResponse summary(
            @RequestParam(required = false) String author,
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

        List<String> explicitRepos = (repos == null || repos.isBlank()) ? List.of() :
                Arrays.stream(repos.split(",")).map(String::trim).filter(s -> !s.isBlank()).toList()

        List<String> repoList = gitHubClient.listRepos(scope, org, user, explicitRepos)

        boolean exclM = excludeMerges != null ? excludeMerges : props.isExcludeMerges()
        int gap = gapMinutes != null ? gapMinutes : props.getGapMinutes()
        int min = minSessionMinutes != null ? minSessionMinutes : props.getMinSessionMinutes()
        Integer max = maxSessionHours != null ? maxSessionHours : props.getMaxSessionHours()

        // Coleta commits
        List<CommitRecord> commits = repoList.parallelStream()
                .flatMap(r -> gitHubClient.listCommits(r, author, sinceO, untilO, exclM).stream())
                .toList()

        // Sessions e summary
        SessionEngine.Config cfg = new SessionEngine.Config(gap, min, max)
        List<WorkSession> sessions = sessionEngine.buildSessions(commits, cfg)
        List<AuthorSummary> summaries = sessionEngine.summarize(commits, sessions)

        return new SummaryResponse(
                new SummaryResponse.Period(sinceO, untilO),
                new SummaryResponse.Config(gap, min, max, exclM),
                summaries
        )
    }
}
