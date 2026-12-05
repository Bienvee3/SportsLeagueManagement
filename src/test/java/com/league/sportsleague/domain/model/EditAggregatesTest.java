package com.league.sportsleague.domain.model;

import com.league.sportsleague.domain.exception.BusinessRuleViolationException;
import com.league.sportsleague.domain.exception.DuplicateTeamException;
import com.league.sportsleague.domain.exception.InvalidStateTransitionException;
import com.league.sportsleague.domain.model.enums.RoundStatus;
import com.league.sportsleague.domain.model.enums.SeasonStatus;
import com.league.sportsleague.domain.valueobject.Score;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Editing the descriptive data of a season, a round and a match, and what each one refuses. */
class EditAggregatesTest {

    private static League league() {
        return new League("SuperSport HNL", "supersport-hnl", "FOOTBALL", "Croatia");
    }

    private static Team team(String code) {
        return new Team("Team " + code, code, "Stadium", "City", 2000);
    }

    @Nested
    @DisplayName("Season.edit")
    class SeasonEdit {

        @Test
        @DisplayName("changes name and years of an upcoming or active season")
        void editsNameAndYears() {
            Season season = new Season(league(), "2026/2027", 2026, 2027, SeasonStatus.UPCOMING);

            season.edit("2027/2028 Season", 2027, 2028);

            assertEquals("2027/2028 Season", season.getName());
            assertEquals(2027, season.getYearStart());
            assertEquals(2028, season.getYearEnd());
        }

        @Test
        @DisplayName("keeps the same rules as creation: a name is required and the years must be ordered")
        void keepsCreationRules() {
            Season season = new Season(league(), "2026/2027", 2026, 2027, SeasonStatus.UPCOMING);

            assertThrows(IllegalArgumentException.class, () -> season.edit(" ", 2026, 2027));
            assertThrows(IllegalArgumentException.class, () -> season.edit("X", 2028, 2027));
            assertEquals("2026/2027", season.getName(), "a rejected edit changes nothing");
        }

        @Test
        @DisplayName("a completed season is history and cannot be edited")
        void completedSeasonIsLocked() {
            Season season = new Season(league(), "2026/2027", 2026, 2027, SeasonStatus.UPCOMING);
            season.activate();
            season.complete();

            assertThrows(InvalidStateTransitionException.class, () -> season.edit("New", 2026, 2027));
        }
    }

    @Nested
    @DisplayName("Round.edit")
    class RoundEdit {

        private Round round() {
            Season season = new Season(league(), "2026/2027", 2026, 2027, SeasonStatus.UPCOMING);
            return new Round(season, 1, "Round 1", LocalDate.of(2026, 8, 1), null, RoundStatus.SCHEDULED);
        }

        @Test
        @DisplayName("changes the name and the dates; the number stays")
        void editsNameAndDates() {
            Round round = round();

            round.edit("Opening day", LocalDate.of(2026, 8, 2), LocalDate.of(2026, 8, 4));

            assertEquals("Opening day", round.getName());
            assertEquals(LocalDate.of(2026, 8, 2), round.getStartDate());
            assertEquals(LocalDate.of(2026, 8, 4), round.getEndDate());
            assertEquals(1, round.getRoundNumber());
        }

        @Test
        @DisplayName("a blank name and an end date before the start date are rejected, changing nothing")
        void rejectsBadValues() {
            Round round = round();

            assertThrows(IllegalArgumentException.class, () -> round.edit(" ", LocalDate.of(2026, 8, 2), null));
            assertThrows(IllegalArgumentException.class,
                    () -> round.edit("X", LocalDate.of(2026, 8, 5), LocalDate.of(2026, 8, 4)));
            assertEquals("Round 1", round.getName());
            assertEquals(LocalDate.of(2026, 8, 1), round.getStartDate());
        }
    }

    @Nested
    @DisplayName("Fixture.edit")
    class FixtureEdit {

        private Fixture scheduled(Team home, Team away) {
            Season season = new Season(league(), "2026/2027", 2026, 2027, SeasonStatus.UPCOMING);
            Round round = new Round(season, 1, "Round 1", LocalDate.now(), null, RoundStatus.SCHEDULED);
            return new Fixture(round, home, away, Instant.parse("2026-08-01T16:00:00Z"));
        }

        @Test
        @DisplayName("a scheduled match can change teams and kick-off")
        void editsTeamsAndTime() {
            Team a = team("AAA"), b = team("BBB"), c = team("CCC");
            Fixture fixture = scheduled(a, b);

            fixture.edit(c, a, Instant.parse("2026-08-02T18:00:00Z"));

            assertSame(c, fixture.getHomeTeam());
            assertSame(a, fixture.getAwayTeam());
            assertEquals(Instant.parse("2026-08-02T18:00:00Z"), fixture.getScheduledTime());
        }

        @Test
        @DisplayName("a team cannot play itself")
        void sameTeamRejected() {
            Team a = team("AAA"), b = team("BBB");
            Fixture fixture = scheduled(a, b);

            assertThrows(DuplicateTeamException.class, () -> fixture.edit(a, a, Instant.now()));
            assertSame(b, fixture.getAwayTeam(), "a rejected edit changes nothing");
        }

        @Test
        @DisplayName("only SCHEDULED matches can be edited: after kick-off or the final whistle the match is a record")
        void startedMatchIsLocked() {
            Team a = team("AAA"), b = team("BBB");
            Fixture live = scheduled(a, b);
            live.kickOff();
            Fixture done = scheduled(a, b);
            done.recordResult(new Score(1, 0));

            assertThrows(InvalidStateTransitionException.class, () -> live.edit(a, b, Instant.now()));
            assertThrows(InvalidStateTransitionException.class, () -> done.edit(a, b, Instant.now()));
        }

        @Test
        @DisplayName("once a lineup is filed the teams cannot change (422) but the kick-off still can")
        void teamChangeRefusedWhenLineupFiled() {
            Team a = team("AAA"), b = team("BBB"), c = team("CCC");
            java.util.List<Player> squad = new java.util.ArrayList<>();
            for (int n = 1; n <= 11; n++) {
                squad.add(a.addPlayer("Player " + n, n, "MF"));
            }
            Fixture fixture = scheduled(a, b);
            fixture.submitLineup(a, squad, java.util.List.of(), null);

            assertThrows(BusinessRuleViolationException.class, () -> fixture.edit(c, b, Instant.now()));
            assertEquals(a, fixture.getHomeTeam());

            Instant later = Instant.parse("2026-09-01T10:00:00Z");
            fixture.edit(a, b, later);
            assertEquals(later, fixture.getScheduledTime());
        }
    }
}
