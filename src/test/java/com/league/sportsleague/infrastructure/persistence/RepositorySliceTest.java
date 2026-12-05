package com.league.sportsleague.infrastructure.persistence;

import com.league.sportsleague.domain.model.*;
import com.league.sportsleague.domain.model.enums.*;
import com.league.sportsleague.domain.repository.*;
import com.league.sportsleague.domain.valueobject.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Spring Data JPA slice tests for all repository contracts.
 * Uses H2 in PostgreSQL compatibility mode (test profile).
 * Flyway V1+V2 migrations run before tests → seed data is available.
 */
@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:sports_league_testdb;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password="
})
class RepositorySliceTest {

    // Known UUIDs from V2__seed_initial_data.sql
    private static final UUID LEAGUE_ID  = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID SEASON_ID  = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID ROUND_ID   = UUID.fromString("55555555-5555-5555-5555-555555555501");
    private static final UUID FIXTURE1_ID = UUID.fromString("66666666-6666-6666-6666-666666666601");
    private static final UUID FIXTURE2_ID = UUID.fromString("66666666-6666-6666-6666-666666666602");
    private static final UUID DINAMO_ID  = UUID.fromString("22222222-2222-2222-2222-222222222201");
    private static final UUID HAJDUK_ID  = UUID.fromString("22222222-2222-2222-2222-222222222202");

    @Autowired LeagueRepository leagueRepository;
    @Autowired TeamRepository teamRepository;
    @Autowired SeasonRepository seasonRepository;
    @Autowired RoundRepository roundRepository;
    @Autowired FixtureRepository fixtureRepository;

    @Autowired TestEntityManager em;

    // ── LeagueRepository ────────────────────────────────────────────────────

    @Nested
    @DisplayName("LeagueRepository")
    class LeagueRepoTests {

        @Test
        @DisplayName("findById returns seeded SuperSport HNL league")
        void findByIdReturnsSeedLeague() {
            Optional<League> result = leagueRepository.findById(LEAGUE_ID);
            assertTrue(result.isPresent());
            assertEquals("SuperSport HNL", result.get().getName());
            assertEquals("supersport-hnl", result.get().getSlug().value());
        }

        @Test
        @DisplayName("findBySlug with Slug VO returns correct league")
        void findBySlugReturnsLeague() {
            Optional<League> result = leagueRepository.findBySlug(new Slug("supersport-hnl"));
            assertTrue(result.isPresent());
            assertEquals(LEAGUE_ID, result.get().getId());
        }

        @Test
        @DisplayName("findBySlug with unknown slug returns empty")
        void findBySlugUnknownReturnsEmpty() {
            Optional<League> result = leagueRepository.findBySlug(new Slug("unknown-league"));
            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("the seeded league has the default tie-break order and a configured order survives a reload (V12)")
        void tieBreakOrderIsPersisted() {
            var seeded = leagueRepository.findById(LEAGUE_ID).orElseThrow();
            assertEquals(com.league.sportsleague.domain.model.enums.TieBreak.DEFAULT_ORDER, seeded.getTieBreakOrder());

            seeded.configureTieBreaks(List.of(com.league.sportsleague.domain.model.enums.TieBreak.WINS,
                    com.league.sportsleague.domain.model.enums.TieBreak.GOALS_FOR));
            leagueRepository.save(seeded);
            em.flush();
            em.clear();

            assertEquals(List.of(com.league.sportsleague.domain.model.enums.TieBreak.WINS,
                            com.league.sportsleague.domain.model.enums.TieBreak.GOALS_FOR),
                    leagueRepository.findById(LEAGUE_ID).orElseThrow().getTieBreakOrder());
        }

        @Test
        @DisplayName("findAll returns at least the seeded league")
        void findAllContainsSeedLeague() {
            List<League> all = leagueRepository.findAll();
            assertFalse(all.isEmpty());
            assertTrue(all.stream().anyMatch(l -> l.getId().equals(LEAGUE_ID)));
        }

        @Test
        @DisplayName("save persists a new league and findById retrieves it")
        void saveAndFindById() {
            League newLeague = new League("Prva HNL Test", "prva-hnl-test", "FOOTBALL", "Croatia");
            League saved = leagueRepository.save(newLeague);

            em.flush();
            em.clear();

            Optional<League> found = leagueRepository.findById(saved.getId());
            assertTrue(found.isPresent());
            assertEquals("prva-hnl-test", found.get().getSlug().value());
        }

        @Test
        @DisplayName("Slug converter round-trip: save Slug → load → Slug.value() matches")
        void slugConverterRoundTrip() {
            League league = new League("Test Liga", "test-liga-2026", "FOOTBALL", "Croatia");
            leagueRepository.save(league);
            em.flush();
            em.clear();

            Optional<League> found = leagueRepository.findBySlug(new Slug("test-liga-2026"));
            assertTrue(found.isPresent());
            assertEquals("test-liga-2026", found.get().getSlug().value());
            assertInstanceOf(Slug.class, found.get().getSlug());
        }
    }

