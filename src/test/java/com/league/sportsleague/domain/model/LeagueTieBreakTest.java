package com.league.sportsleague.domain.model;

import com.league.sportsleague.domain.model.enums.TieBreak;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LeagueTieBreakTest {

    private static League league() {
        return new League("SuperSport HNL", "supersport-hnl", "FOOTBALL", "Croatia");
    }

    @Test
    @DisplayName("a new league uses the default order")
    void startsWithTheDefaultOrder() {
        assertEquals(TieBreak.DEFAULT_ORDER, league().getTieBreakOrder());
    }

    @Test
    @DisplayName("the league keeps the order it was configured with, exactly as given")
    void keepsTheConfiguredOrder() {
        League league = league();

        league.configureTieBreaks(List.of(TieBreak.HEAD_TO_HEAD_POINTS, TieBreak.WINS, TieBreak.GOALS_FOR));

        assertEquals(List.of(TieBreak.HEAD_TO_HEAD_POINTS, TieBreak.WINS, TieBreak.GOALS_FOR), league.getTieBreakOrder());
    }

    @Test
    @DisplayName("an empty order, a repeated criterion and a null entry are rejected and change nothing")
    void rejectsInvalidOrders() {
        League league = league();
        List<TieBreak> withNull = new ArrayList<>();
        withNull.add(TieBreak.WINS);
        withNull.add(null);

        assertThrows(IllegalArgumentException.class, () -> league.configureTieBreaks(List.of()));
        assertThrows(IllegalArgumentException.class, () -> league.configureTieBreaks(null));
        assertThrows(IllegalArgumentException.class,
                () -> league.configureTieBreaks(List.of(TieBreak.WINS, TieBreak.WINS)));
        assertThrows(IllegalArgumentException.class, () -> league.configureTieBreaks(withNull));
        assertEquals(TieBreak.DEFAULT_ORDER, league.getTieBreakOrder());
    }

    @Test
    @DisplayName("the returned list cannot be used to change the league")
    void returnedListIsUnmodifiable() {
        League league = league();

        assertThrows(UnsupportedOperationException.class, () -> league.getTieBreakOrder().clear());
    }
}
