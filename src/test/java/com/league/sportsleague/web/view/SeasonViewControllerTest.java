package com.league.sportsleague.web.view;

import com.league.sportsleague.application.dto.CreateSeasonRequest;
import com.league.sportsleague.application.dto.FixtureResponse;
import com.league.sportsleague.application.dto.LeagueResponse;
import com.league.sportsleague.application.dto.RoundResponse;
import com.league.sportsleague.application.dto.SeasonResponse;
import com.league.sportsleague.application.service.FixtureService;
import com.league.sportsleague.application.service.LeagueService;
import com.league.sportsleague.application.service.SeasonService;
import com.league.sportsleague.application.service.TeamService;
import com.league.sportsleague.domain.exception.BusinessRuleViolationException;
import com.league.sportsleague.domain.exception.InvalidStateTransitionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(SeasonViewController.class)
@Import(com.league.sportsleague.infrastructure.security.MethodSecurityConfig.class)
class SeasonViewControllerTest {

    private static final UUID LEAGUE_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID SEASON_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID ROUND_ID = UUID.fromString("55555555-5555-5555-5555-555555555501");
    private static final UUID FIXTURE_ID = UUID.fromString("66666666-6666-6666-6666-666666666601");
    private static final UUID HOME_ID = UUID.fromString("22222222-2222-2222-2222-222222222201");
    private static final UUID AWAY_ID = UUID.fromString("22222222-2222-2222-2222-222222222202");

    private static final String SEASON_URL = "/leagues/" + LEAGUE_ID + "/seasons/" + SEASON_ID;
    private static final String CALENDAR_URL = SEASON_URL + "/calendar";

    @Autowired MockMvc mockMvc;
    @MockitoBean SeasonService seasonService;
    @MockitoBean LeagueService leagueService;
    @MockitoBean TeamService teamService;
    @MockitoBean FixtureService fixtureService;
    @MockitoBean DataSource dataSource;

