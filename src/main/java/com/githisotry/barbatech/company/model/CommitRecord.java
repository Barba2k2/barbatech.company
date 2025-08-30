package com.githisotry.barbatech.company.model;

import java.time.OffsetDateTime;

public record CommitRecord(
        String repo,
        String sha,
        String authorKey,
        String authorLogin,
        String authorName,
        String authorEmail,
        OffsetDateTime authorDate,
        boolean isMerge,
        String messageShort
) {}