    // ── TeamRepository ───────────────────────────────────────────────────────

    @Nested
    @DisplayName("TeamRepository")
    class TeamRepoTests {

        @Test
        @DisplayName("findById returns seeded Dinamo Zagreb")
        void findByIdReturnsSeedTeam() {
            Optional<Team> result = teamRepository.findById(DINAMO_ID);
            assertTrue(result.isPresent());
            assertEquals("GNK Dinamo Zagreb", result.get().getName());
        }

        @Test
        @DisplayName("findByShortCode with TeamCode VO returns correct team")
        void findByShortCodeReturnsTeam() {
            Optional<Team> result = teamRepository.findByShortCode(new TeamCode("DIN"));
            assertTrue(result.isPresent());
            assertEquals(DINAMO_ID, result.get().getId());
            assertEquals("DIN", result.get().getShortCode().value());
        }

        @Test
        @DisplayName("findByShortCode with unknown code returns empty")
        void findByShortCodeUnknownReturnsEmpty() {
            Optional<Team> result = teamRepository.findByShortCode(new TeamCode("ZZZ"));
            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("findAll returns the 4 seeded teams")
        void findAllReturnsFourTeams() {
            List<Team> teams = teamRepository.findAll();
            assertTrue(teams.size() >= 4);
        }

        @Test
        @DisplayName("TeamCode converter round-trip: save → load → getShortCode() is TeamCode")
        void teamCodeConverterRoundTrip() {
            Team team = new Team("NK Test", "TST", "Test Stadium", "Test City", 2000);
            teamRepository.save(team);
            em.flush();
            em.clear();

            Optional<Team> found = teamRepository.findByShortCode(new TeamCode("TST"));
            assertTrue(found.isPresent());
            assertInstanceOf(TeamCode.class, found.get().getShortCode());
            assertEquals("TST", found.get().getShortCode().value());
        }

        @Test
        @DisplayName("squad round-trip: players are saved with the team and reloaded with all fields")
        void squadRoundTrip() {
            Team team = new Team("NK Squad", "SQD", "Test Stadium", "Test City", 2000);
            team.addPlayer("First Keeper", 1, "Goalkeeper");
            Player removed = team.addPlayer("Old Striker", 9, null);
            team.removePlayer(removed);
            teamRepository.save(team);
            em.flush();
            em.clear();

            Team found = teamRepository.findById(team.getId()).orElseThrow();
            assertEquals(2, found.getPlayers().size());
            assertEquals(1, found.getActivePlayers().size());
            Player keeper = found.getActivePlayers().get(0);
            assertEquals("First Keeper", keeper.getName());
            assertEquals(1, keeper.getShirtNumber());
            assertEquals("Goalkeeper", keeper.getPlayingPosition());
            assertNotNull(keeper.getCreatedAt());
            Player reloadedRemoved = found.findPlayer(removed.getId()).orElseThrow();
            assertFalse(reloadedRemoved.isActive());
            assertNull(reloadedRemoved.getPlayingPosition());
        }

        @Test
        @DisplayName("V10 seeds an 18-player squad for each seeded team (2 GK, 6 DF, 5 MF, 5 FW)")
        void seededSquads() {
            for (UUID teamId : List.of(DINAMO_ID, HAJDUK_ID,
                    UUID.fromString("22222222-2222-2222-2222-222222222203"),
                    UUID.fromString("22222222-2222-2222-2222-222222222204"))) {
                Team team = teamRepository.findById(teamId).orElseThrow();
                List<Player> squad = team.getActivePlayers();
                assertEquals(18, squad.size(), team.getName());
                assertEquals(2, squad.stream().filter(p -> "Goalkeeper".equals(p.getPlayingPosition())).count(), team.getName());
                assertEquals(18, squad.stream().map(Player::getShirtNumber).distinct().count(), team.getName());
            }
            assertTrue(teamRepository.findById(DINAMO_ID).orElseThrow().getActivePlayers().stream()
                    .anyMatch(p -> p.getName().equals("Bruno Petkovic") && p.getShirtNumber() == 9));
        }
    }

    // ── SeasonRepository ─────────────────────────────────────────────────────

    @Nested
    @DisplayName("SeasonRepository")
    class SeasonRepoTests {

