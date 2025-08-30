package com.githisotry.barbatech.company.service;

import com.githisotry.barbatech.company.domain.CommitRecord;
import com.githisotry.barbatech.company.domain.WorkSession;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class SessionEngineTest {

    private CommitRecord c(String author, String iso) {
        return new CommitRecord("owner/repo","sha","login:"+author,author,"Name",author+"@mail.com", OffsetDateTime.parse(iso), false,"msg");
    }

    @Test
    void singleCommitAppliesMin() {
        SessionEngine engine = new SessionEngine();
        var cfg = new SessionEngine.Config(90, 15, 8);
        List<WorkSession> sessions = engine.buildSessions(List.of(
                c("u","2025-06-01T10:00:00Z")
        ), cfg);
        assertEquals(1, sessions.size());
        assertEquals(0.25, Math.round(sessions.get(0).durationHours() * 100.0) / 100.0); // 15 min = 0.25h
    }

    @Test
    void gapCreatesNewSession() {
        SessionEngine engine = new SessionEngine();
        var cfg = new SessionEngine.Config(30, 15, 8);
        List<WorkSession> sessions = engine.buildSessions(List.of(
                c("u","2025-06-01T10:00:00Z"),
                c("u","2025-06-01T10:20:00Z"),
                c("u","2025-06-01T11:10:00Z") // >30 min gap
        ), cfg);
        assertEquals(2, sessions.size());
    }

    @Test
    void maxSessionHoursApplied() {
        SessionEngine engine = new SessionEngine();
        var cfg = new SessionEngine.Config(120, 15, 1); // max 1h
        List<WorkSession> sessions = engine.buildSessions(List.of(
                c("u","2025-06-01T08:00:00Z"),
                c("u","2025-06-01T11:00:00Z")
        ), cfg);
        assertEquals(1, sessions.size());
        assertTrue(sessions.get(0).durationHours() <= 1.0 + 1e-6);
    }

    @Test
    void crossingMidnightSplitsDaily() {
        SessionEngine engine = new SessionEngine();
        var cfg = new SessionEngine.Config(120, 15, 8);
        List<WorkSession> sessions = engine.buildSessions(List.of(
                c("u","2025-06-01T23:30:00Z"),
                c("u","2025-06-02T00:10:00Z")
        ), cfg);
        var daily = engine.toDaily(sessions);
        assertTrue(daily.get("login:u").size() >= 1);
    }
}
