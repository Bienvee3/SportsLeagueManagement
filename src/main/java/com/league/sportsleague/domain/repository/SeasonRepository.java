package com.league.sportsleague.domain.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import com.league.sportsleague.domain.model.Season;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Domain contract for Season persistence.
 * SeasonTeam is managed through Season aggregate (CascadeType.ALL).
 */
public interface SeasonRepository {
    Optional<Season> findById(UUID id);
    List<Season> findByLeagueId(UUID leagueId);
    Page<Season> findByLeagueId(UUID leagueId, Pageable pageable);
    void delete(Season season);
    Season save(Season season);
    /** Flush pending changes immediately — ensures orphan DELETEs precede new INSERTs on schedule regeneration. */
    void flush();
}