        @Test
        @DisplayName("findById returns seeded 2026/2027 season")
        void findByIdReturnsSeedSeason() {
            Optional<Season> result = seasonRepository.findById(SEASON_ID);
            assertTrue(result.isPresent());
            assertEquals("2026/2027 Season", result.get().getName());
            assertEquals(SeasonStatus.ACTIVE, result.get().getStatus());
        }

        @Test
        @DisplayName("findByLeagueId returns seasons for the HNL league")
        void findByLeagueIdReturnsSeason() {
            List<Season> seasons = seasonRepository.findByLeagueId(LEAGUE_ID);
            assertFalse(seasons.isEmpty());
            assertEquals(SEASON_ID, seasons.get(0).getId());
        }

        @Test
        @DisplayName("findByLeagueId for unknown league returns empty list")
        void findByLeagueIdUnknownReturnsEmpty() {
            List<Season> seasons = seasonRepository.findByLeagueId(UUID.randomUUID());
            assertTrue(seasons.isEmpty());
        }
    }

    // ── RoundRepository ──────────────────────────────────────────────────────

    @Nested
    @DisplayName("RoundRepository")
    class RoundRepoTests {

        @Test
        @DisplayName("findById returns seeded Round 1")
        void findByIdReturnsSeedRound() {
            Optional<Round> result = roundRepository.findById(ROUND_ID);
            assertTrue(result.isPresent());
            assertEquals(1, result.get().getRoundNumber());
            assertEquals("Round 1", result.get().getName());
        }

        @Test
        @DisplayName("findBySeasonIdOrderByRoundNumber returns rounds in order")
        void findBySeasonIdOrderByRoundNumber() {
            List<Round> rounds = roundRepository.findBySeasonIdOrderByRoundNumber(SEASON_ID);
            assertFalse(rounds.isEmpty());
            assertEquals(ROUND_ID, rounds.get(0).getId());
            assertEquals(1, rounds.get(0).getRoundNumber());
        }

        @Test
        @DisplayName("findBySeasonIdOrderByRoundNumber for unknown season returns empty")
        void findBySeasonIdUnknownReturnsEmpty() {
            List<Round> rounds = roundRepository.findBySeasonIdOrderByRoundNumber(UUID.randomUUID());
            assertTrue(rounds.isEmpty());
        }

        @Test
        @DisplayName("findOpenRoundsOfActiveSeasons returns unfinished rounds of ACTIVE seasons with their fixtures loaded")
        void findOpenRoundsOfActiveSeasonsFiltersAndFetches() {
            League l = new League("HNL 4", "hnl-4", "FOOTBALL", "Croatia");
            leagueRepository.save(l);
            Season active = new Season(l, "Active", 2026, 2027, SeasonStatus.ACTIVE);
            Season upcoming = new Season(l, "Upcoming", 2027, 2028, SeasonStatus.UPCOMING);
            seasonRepository.save(active);
            seasonRepository.save(upcoming);
            Team a = new Team("C FC", "CCF", "Stadium", "City", 2000);
            Team b = new Team("D FC", "DDF", "Stadium", "City", 2000);
            teamRepository.save(a);
            teamRepository.save(b);

            Round open = new Round(active, 1, "Open", null, null, RoundStatus.SCHEDULED);
            Round inProgress = new Round(active, 2, "Running", null, null, RoundStatus.IN_PROGRESS);
            Round done = new Round(active, 3, "Done", null, null, RoundStatus.COMPLETED);
            Round inUpcomingSeason = new Round(upcoming, 1, "Later", null, null, RoundStatus.SCHEDULED);
            for (Round r : List.of(open, inProgress, done, inUpcomingSeason)) {
                roundRepository.save(r);
                r.addFixture(new Fixture(r, a, b, Instant.now()));
                fixtureRepository.save(r.getFixtures().get(0));
            }
            em.flush();
            em.clear();

            List<Round> result = roundRepository.findOpenRoundsOfActiveSeasons();

            List<UUID> ids = result.stream().map(Round::getId).toList();
            assertTrue(ids.contains(open.getId()));
            assertTrue(ids.contains(inProgress.getId()));
            assertFalse(ids.contains(done.getId()), "COMPLETED rounds are not open");
            assertFalse(ids.contains(inUpcomingSeason.getId()), "rounds of a season that is not ACTIVE are ignored");
            Round loaded = result.stream().filter(r -> r.getId().equals(open.getId())).findFirst().orElseThrow();
            assertTrue(org.hibernate.Hibernate.isInitialized(loaded.getFixtures()), "fixtures must come from the JOIN FETCH");
            assertEquals(1, loaded.getFixtures().size());
        }
    }

