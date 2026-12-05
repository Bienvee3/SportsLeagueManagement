package com.league.sportsleague.domain.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import com.league.sportsleague.domain.model.Fixture;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Domain contract for Fixture persistence.
 * MatchEvent and ResultAudit are managed through Fixture aggregate (CascadeType.ALL).
 * Read queries for events and audits use custom JPQL on the implementation side.
 */
public interface FixtureRepository {
    Optional<Fixture> findById(UUID id);
    List<Fixture> findByRoundId(UUID roundId);

    /**
     * Returns all fixtures for a season (all statuses) with homeTeam, awayTeam and round
     * eagerly loaded via JOIN FETCH to prevent N+1 queries.
     * Used by the calendar view and dashboard.
     */
    List<Fixture> findAllBySeasonWithTeams(UUID seasonId);

    /**
     * Returns all FINISHED fixtures for a season with homeTeam and awayTeam
     * eagerly loaded via JOIN FETCH to prevent N+1 queries.
     */
    List<Fixture> findFinishedBySeasonWithTeams(UUID seasonId);

    /** One page of the FINISHED fixtures of a season, teams fetched by JOIN FETCH (a to-one fetch, safe with paging). */
    Page<Fixture> findFinishedBySeasonWithTeams(UUID seasonId, Pageable pageable);

    /**
     * Returns the SCHEDULED fixtures whose kick-off time is before {@code cutoff}, oldest first, with
     * homeTeam, awayTeam and round loaded by JOIN FETCH. Used to spot matches nobody started.
     */
    List<Fixture> findScheduledBefore(Instant cutoff);

    Fixture save(Fixture fixture);
}
