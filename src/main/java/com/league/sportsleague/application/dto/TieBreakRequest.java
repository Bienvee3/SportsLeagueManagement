package com.league.sportsleague.application.dto;

import com.league.sportsleague.domain.model.enums.TieBreak;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/** The order in which a league separates teams level on points (points always come first). */
public record TieBreakRequest(
        @NotEmpty(message = "{validation.tiebreak.required}")
        List<TieBreak> order
) {}
