package com.league.sportsleague.domain.model.enums;

import java.util.List;

/**
 * A criterion that separates teams level on points. A league chooses an ordered list of them; the table applies
 * them in that order, after points, which always come first.
 */
public enum TieBreak {
    /** Goals scored minus goals conceded over the whole season. */
    GOAL_DIFFERENCE,
    /** Goals scored over the whole season. */
    GOALS_FOR,
    /** Number of matches won over the whole season. */
    WINS,
    /** Points in the matches between the two teams being compared. */
    HEAD_TO_HEAD_POINTS,
    /** Goal difference in the matches between the two teams being compared. */
    HEAD_TO_HEAD_GOAL_DIFFERENCE;

    /** The order used until a league configures its own. */
    public static final List<TieBreak> DEFAULT_ORDER =
            List.of(GOAL_DIFFERENCE, GOALS_FOR, HEAD_TO_HEAD_POINTS, HEAD_TO_HEAD_GOAL_DIFFERENCE);
}
