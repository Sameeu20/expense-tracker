package com.expensetracker.core.gamification;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Plain-SQL access to streak days, streak state and the XP ledger. */
@Repository
class StreakStore {

    record DayRow(LocalDate day, String currency, long allowanceMinor, long spentMinor, boolean closed,
            DayResult result) {
    }

    record State(int current, int best, int freezes) {
        static final State EMPTY = new State(0, 0, 0);
    }

    record XpRow(String key, int amount, String reason, LocalDate day, Instant createdAt) {
    }

    private final JdbcClient jdbc;

    StreakStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Optional<DayRow> day(UUID userId, LocalDate day) {
        return jdbc.sql("select * from streak_days where user_id = :u and day = :d")
                .param("u", userId).param("d", day)
                .query(StreakStore::dayRow).optional();
    }

    /** Creates the day with its allowance unless it already exists; the first allowance wins. */
    void createDay(UUID userId, LocalDate day, String currency, long allowanceMinor, Instant now) {
        jdbc.sql("""
                insert into streak_days (user_id, day, currency, allowance_minor, updated_at)
                values (:u, :d, :c, :a, :now) on conflict do nothing""")
                .param("u", userId).param("d", day).param("c", currency).param("a", allowanceMinor)
                .param("now", Timestamp.from(now))
                .update();
    }

    Optional<LocalDate> lastDayBefore(UUID userId, LocalDate day) {
        return jdbc.sql("select max(day) from streak_days where user_id = :u and day < :d")
                .param("u", userId).param("d", day)
                .query(LocalDate.class).optional();
    }

    List<LocalDate> openDaysBefore(UUID userId, LocalDate day) {
        return jdbc.sql("select day from streak_days where user_id = :u and day < :d and not closed order by day")
                .param("u", userId).param("d", day)
                .query(LocalDate.class).list();
    }

    void close(UUID userId, LocalDate day, long spentMinor, Instant now) {
        jdbc.sql("update streak_days set spent_minor = :s, closed = true, updated_at = :now "
                + "where user_id = :u and day = :d")
                .param("s", spentMinor).param("now", Timestamp.from(now)).param("u", userId).param("d", day)
                .update();
    }

    List<DayRow> closedDays(UUID userId) {
        return jdbc.sql("select * from streak_days where user_id = :u and closed order by day")
                .param("u", userId).query(StreakStore::dayRow).list();
    }

    List<DayRow> daysFrom(UUID userId, LocalDate from) {
        return jdbc.sql("select * from streak_days where user_id = :u and day >= :d order by day")
                .param("u", userId).param("d", from).query(StreakStore::dayRow).list();
    }

    void setResult(UUID userId, LocalDate day, DayResult result) {
        jdbc.sql("update streak_days set result = :r where user_id = :u and day = :d")
                .param("r", result.name()).param("u", userId).param("d", day)
                .update();
    }

    State state(UUID userId) {
        return jdbc.sql("select current_length, best_length, freezes from streak_state where user_id = :u")
                .param("u", userId)
                .query((rs, n) -> new State(rs.getInt(1), rs.getInt(2), rs.getInt(3)))
                .optional().orElse(State.EMPTY);
    }

    void saveState(UUID userId, State state, Instant now) {
        jdbc.sql("""
                insert into streak_state (user_id, current_length, best_length, freezes, updated_at)
                values (:u, :c, :b, :f, :now)
                on conflict (user_id) do update set current_length = :c, best_length = :b, freezes = :f,
                    updated_at = :now""")
                .param("u", userId).param("c", state.current()).param("b", state.best())
                .param("f", state.freezes()).param("now", Timestamp.from(now))
                .update();
    }

    /** Adds the award once; {@code true} if it is new. */
    boolean award(UUID userId, StreakRules.Award award, Instant now) {
        return jdbc.sql("""
                insert into xp_events (id, user_id, award_key, amount, reason, occurred_on, created_at)
                values (:id, :u, :k, :a, :r, :d, :now) on conflict do nothing""")
                .param("id", UUID.randomUUID()).param("u", userId).param("k", award.key())
                .param("a", award.amount()).param("r", award.reason()).param("d", award.day())
                .param("now", Timestamp.from(now))
                .update() == 1;
    }

    /** Removes streak awards (day and milestone XP) that a correction took away. */
    int removeStreakAwardsExcept(UUID userId, Collection<String> keep) {
        String keepClause = keep.isEmpty() ? "" : " and award_key not in (:keep)";
        var spec = jdbc.sql("delete from xp_events where user_id = :u "
                + "and (award_key like 'DAY:%' or award_key like 'STREAK:%')" + keepClause)
                .param("u", userId);
        if (!keep.isEmpty()) {
            spec = spec.param("keep", keep);
        }
        return spec.update();
    }

    long totalXp(UUID userId) {
        return jdbc.sql("select coalesce(sum(amount), 0) from xp_events where user_id = :u")
                .param("u", userId).query(Long.class).single();
    }

    List<XpRow> recentXp(UUID userId, int limit) {
        return jdbc.sql("select award_key, amount, reason, occurred_on, created_at from xp_events "
                + "where user_id = :u order by occurred_on desc, created_at desc limit :n")
                .param("u", userId).param("n", limit)
                .query((rs, n) -> new XpRow(rs.getString(1), rs.getInt(2), rs.getString(3),
                        rs.getObject(4, LocalDate.class), rs.getTimestamp(5).toInstant()))
                .list();
    }

    private static DayRow dayRow(java.sql.ResultSet rs, int n) throws java.sql.SQLException {
        String result = rs.getString("result");
        return new DayRow(rs.getObject("day", LocalDate.class), rs.getString("currency"),
                rs.getLong("allowance_minor"), rs.getLong("spent_minor"), rs.getBoolean("closed"),
                result == null ? null : DayResult.valueOf(result));
    }
}
