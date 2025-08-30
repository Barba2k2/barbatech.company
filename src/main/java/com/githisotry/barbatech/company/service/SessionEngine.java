package com.githisotry.barbatech.company.service;

import com.githisotry.barbatech.company.model.AuthorDaily;
import com.githisotry.barbatech.company.model.AuthorSummary;
import com.githisotry.barbatech.company.model.CommitRecord;
import com.githisotry.barbatech.company.model.WorkSession;

import org.springframework.stereotype.Service;

import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class SessionEngine {

    public static final class Config {
        public final int gapMinutes
        public final int minSessionMinutes
        public final Integer maxSessionHours

        public Config(int gapMinutes, int minSessionMinutes, Integer maxSessionHours) {
            this.gapMinutes = gapMinutes
            this.minSessionMinutes = minSessionMinutes
            this.maxSessionHours = maxSessionHours
        }
    }

    public List<WorkSession> buildSessions(List<CommitRecord> commits, Config cfg) {
        if (commits == null || commits.isEmpty()) return List.of()
        List<WorkSession> sessions = new ArrayList<>()
        String currentAuthor = null
        OffsetDateTime sessionStart = null
        OffsetDateTime lastCommit = null
        int commitsCount = 0

        for (CommitRecord c : commits.stream()
                .sorted(Comparator.comparing(CommitRecord::authorKey).thenComparing(CommitRecord::authorDate))
                .toList()) {

            if (!Objects.equals(currentAuthor, c.authorKey())) {
                // flush previous
                if (currentAuthor != null) {
                    sessions.add(finalizeSession(currentAuthor, sessionStart, lastCommit, commitsCount, cfg))
                }
                currentAuthor = c.authorKey()
                sessionStart = c.authorDate()
                lastCommit = c.authorDate()
                commitsCount = 1
                continue
            }

            long gap = Duration.between(lastCommit, c.authorDate()).toMinutes()
            if (gap <= cfg.gapMinutes) {
                // same session
                lastCommit = c.authorDate()
                commitsCount++
            } else {
                sessions.add(finalizeSession(currentAuthor, sessionStart, lastCommit, commitsCount, cfg))
                sessionStart = c.authorDate()
                lastCommit = c.authorDate()
                commitsCount = 1
            }
        }
        if (currentAuthor != null) {
            sessions.add(finalizeSession(currentAuthor, sessionStart, lastCommit, commitsCount, cfg))
        }
        return sessions
    }

    private WorkSession finalizeSession(String authorKey, OffsetDateTime start, OffsetDateTime end, int commits, Config cfg) {
        Duration raw = Duration.between(start, end)
        if (raw.isNegative() || raw.isZero()) raw = Duration.ofMinutes(cfg.minSessionMinutes)
        Duration minD = Duration.ofMinutes(cfg.minSessionMinutes)
        Duration maxD = cfg.maxSessionHours != null ? Duration.ofHours(cfg.maxSessionHours) : Duration.ofDays(365)
        Duration clamped = clamp(raw, minD, maxD)
        double hours = clamped.toMinutes() / 60.0
        return new WorkSession(authorKey, start, end, hours, commits)
        }

    private static Duration clamp(Duration d, Duration min, Duration max) {
        if (d.compareTo(min) < 0) return min
        if (d.compareTo(max) > 0) return max
        return d
    }

    public Map<String, List<AuthorDaily>> toDaily(List<WorkSession> sessions) {
        Map<String, List<AuthorDaily>> result = new HashMap<>()
        for (WorkSession s : sessions) {
            String key = s.authorKey()
            OffsetDateTime start = s.start()
            OffsetDateTime end = s.end()

            // Divide sessão por dias
            OffsetDateTime cursor = start
            double remainingHours = s.durationHours()
            // Distribuição proporcional pela duração real (antes de clamp é mais complexo, aqui distribuímos por tempo real enquanto divide por dias)
            while (!cursor.toLocalDate().isAfter(end.toLocalDate())) {
                LocalDate day = cursor.toLocalDate()
                OffsetDateTime dayEnd = cursor.withHour(23).withMinute(59).withSecond(59).withNano(999_000_000)
                if (day.equals(end.toLocalDate())) {
                    dayEnd = end
                }
                Duration slice = Duration.between(cursor, dayEnd)
                if (slice.isNegative()) slice = Duration.ZERO
                double sliceHours = Math.min(remainingHours, Math.max(0.0, slice.toMinutes() / 60.0))
                if (sliceHours > 0) {
                    result.computeIfAbsent(key, k -> new ArrayList<>())
                            .add(new AuthorDaily(key, day, sliceHours, 1))
                    remainingHours -= sliceHours
                }
                cursor = dayEnd.plusSeconds(1)
                if (remainingHours <= 0.0001) break
            }
        }
        // Agregar por autor+dia
        return result.entrySet().stream().collect(Collectors.toMap(
                Map.Entry::getKey,
                e -> e.getValue().stream()
                        .collect(Collectors.groupingBy(AuthorDaily::date))
                        .entrySet().stream()
                        .map(x -> new AuthorDaily(
                                e.getKey(),
                                x.getKey(),
                                x.getValue().stream().mapToDouble(AuthorDaily::hours).sum(),
                                x.getValue().stream().mapToInt(AuthorDaily::sessions).sum()
                        ))
                        .sorted(Comparator.comparing(AuthorDaily::date))
                        .toList()
        ))
    }

    public List<AuthorSummary> summarize(List<CommitRecord> commits, List<WorkSession> sessions) {
        Map<String, List<CommitRecord>> byAuthor = commits.stream().collect(Collectors.groupingBy(CommitRecord::authorKey))
        Map<String, List<WorkSession>> sessByAuthor = sessions.stream().collect(Collectors.groupingBy(WorkSession::authorKey))

        List<AuthorSummary> out = new ArrayList<>()
        for (String author : byAuthor.keySet()) {
            List<CommitRecord> cList = byAuthor.get(author)
            cList.sort(Comparator.comparing(CommitRecord::authorDate))
            List<WorkSession> sList = sessByAuthor.getOrDefault(author, List.of())
            double hours = sList.stream().mapToDouble(WorkSession::durationHours).sum()
            int activeDays = toDaily(sList).getOrDefault(author, List.of()).size()
            double avgPerDay = activeDays == 0 ? 0.0 : hours / activeDays
            out.add(new AuthorSummary(
                    author,
                    cList.getFirst().authorDate(),
                    cList.getLast().authorDate(),
                    cList.size(),
                    sList.size(),
                    round2(hours),
                    activeDays,
                    round2(avgPerDay)
            ))
        }
        out.sort(Comparator.comparing(AuthorSummary::authorKey))
        return out
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0
    }
}
