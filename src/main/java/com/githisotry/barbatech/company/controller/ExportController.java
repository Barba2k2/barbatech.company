package com.githisotry.barbatech.company.controller;

import com.githisotry.barbatech.company.config.AppGithubProperties;
import com.githisotry.barbatech.company.model.AuthorSummary;
import com.githisotry.barbatech.company.model.CommitRecord;
import com.githisotry.barbatech.company.model.WorkSession;
import com.githisotry.barbatech.company.service.ExportService;
import com.githisotry.barbatech.company.client.GitHubClient;
import com.githisotry.barbatech.company.service.SessionEngine;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;
import java.util.*;

@RestController
@RequestMapping("/v1/export")
@Validated
public class ExportController {

    private final GitHubClient gitHubClient
    private final SessionEngine sessionEngine
    private final ExportService exportService
    private final AppGithubProperties props

    public ExportController(GitHubClient gitHubClient, SessionEngine sessionEngine, ExportService exportService, AppGithubProperties props) {
        this.gitHubClient = gitHubClient
        this.sessionEngine = sessionEngine
        this.exportService = exportService
        this.props = props
    }

    @GetMapping(value = "/summary.csv", produces = "text/csv")
    public ResponseEntity<byte[]> exportSummaryCsv(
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
        var bundle = compute(author, since, until, scope, org, user, repos, excludeMerges, gapMinutes, minSessionMinutes, maxSessionHours)
        byte[] data = exportService.toCsvSummary(bundle.summaries)
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=summary.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(data)
    }

    @GetMapping(value = "/summary.xlsx", produces = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    public ResponseEntity<byte[]> exportSummaryXlsx(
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
        var bundle = compute(author, since, until, scope, org, user, repos, excludeMerges, gapMinutes, minSessionMinutes, maxSessionHours)
        byte[] data = exportService.toXlsxSummary(bundle.summaries, bundle.dailyByAuthor, bundle.commits)
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=summary.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(data)
    }

    @GetMapping(value = "/commits.csv", produces = "text/csv")
    public ResponseEntity<byte[]> exportCommitsCsv(
            @RequestParam(required = false) String author,
            @RequestParam(required = false) String since,
            @RequestParam(required = false) String until,
            @RequestParam(defaultValue = "me") @Pattern(regexp = "me|org|user") String scope,
            @RequestParam(required = false) String org,
            @RequestParam(required = false) String user,
            @RequestParam(required = false) String repos,
            @RequestParam(required = false) Boolean excludeMerges
    ) {
        OffsetDateTime sinceO = since == null ? null : OffsetDateTime.parse(since)
        OffsetDateTime untilO = until == null ? null : OffsetDateTime.parse(until)
        List<String> explicitRepos = (repos == null || repos.isBlank()) ? List.of()
                : Arrays.stream(repos.split(",")).map(String::trim).filter(s -> !s.isBlank()).toList()
        boolean exclM = excludeMerges != null ? excludeMerges : props.isExcludeMerges()
        List<String> repoList = gitHubClient.listRepos(scope, org, user, explicitRepos)
        List<CommitRecord> commits = repoList.parallelStream()
                .flatMap(r -> gitHubClient.listCommits(r, author, sinceO, untilO, exclM).stream())
                .toList()
        byte[] data = exportService.toCsvCommits(commits)
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=commits.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(data)
    }

    @GetMapping(value = "/sessions.csv", produces = "text/csv")
    public ResponseEntity<byte[]> exportSessionsCsv(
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
        var bundle = compute(author, since, until, scope, org, user, repos, excludeMerges, gapMinutes, minSessionMinutes, maxSessionHours)
        byte[] data = exportService.toCsvSessions(bundle.sessions)
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=sessions.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(data)
    }

    private static final class Bundle {
        List<CommitRecord> commits
        List<WorkSession> sessions
        List<AuthorSummary> summaries
        Map<String, List<com.githisotry.barbatech.company.model.AuthorDaily>> dailyByAuthor
    }

    private Bundle compute(String author, String since, String until, String scope, String org, String user, String repos,
                           Boolean excludeMerges, Integer gapMinutes, Integer minSessionMinutes, Integer maxSessionHours) {
        OffsetDateTime sinceO = since == null ? null : OffsetDateTime.parse(since)
        OffsetDateTime untilO = until == null ? null : OffsetDateTime.parse(until)

        List<String> explicitRepos = (repos == null || repos.isBlank()) ? List.of()
                : Arrays.stream(repos.split(",")).map(String::trim).filter(s -> !s.isBlank()).toList()
        List<String> repoList = gitHubClient.listRepos(scope, org, user, explicitRepos)

        boolean exclM = excludeMerges != null ? excludeMerges : props.isExcludeMerges()
        int gap = gapMinutes != null ? gapMinutes : props.getGapMinutes()
        int min = minSessionMinutes != null ? minSessionMinutes : props.getMinSessionMinutes()
        Integer max = maxSessionHours != null ? maxSessionHours : props.getMaxSessionHours()

        List<CommitRecord> commits = repoList.parallelStream()
                .flatMap(r -> gitHubClient.listCommits(r, author, sinceO, untilO, exclM).stream())
                .toList()
        SessionEngine.Config cfg = new SessionEngine.Config(gap, min, max)
        List<WorkSession> sessions = sessionEngine.buildSessions(commits, cfg)
        Map<String, List<com.githisotry.barbatech.company.model.AuthorDaily>> daily = sessionEngine.toDaily(sessions)
        List<AuthorSummary> summaries = sessionEngine.summarize(commits, sessions)

        Bundle b = new Bundle()
        b.commits = commits; b.sessions = sessions; b.summaries = summaries; b.dailyByAuthor = daily
        return b
    }
}
