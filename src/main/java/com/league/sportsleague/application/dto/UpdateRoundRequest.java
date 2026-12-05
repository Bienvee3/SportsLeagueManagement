package com.league.sportsleague.application.dto;

import jakarta.validation.constraints.NotBlank;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** New name and dates of a round; the round number is not editable. */
public record UpdateRoundRequest(
        @NotBlank(message = "{validation.round.name.required}")
        String name,

        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate startDate,

        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate endDate
) {}