    @BeforeEach
    void stubs() {
        when(leagueService.findById(LEAGUE_ID)).thenReturn(
                new LeagueResponse(LEAGUE_ID, "SuperSport HNL", "supersport-hnl", "FOOTBALL", "Croatia", Instant.now(), List.of("GOAL_DIFFERENCE")));
        when(seasonService.findById(SEASON_ID)).thenReturn(
                new SeasonResponse(SEASON_ID, LEAGUE_ID, "SuperSport HNL", "supersport-hnl", "2026/2027", 2026, 2027,
                        "ACTIVE", true, 1));
        when(seasonService.findRounds(SEASON_ID)).thenReturn(List.of(
                new RoundResponse(ROUND_ID, 1, "Round 1", "SCHEDULED", LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 3), 1)));
        when(seasonService.findRegisteredTeams(SEASON_ID)).thenReturn(List.of());
    }

    private FixtureResponse fixture(String status) {
        return new FixtureResponse(FIXTURE_ID, ROUND_ID, 1, "Round 1", "DIN", "Dinamo", HOME_ID, "HAJ", "Hajduk", AWAY_ID,
                null, null, status, Instant.parse("2026-08-02T18:00:00Z"), List.of(), SEASON_ID, LEAGUE_ID);
    }

    // ── season ────────────────────────────────────────────────────────────────

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("GET season edit form is prefilled with the current data")
    void seasonEditFormIsPrefilled() throws Exception {
        mockMvc.perform(get(SEASON_URL + "/edit"))
                .andExpect(status().isOk())
                .andExpect(view().name("seasons/form"))
                .andExpect(model().attribute("editMode", true))
                .andExpect(model().attribute("form", new CreateSeasonRequest("2026/2027", 2026, 2027)));
    }

    @Test
    @WithMockUser(roles = "OFFICIAL")
    @DisplayName("the season edit form and its POST are forbidden for OFFICIAL")
    void seasonEditForbiddenForOfficial() throws Exception {
        mockMvc.perform(get(SEASON_URL + "/edit")).andExpect(status().isForbidden());
        mockMvc.perform(post(SEASON_URL).with(csrf()).param("name", "X").param("yearStart", "2026").param("yearEnd", "2027"))
                .andExpect(status().isForbidden());
        verify(seasonService, never()).updateSeason(any(), any());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST season saves and goes back to the season with a flash message")
    void seasonUpdateRedirects() throws Exception {
        mockMvc.perform(post(SEASON_URL).with(csrf())
                        .param("name", "2027/2028").param("yearStart", "2027").param("yearEnd", "2028"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(SEASON_URL))
                .andExpect(flash().attribute("flashKey", "seasons.flash.updated"));
        verify(seasonService).updateSeason(SEASON_ID, new CreateSeasonRequest("2027/2028", 2027, 2028));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST season with a blank name shows the form again and saves nothing")
    void seasonUpdateValidationFails() throws Exception {
        mockMvc.perform(post(SEASON_URL).with(csrf()).param("name", "").param("yearStart", "2026").param("yearEnd", "2027"))
                .andExpect(status().isOk())
                .andExpect(view().name("seasons/form"))
                .andExpect(model().attribute("editMode", true));
        verify(seasonService, never()).updateSeason(any(), any());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST season of a completed season shows the reason on the form")
    void seasonUpdateRefusedShowsError() throws Exception {
        doThrow(new InvalidStateTransitionException("Season", "COMPLETED", "edit"))
                .when(seasonService).updateSeason(any(), any());
        mockMvc.perform(post(SEASON_URL).with(csrf()).param("name", "X").param("yearStart", "2026").param("yearEnd", "2027"))
                .andExpect(status().isOk())
                .andExpect(view().name("seasons/form"))
                .andExpect(model().attributeExists("errorMsg"));
    }

    // ── round ─────────────────────────────────────────────────────────────────

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("GET round edit form is prefilled with name and dates")
    void roundEditFormIsPrefilled() throws Exception {
        mockMvc.perform(get(SEASON_URL + "/rounds/" + ROUND_ID + "/edit"))
                .andExpect(status().isOk())
                .andExpect(view().name("seasons/round-form"))
                .andExpect(model().attribute("form",
                        new com.league.sportsleague.application.dto.UpdateRoundRequest(
                                "Round 1", LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 3))));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("GET round edit of an unknown round is a 404")
    void roundEditUnknownRound() throws Exception {
        mockMvc.perform(get(SEASON_URL + "/rounds/" + UUID.randomUUID() + "/edit"))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST round saves name and dates and goes back to that round of the calendar")
    void roundUpdateRedirects() throws Exception {
        mockMvc.perform(post(SEASON_URL + "/rounds/" + ROUND_ID).with(csrf())
                        .param("name", "Opening day").param("startDate", "2026-08-02").param("endDate", "2026-08-04"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(CALENDAR_URL + "#round-" + ROUND_ID))
                .andExpect(flash().attribute("flashKey", "seasons.flash.roundUpdated"));
        verify(seasonService).updateRound(SEASON_ID, ROUND_ID, "Opening day",
                LocalDate.of(2026, 8, 2), LocalDate.of(2026, 8, 4));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST round with a blank name shows the form again and saves nothing")
    void roundUpdateValidationFails() throws Exception {
        mockMvc.perform(post(SEASON_URL + "/rounds/" + ROUND_ID).with(csrf()).param("name", " "))
                .andExpect(status().isOk())
                .andExpect(view().name("seasons/round-form"));
        verify(seasonService, never()).updateRound(any(), any(), any(), any(), any());
    }

    // ── match ─────────────────────────────────────────────────────────────────

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("GET match edit form of a scheduled match shows the teams and the kick-off")
    void fixtureEditFormForScheduledMatch() throws Exception {
        when(fixtureService.findById(FIXTURE_ID)).thenReturn(fixture("SCHEDULED"));
        mockMvc.perform(get(SEASON_URL + "/rounds/" + ROUND_ID + "/fixtures/" + FIXTURE_ID + "/edit"))
                .andExpect(status().isOk())
                .andExpect(view().name("seasons/fixture-form"))
                .andExpect(model().attribute("kickoff", "2026-08-02T18:00"))
                .andExpect(model().attribute("homeTeamId", HOME_ID))
                .andExpect(model().attribute("awayTeamId", AWAY_ID));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("GET match edit form of a match that has started goes back to the calendar with a message")
    void fixtureEditFormRefusedOnceStarted() throws Exception {
        when(fixtureService.findById(FIXTURE_ID)).thenReturn(fixture("IN_PROGRESS"));
        mockMvc.perform(get(SEASON_URL + "/rounds/" + ROUND_ID + "/fixtures/" + FIXTURE_ID + "/edit"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(CALENDAR_URL))
                .andExpect(flash().attribute("flashKey", "seasons.flash.matchLocked"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST match passes teams and kick-off (UTC) to the service and returns to the calendar")
    void fixtureUpdateRedirects() throws Exception {
        mockMvc.perform(post(SEASON_URL + "/rounds/" + ROUND_ID + "/fixtures/" + FIXTURE_ID).with(csrf())
                        .param("homeTeamId", HOME_ID.toString()).param("awayTeamId", AWAY_ID.toString())
                        .param("scheduledTime", "2026-08-03T19:30"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(CALENDAR_URL + "#round-" + ROUND_ID))
                .andExpect(flash().attribute("flashKey", "seasons.flash.matchUpdated"));
        verify(seasonService).updateFixture(SEASON_ID, ROUND_ID, FIXTURE_ID, HOME_ID, AWAY_ID,
                Instant.parse("2026-08-03T19:30:00Z"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST match that breaks a rule returns to the calendar with the reason")
    void fixtureUpdateRuleViolation() throws Exception {
        doThrow(new BusinessRuleViolationException("A selected team already plays in Round 1."))
                .when(seasonService).updateFixture(any(), any(), any(), any(), any(), any());
        mockMvc.perform(post(SEASON_URL + "/rounds/" + ROUND_ID + "/fixtures/" + FIXTURE_ID).with(csrf())
                        .param("homeTeamId", HOME_ID.toString()).param("awayTeamId", AWAY_ID.toString())
                        .param("scheduledTime", "2026-08-03T19:30"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("errorMsg", "A selected team already plays in Round 1."));
    }

    @Test
    @WithMockUser(roles = "VIEWER")
    @DisplayName("the match edit form is forbidden for VIEWER")
    void fixtureEditForbiddenForViewer() throws Exception {
        mockMvc.perform(get(SEASON_URL + "/rounds/" + ROUND_ID + "/fixtures/" + FIXTURE_ID + "/edit"))
                .andExpect(status().isForbidden());
    }
}
