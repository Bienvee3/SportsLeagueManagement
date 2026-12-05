package com.league.sportsleague.application.service;

import java.util.Set;
import org.springframework.data.domain.Pageable;
import com.league.sportsleague.application.dto.PageResponse;
import com.league.sportsleague.application.dto.PageQuery;
import com.league.sportsleague.domain.exception.BusinessRuleViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import com.league.sportsleague.application.dto.CreateSeasonRequest;
import com.league.sportsleague.application.dto.PlayerStatsResponse;
import com.league.sportsleague.application.dto.SeasonResponse;
import com.league.sportsleague.application.dto.TeamResponse;
import com.league.sportsleague.application.dto.RoundResponse;
import com.league.sportsleague.application.dto.StandingsResponse;
import com.league.sportsleague.domain.LineupRules;
import com.league.sportsleague.domain.PlayerStatsCalculator;
import com.league.sportsleague.domain.StandingsCalculator;
import com.league.sportsleague.domain.exception.EntityNotFoundException;
import com.league.sportsleague.domain.RoundRobinScheduler;
import com.league.sportsleague.domain.model.*;
import com.league.sportsleague.domain.model.enums.SeasonStatus;
import com.league.sportsleague.domain.model.enums.SeasonTeamStatus;
import com.league.sportsleague.domain.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class SeasonService {

    private final SeasonRepository seasonRepository;
    private final LeagueRepository leagueRepository;
    private final TeamRepository teamRepository;
    private final RoundRepository roundRepository;
    private final FixtureRepository fixtureRepository;

    public SeasonService(SeasonRepository seasonRepository,
                         LeagueRepository leagueRepository,
                         TeamRepository teamRepository,
                         RoundRepository roundRepository,
                         FixtureRepository fixtureRepository) {
        this.seasonRepository = seasonRepository;
        this.leagueRepository = leagueRepository;
        this.teamRepository = teamRepository;
        this.roundRepository = roundRepository;
        this.fixtureRepository = fixtureRepository;
    }

    // ── Commands ──────────────────────────────────────────────────────────────

    @PreAuthorize("hasRole('ADMIN')")
    public UUID createSeason(UUID leagueId, CreateSeasonRequest request) {
        League league = leagueRepository.findById(leagueId)
                .orElseThrow(() -> new EntityNotFoundException("League", leagueId));
        Season season = new Season(league, request.name(), request.yearStart(), request.yearEnd(), null);
        seasonRepository.save(season);
        return season.getId();
    }

    @PreAuthorize("hasRole('ADMIN')")
    public void activateSeason(UUID id) {
        Season season = requireSeason(id);
        season.activate();
        seasonRepository.save(season);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public void completeSeason(UUID id) {
        Season season = requireSeason(id);
        season.complete();
        seasonRepository.save(season);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public void deleteSeason(UUID id) {
        Season season = requireSeason(id);
        seasonRepository.delete(season);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public void registerTeam(UUID seasonId, UUID teamId, int initialSeed) {
        Season season = requireSeason(seasonId);
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new EntityNotFoundException("Team", teamId));
        String leagueSport = season.getLeague().getSportType();
        if (!team.getSportType().equalsIgnoreCase(leagueSport)) {
            throw new BusinessRuleViolationException(
                    "%s plays %s but this league is %s.".formatted(
                            team.getName(), team.getSportType(), leagueSport));
        }
        // If the team was previously withdrawn, reinstate its existing entry instead of
        // creating a new row (uk_season_teams_season_team prevents duplicate inserts).
        season.getSeasonTeams().stream()
                .filter(st -> st.getTeam().getId().equals(teamId)
                           && st.getStatus() == SeasonTeamStatus.WITHDRAWN)
                .findFirst()
                .ifPresentOrElse(
                        st -> st.reinstate(),
                        () -> season.addSeasonTeam(new SeasonTeam(season, team, initialSeed, SeasonTeamStatus.CONFIRMED))
                );
        seasonRepository.save(season);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public void withdrawTeam(UUID seasonId, UUID teamId) {
        Season season = requireSeason(seasonId);
        SeasonTeam seasonTeam = season.getSeasonTeams().stream()
                .filter(st -> st.getTeam().getId().equals(teamId))
                .findFirst()
                .orElseThrow(() -> new EntityNotFoundException("SeasonTeam", teamId));
        seasonTeam.withdraw();
        seasonRepository.save(season);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public void completeRound(UUID roundId) {
        Round round = roundRepository.findById(roundId)
                .orElseThrow(() -> new EntityNotFoundException("Round", roundId));
        round.completeRound();
        roundRepository.save(round);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public void generateSchedule(UUID seasonId, Instant firstMatchTime) {
        Season season = requireSeason(seasonId);
        if (!season.getRounds().isEmpty()) {
            season.clearRounds();
            seasonRepository.flush(); // force DELETEs before INSERTs to avoid uk_rounds_season_round_number violation
        }
        List<Team> confirmedTeams = season.getSeasonTeams().stream()
                .filter(st -> st.getStatus() == SeasonTeamStatus.CONFIRMED)
                .map(SeasonTeam::getTeam)
                .toList();
        if (confirmedTeams.size() < 2) {
            throw new IllegalStateException(
                "Cannot generate schedule: need at least 2 confirmed teams, found %d."
                    .formatted(confirmedTeams.size())
            );
        }
        RoundRobinScheduler.generateSchedule(season, confirmedTeams, firstMatchTime)
                .forEach(season::addRound);
        seasonRepository.save(season);
    }

    /** Adds the next numbered round (empty); numbering is automatic, matches are then added one by one. */
    @PreAuthorize("hasRole('ADMIN')")
    public UUID createRound(UUID seasonId, LocalDate startDate) {
        Season season = requireSeason(seasonId);
        requireOpen(season);
        int next = season.getRounds().stream().mapToInt(Round::getRoundNumber).max().orElse(0) + 1;
        Round round = new Round(season, next, "Round " + next, startDate, null, null);
        season.addRound(round);
        seasonRepository.save(season);
        return round.getId();
    }

    /** Edits name and years of the season (not allowed once it is COMPLETED). */
    @PreAuthorize("hasRole('ADMIN')")
    public void updateSeason(UUID id, CreateSeasonRequest request) {
        Season season = requireSeason(id);
        season.edit(request.name(), request.yearStart(), request.yearEnd());
        seasonRepository.save(season);
    }

    /** Edits name and dates of a round; the number stays, the season must not be completed. */
    @PreAuthorize("hasRole('ADMIN')")
    public void updateRound(UUID seasonId, UUID roundId, String name, LocalDate startDate, LocalDate endDate) {
        Season season = requireSeason(seasonId);
        requireOpen(season);
        requireRound(season, roundId).edit(name, startDate, endDate);
        seasonRepository.save(season);
    }

    /**
     * Changes the teams and the kick-off of a SCHEDULED match. The same checks as {@link #addFixture}: both teams
     * CONFIRMED in the season and neither already playing another match of the round (the match itself is ignored).
     */
    @PreAuthorize("hasRole('ADMIN')")
    public void updateFixture(UUID seasonId, UUID roundId, UUID fixtureId,
                              UUID homeTeamId, UUID awayTeamId, Instant scheduledTime) {
        Season season = requireSeason(seasonId);
        requireOpen(season);
        Round round = requireRound(season, roundId);
        Fixture fixture = round.getFixtures().stream()
                .filter(f -> f.getId().equals(fixtureId))
                .findFirst()
                .orElseThrow(() -> new EntityNotFoundException("Fixture", fixtureId));
        Team home = requireConfirmedTeam(season, homeTeamId);
        Team away = requireConfirmedTeam(season, awayTeamId);
        boolean busy = round.getFixtures().stream().filter(f -> f != fixture).anyMatch(f ->
                f.getHomeTeam().getId().equals(home.getId()) || f.getAwayTeam().getId().equals(home.getId())
                || f.getHomeTeam().getId().equals(away.getId()) || f.getAwayTeam().getId().equals(away.getId()));
        if (busy) {
            throw new BusinessRuleViolationException("A selected team already plays in " + round.getName() + ".");
        }
        fixture.edit(home, away, scheduledTime);
        seasonRepository.save(season);
    }

    /** Adds one match to a round; both teams must be CONFIRMED in the season and free in that round. */
    @PreAuthorize("hasRole('ADMIN')")
    public void addFixture(UUID seasonId, UUID roundId, UUID homeTeamId, UUID awayTeamId, Instant scheduledTime) {
        Season season = requireSeason(seasonId);
        requireOpen(season);
        Round round = season.getRounds().stream()
                .filter(r -> r.getId().equals(roundId))
                .findFirst()
                .orElseThrow(() -> new EntityNotFoundException("Round", roundId));
        Team home = requireConfirmedTeam(season, homeTeamId);
        Team away = requireConfirmedTeam(season, awayTeamId);
        boolean busy = round.getFixtures().stream().anyMatch(f ->
                f.getHomeTeam().getId().equals(home.getId()) || f.getAwayTeam().getId().equals(home.getId())
                || f.getHomeTeam().getId().equals(away.getId()) || f.getAwayTeam().getId().equals(away.getId()));
        if (busy) {
            throw new BusinessRuleViolationException("A selected team already plays in " + round.getName() + ".");
        }
        round.addFixture(new Fixture(round, home, away, scheduledTime));
        seasonRepository.save(season);
    }

    @Transactional(readOnly = true)
    public List<RoundResponse> findRounds(UUID seasonId) {
        return requireSeason(seasonId).getRounds().stream()
                .sorted(java.util.Comparator.comparingInt(Round::getRoundNumber))
                .map(RoundResponse::from)
                .toList();
    }

    /** Removes a match that has not been played; FINISHED matches carry results and cannot be deleted. */
    @PreAuthorize("hasRole('ADMIN')")
    public void deleteFixture(UUID seasonId, UUID roundId, UUID fixtureId) {
        Season season = requireSeason(seasonId);
        Round round = requireRound(season, roundId);
        Fixture fixture = round.getFixtures().stream()
                .filter(f -> f.getId().equals(fixtureId))
                .findFirst()
                .orElseThrow(() -> new EntityNotFoundException("Fixture", fixtureId));
        if (fixture.isFinished()) {
            throw new IllegalStateException("A finished match cannot be deleted; correct its result instead.");
        }
        round.removeFixture(fixture);
        seasonRepository.save(season);
    }

    /** Removes a round with its unplayed matches; refused if any match in it is FINISHED. */
    @PreAuthorize("hasRole('ADMIN')")
    public void deleteRound(UUID seasonId, UUID roundId) {
        Season season = requireSeason(seasonId);
        Round round = requireRound(season, roundId);
        if (round.getFixtures().stream().anyMatch(Fixture::isFinished)) {
            throw new IllegalStateException(
                    round.getName() + " has finished matches and cannot be deleted.");
        }
        int removedNumber = round.getRoundNumber();
        season.removeRound(round);
        seasonRepository.flush(); // DELETE first so the freed number can be reused
        // Close the gap: shift later rounds down one at a time (unique key season_id+round_number).
        season.getRounds().stream()
                .filter(r -> r.getRoundNumber() > removedNumber)
                .sorted(java.util.Comparator.comparingInt(Round::getRoundNumber))
                .forEach(r -> {
                    r.renumber(r.getRoundNumber() - 1);
                    seasonRepository.flush();
                });
        seasonRepository.save(season);
    }

    private Round requireRound(Season season, UUID roundId) {
        return season.getRounds().stream()
                .filter(r -> r.getId().equals(roundId))
                .findFirst()
                .orElseThrow(() -> new EntityNotFoundException("Round", roundId));
    }

    // ── Queries ───────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public SeasonResponse findById(UUID id) {
        return seasonRepository.findById(id)
                .map(SeasonResponse::from)
                .orElseThrow(() -> new EntityNotFoundException("Season", id));
    }

    private static final Set<String> SEASON_SORT_FIELDS = Set.of("name", "yearStart", "yearEnd", "status");

    /** One page of the seasons of a league; sort field whitelisted ({@link PageQuery}). */
    @Transactional(readOnly = true)
    public PageResponse<SeasonResponse> findPageByLeague(UUID leagueId, Integer page, Integer size, String sort) {
        Pageable pageable = PageQuery.of(page, size, sort, SEASON_SORT_FIELDS, "yearStart");
        return PageResponse.of(seasonRepository.findByLeagueId(leagueId, pageable), SeasonResponse::from);
    }

    @Transactional(readOnly = true)
    public List<SeasonResponse> findByLeague(UUID leagueId) {
        return seasonRepository.findByLeagueId(leagueId).stream()
                .map(SeasonResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public StandingsResponse getStandings(UUID seasonId) {
        Season season = requireSeason(seasonId);
        var fixtures = fixtureRepository.findFinishedBySeasonWithTeams(seasonId);
        var order    = season.getLeague().getTieBreakOrder();
        var entries  = StandingsCalculator.calculate(fixtures, order);
        return new StandingsResponse(season.getId(), season.getName(), Instant.now(), entries,
                order.stream().map(Enum::name).toList());
    }

    /** Goals, assists, cards, appearances and minutes per player over the finished matches of the season. */
    @Transactional(readOnly = true)
    public PlayerStatsResponse getPlayerStats(UUID seasonId) {
        Season season = requireSeason(seasonId);
        var fixtures = fixtureRepository.findFinishedBySeasonWithTeams(seasonId);
        boolean minutesTracked = LineupRules.forSport(season.getLeague().getSportType()).regulationMinutes() > 0;
        return PlayerStatsResponse.of(season.getId(), season.getName(), Instant.now(), minutesTracked,
                PlayerStatsCalculator.calculate(fixtures));
    }

    @Transactional(readOnly = true)
    public List<TeamResponse> findRegisteredTeams(UUID seasonId) {
        return requireSeason(seasonId).getSeasonTeams().stream()
                .filter(st -> st.getStatus() == SeasonTeamStatus.CONFIRMED)
                .map(st -> TeamResponse.from(st.getTeam()))
                .toList();
    }

    @Transactional(readOnly = true)
    public java.util.Set<UUID> findAllSeasonTeamIds(UUID seasonId) {
        // Exclude CONFIRMED and DISQUALIFIED — WITHDRAWN teams appear in the dropdown
        // so the admin can re-register (reinstate) them.
        return requireSeason(seasonId).getSeasonTeams().stream()
                .filter(st -> st.getStatus() != SeasonTeamStatus.WITHDRAWN)
                .map(st -> st.getTeam().getId())
                .collect(java.util.stream.Collectors.toSet());
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private Season requireSeason(UUID id) {
        return seasonRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Season", id));
    }

    private void requireOpen(Season season) {
        if (season.getStatus() == SeasonStatus.COMPLETED) {
            throw new IllegalStateException("The season is completed; rounds and matches can no longer be added or changed.");
        }
    }

    private Team requireConfirmedTeam(Season season, UUID teamId) {
        return season.getSeasonTeams().stream()
                .filter(st -> st.getStatus() == SeasonTeamStatus.CONFIRMED)
                .map(SeasonTeam::getTeam)
                .filter(t -> t.getId().equals(teamId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Team is not a confirmed participant of this season."));
    }
}
