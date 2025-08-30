package com.githisotry.barbatech.company.model;

import java.time.OffsetDateTime;

public record WorkSession(
        String authorKey,
        OffsetDateTime start,
        OffsetDateTime end,
        double durationHours,
        int commitsInSession
) {}
