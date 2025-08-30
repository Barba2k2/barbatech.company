package com.githisotry.barbatech.company.model;

import java.time.OffsetDateTime;

public record AuthorSummary(
        String authorKey,
        OffsetDateTime firstCommit,
        OffsetDateTime lastCommit,
        int totalCommits,
        int totalSessions,
        double estimatedHours,
        int activeDays,
        double avgHoursPerActiveDay
) {}
