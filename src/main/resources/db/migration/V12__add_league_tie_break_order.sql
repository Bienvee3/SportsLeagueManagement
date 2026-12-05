-- =============================================================================
-- Migration: V12__add_league_tie_break_order.sql
-- Description: The order in which a league separates teams that are level on points.
--              Comma-separated TieBreak names; the default is the order the table always used
--              (goal difference, goals for, head-to-head points, head-to-head goal difference),
--              so existing leagues keep their standings.
-- =============================================================================

ALTER TABLE leagues
    ADD COLUMN tie_break_order VARCHAR(200) NOT NULL
        DEFAULT 'GOAL_DIFFERENCE,GOALS_FOR,HEAD_TO_HEAD_POINTS,HEAD_TO_HEAD_GOAL_DIFFERENCE';