    // ── FixtureRepository ────────────────────────────────────────────────────

    @Nested
    @DisplayName("FixtureRepository")
    class FixtureRepoTests {

        @Test
        @DisplayName("findById returns seeded Dinamo vs Hajduk fixture")
        void findByIdReturnsSeedFixture() {
            Optional<Fixture> result = fixtureRepository.findById(FIXTURE1_ID);
            assertTrue(result.isPresent());
            assertEquals(FixtureStatus.FINISHED, result.get().getStatus());
            assertEquals(2, result.get().getHomeScore());
            assertEquals(1, result.get().getAwayScore());
        }

        @Test
        @DisplayName("findByRoundId returns the 2 fixtures in Round 1")
        void findByRoundIdReturnsTwoFixtures() {
            List<Fixture> fixtures = fixtureRepository.findByRoundId(ROUND_ID);
            assertEquals(2, fixtures.size());
            assertTrue(fixtures.stream().anyMatch(f -> f.getId().equals(FIXTURE1_ID)));
            assertTrue(fixtures.stream().anyMatch(f -> f.getId().equals(FIXTURE2_ID)));
        }

        @Test
        @DisplayName("lineup and player-linked event round-trip on a fresh fixture")
        void lineupAndPlayerEventRoundTrip() {
            League l = new League("HNL 2", "hnl-2", "FOOTBALL", "Croatia");
            leagueRepository.save(l);
            Season s = new Season(l, "26/27", 2026, 2027, SeasonStatus.ACTIVE);
            seasonRepository.save(s);
            Round r = new Round(s, 1, "R1", LocalDate.now(), LocalDate.now().plusDays(2), RoundStatus.SCHEDULED);
            roundRepository.save(r);

            Team homeTeam = new Team("Home FC", "HFC", "Stadium", "City", 2000);
            Team awayTeam = new Team("Away FC", "AFC", "Stadium", "City", 2000);
            List<Player> starters = new java.util.ArrayList<>();
            for (int i = 1; i <= 11; i++) {
                starters.add(homeTeam.addPlayer("H" + i, i, i == 1 ? "GK" : "Player"));
            }
            Player sub = homeTeam.addPlayer("Sub 12", 12, "Mid");
            teamRepository.save(homeTeam);
            teamRepository.save(awayTeam);

            Fixture f = new Fixture(r, homeTeam, awayTeam, Instant.now());
            f.submitLineup(homeTeam, starters, List.of(sub), starters.get(0));
            f.kickOff();
            f.addMatchEvent(new MatchEvent(f, homeTeam, MatchEventType.GOAL, 10, starters.get(9), starters.get(8), "Left strike"));
            fixtureRepository.save(f);
            em.flush();
            em.clear();

            Fixture loaded = fixtureRepository.findById(f.getId()).orElseThrow();
            assertEquals(12, loaded.getLineupEntries().size());
            assertEquals(11, loaded.getLineup(loaded.getHomeTeam()).stream().filter(LineupEntry::isStarter).count());
            LineupEntry captain = loaded.getLineup(loaded.getHomeTeam()).stream().filter(LineupEntry::isCaptain).findFirst().orElseThrow();
            assertEquals("H1", captain.getPlayer().getName());
            assertEquals(1, loaded.getEvents().size());
            MatchEvent ev = loaded.getEvents().get(0);
            assertNotNull(ev.getPlayer());
            assertEquals("H10", ev.getPlayer().getName());
            assertEquals("H9", ev.getRelatedPlayer().getName());

            // Now test diff resubmission without flushing conflict: recreate a scheduled fixture to resubmit
            Fixture f2 = new Fixture(r, homeTeam, awayTeam, Instant.now().plusSeconds(3600));
            f2.submitLineup(homeTeam, starters, List.of(sub), starters.get(0));
            fixtureRepository.save(f2);
            em.flush();

            // Resubmit keeping 10 starters, moving sub into starting XI, dropping H11, adding new sub H13
            Player newSub = homeTeam.addPlayer("Sub 13", 13, "Def");
            teamRepository.save(homeTeam);
            List<Player> revisedStarters = new java.util.ArrayList<>(starters.subList(0, 10));
            revisedStarters.add(sub);
            f2.submitLineup(homeTeam, revisedStarters, List.of(newSub), starters.get(0));
            fixtureRepository.save(f2);
            em.flush(); // fails on uk_lineup_entries_fixture_player if a kept player were deleted and re-inserted
            em.clear();

            Fixture reloaded2 = fixtureRepository.findById(f2.getId()).orElseThrow();
            assertEquals(11, reloaded2.getLineup(reloaded2.getHomeTeam()).stream().filter(LineupEntry::isStarter).count());
        }

