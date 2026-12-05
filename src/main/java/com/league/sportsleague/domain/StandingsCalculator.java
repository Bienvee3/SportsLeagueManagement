package com.league.sportsleague.domain;

import com.league.sportsleague.domain.model.Fixture;
import com.league.sportsleague.domain.model.enums.FixtureStatus;
import com.league.sportsleague.domain.model.enums.TieBreak;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Pure domain service: computes the standings table from a list of fixtures.
 * No Spring beans, no JPA — fully stateless and unit-testable.
 *
 * <p>Order: total points first (W=3, D=1, L=0), always; then the {@link TieBreak} criteria in the order the
 * league configured ({@link TieBreak#DEFAULT_ORDER} when none is given). The table is derived from the fixtures on
 * every call, so a result corrected weeks later is simply recomputed with the same order.
 */
public final class StandingsCalculator {

    private StandingsCalculator() {}

    /**
     * Calculates the standings from the given fixture list.
     * Only {@link FixtureStatus#FINISHED} fixtures contribute to statistics.
     * All teams present in any fixture (regardless of status) appear in the result.
     *
     * @param fixtures all fixtures for the season (may include non-finished ones)
     * @return sorted standings list, index 0 = first place
     */
    public static List<StandingsEntry> calculate(List<Fixture> fixtures) {
        return calculate(fixtures, TieBreak.DEFAULT_ORDER);
    }

    /**
     * Same as {@link #calculate(List)} with an explicit tie-break order (applied after points, in list order).
     */
    public static List<StandingsEntry> calculate(List<Fixture> fixtures, List<TieBreak> tieBreaks) {
        if (fixtures.isEmpty()) {
            return List.of();
        }

        // Build initial blank entries for every team encountered
        Map<UUID, StandingsEntry> table = new HashMap<>();

        for (Fixture f : fixtures) {
            UUID homeId = f.getHomeTeam().getId();
            UUID awayId = f.getAwayTeam().getId();
            String homeName = f.getHomeTeam().getName();
            String awayName = f.getAwayTeam().getName();

            table.putIfAbsent(homeId, StandingsEntry.blank(homeId, homeName));
            table.putIfAbsent(awayId, StandingsEntry.blank(awayId, awayName));

            if (f.getStatus() != FixtureStatus.FINISHED) {
                continue;
            }

            int hg = f.getHomeScore();
            int ag = f.getAwayScore();

            if (hg > ag) {
                table.put(homeId, table.get(homeId).withHomeWin(hg, ag));
                table.put(awayId, table.get(awayId).withAwayLoss(ag, hg));
            } else if (hg < ag) {
                table.put(homeId, table.get(homeId).withHomeLoss(hg, ag));
                table.put(awayId, table.get(awayId).withAwayWin(ag, hg));
            } else {
                table.put(homeId, table.get(homeId).withHomeDraw(hg, ag));
                table.put(awayId, table.get(awayId).withAwayDraw(ag, hg));
            }
        }

        List<StandingsEntry> sorted = new ArrayList<>(table.values());
        sorted.sort(standingsComparator(fixtures, tieBreaks));
        return List.copyOf(sorted);
    }

    // ── Comparator ────────────────────────────────────────────────────────────

    private static Comparator<StandingsEntry> standingsComparator(List<Fixture> allFixtures, List<TieBreak> tieBreaks) {
        Comparator<StandingsEntry> comparator = Comparator.comparingInt(e -> -e.points());
        for (TieBreak tieBreak : tieBreaks) {
            comparator = comparator.thenComparing(comparatorFor(tieBreak, allFixtures));
        }
        return comparator;
    }

    private static Comparator<StandingsEntry> comparatorFor(TieBreak tieBreak, List<Fixture> allFixtures) {
        return switch (tieBreak) {
            case GOAL_DIFFERENCE -> Comparator.comparingInt(e -> -e.goalDifference());
            case GOALS_FOR -> Comparator.comparingInt(e -> -e.goalsFor());
            case WINS -> Comparator.comparingInt(e -> -e.wins());
            case HEAD_TO_HEAD_POINTS -> (a, b) -> compareHeadToHead(a, b, allFixtures, true);
            case HEAD_TO_HEAD_GOAL_DIFFERENCE -> (a, b) -> compareHeadToHead(a, b, allFixtures, false);
        };
    }

    /**
     * Head-to-head comparison between two teams.
     *
     * @param byPoints {@code true} → compare H2H points; {@code false} → compare H2H goal difference
     */
    private static int compareHeadToHead(StandingsEntry a, StandingsEntry b,
                                         List<Fixture> fixtures, boolean byPoints) {
        int aPoints = 0, aGD = 0;
        int bPoints = 0, bGD = 0;

        for (Fixture f : fixtures) {
            if (f.getStatus() != FixtureStatus.FINISHED) continue;

            UUID homeId = f.getHomeTeam().getId();
            UUID awayId = f.getAwayTeam().getId();

            boolean isH2H = (homeId.equals(a.teamId()) && awayId.equals(b.teamId()))
                         || (homeId.equals(b.teamId()) && awayId.equals(a.teamId()));
            if (!isH2H) continue;

            int hg = f.getHomeScore();
            int ag = f.getAwayScore();

            if (homeId.equals(a.teamId())) {
                // a is home
                int diff = hg - ag;
                aGD += diff;
                bGD -= diff;
                if (hg > ag) aPoints += 3;
                else if (hg == ag) { aPoints += 1; bPoints += 1; }
                else bPoints += 3;
            } else {
                // b is home
                int diff = hg - ag;
                bGD += diff;
                aGD -= diff;
                if (hg > ag) bPoints += 3;
                else if (hg == ag) { aPoints += 1; bPoints += 1; }
                else aPoints += 3;
            }
        }

        if (byPoints) {
            return Integer.compare(bPoints, aPoints); // higher points first
        } else {
            return Integer.compare(bGD, aGD); // higher GD first
        }
    }
}