        @Test
        @DisplayName("the paged finished-fixtures query counts all rows, pages them and sorts by the requested field")
        @Transactional(propagation = Propagation.NOT_SUPPORTED)
        void finishedFixturesArePagedAndSorted() {
            org.springframework.data.domain.Page<Fixture> first = fixtureRepository.findFinishedBySeasonWithTeams(SEASON_ID,
                    org.springframework.data.domain.PageRequest.of(0, 1,
                            org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "scheduledTime")));
            org.springframework.data.domain.Page<Fixture> second = fixtureRepository.findFinishedBySeasonWithTeams(SEASON_ID,
                    org.springframework.data.domain.PageRequest.of(1, 1,
                            org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "scheduledTime")));

            assertEquals(2, first.getTotalElements());
            assertEquals(2, first.getTotalPages());
            assertEquals(1, first.getContent().size());
            assertEquals(1, second.getContent().size());
            assertNotEquals(first.getContent().get(0).getId(), second.getContent().get(0).getId());
            assertFalse(first.getContent().get(0).getScheduledTime().isBefore(second.getContent().get(0).getScheduledTime()),
                    "descending by scheduledTime: the first page holds the later match");
            assertNotNull(first.getContent().get(0).getHomeTeam().getName(), "teams are fetched by the query");
        }

        @Test
        @DisplayName("findFinishedBySeasonWithTeams returns 2 FINISHED fixtures with teams loaded")
        @Transactional(propagation = Propagation.NOT_SUPPORTED)
        void findFinishedBySeasonWithTeamsLoadsTeamsEagerly() {
            List<Fixture> fixtures = fixtureRepository.findFinishedBySeasonWithTeams(SEASON_ID);

            assertEquals(2, fixtures.size());
            // Access team properties OUTSIDE a transaction to prove JOIN FETCH worked
            // (no LazyInitializationException expected)
            for (Fixture f : fixtures) {
                assertNotNull(f.getHomeTeam().getName(),
                    "homeTeam must be eagerly loaded via JOIN FETCH");
                assertNotNull(f.getAwayTeam().getName(),
                    "awayTeam must be eagerly loaded via JOIN FETCH");
                assertEquals(FixtureStatus.FINISHED, f.getStatus());
            }
        }

        @Test
        @DisplayName("findByRoundId for unknown round returns empty")
        void findByRoundIdUnknownReturnsEmpty() {
            List<Fixture> fixtures = fixtureRepository.findByRoundId(UUID.randomUUID());
            assertTrue(fixtures.isEmpty());
        }

        @Test
        @DisplayName("findScheduledBefore returns only SCHEDULED matches kicking off before the cutoff, teams and round loaded")
        void findScheduledBeforeReturnsOnlyOldScheduledMatches() {
            League l = new League("HNL 3", "hnl-3", "FOOTBALL", "Croatia");
            leagueRepository.save(l);
            Season s = new Season(l, "26/27", 2026, 2027, SeasonStatus.ACTIVE);
            seasonRepository.save(s);
            Round r = new Round(s, 1, "R1", LocalDate.now(), LocalDate.now().plusDays(2), RoundStatus.SCHEDULED);
            roundRepository.save(r);
            Team a = new Team("A FC", "AAF", "Stadium", "City", 2000);
            Team b = new Team("B FC", "BBF", "Stadium", "City", 2000);
            teamRepository.save(a);
            teamRepository.save(b);

            Instant now = Instant.parse("2026-11-14T12:00:00Z");
            Fixture late = new Fixture(r, a, b, now.minusSeconds(4 * 3600));
            Fixture upcoming = new Fixture(r, b, a, now.plusSeconds(3600));
            Fixture playedLongAgo = new Fixture(r, a, b, now.minusSeconds(48 * 3600));
            playedLongAgo.recordResult(new Score(1, 0));
            fixtureRepository.save(late);
            fixtureRepository.save(upcoming);
            fixtureRepository.save(playedLongAgo);
            em.flush();
            em.clear();

            List<Fixture> result = fixtureRepository.findScheduledBefore(now.minusSeconds(3600));

            assertEquals(List.of(late.getId()), result.stream().map(Fixture::getId).toList());
            Fixture loaded = result.get(0);
            assertTrue(org.hibernate.Hibernate.isInitialized(loaded.getHomeTeam()), "homeTeam must come from the JOIN FETCH");
            assertTrue(org.hibernate.Hibernate.isInitialized(loaded.getRound()), "round must come from the JOIN FETCH");
        }
    }
}
