package com.league.sportsleague.web.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.league.sportsleague.application.dto.CreateSeasonRequest;
import com.league.sportsleague.application.dto.PlayerStatsResponse;
import com.league.sportsleague.application.dto.SeasonResponse;
import com.league.sportsleague.application.service.SeasonService;
import com.league.sportsleague.domain.exception.EntityNotFoundException;
import com.league.sportsleague.domain.exception.InvalidStateTransitionException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SeasonRestController.class)
@org.springframework.context.annotation.Import(com.league.sportsleague.infrastructure.security.MethodSecurityConfig.class)
class SeasonRestControllerTest {

    @Autowired MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
    @MockitoBean SeasonService seasonService;

    private static final UUID LEAGUE_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID SEASON_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

    private SeasonResponse sample() {
        return new SeasonResponse(SEASON_ID, LEAGUE_ID, "Test League", "test-league", "2026/2027", 2026, 2027, "UPCOMING", false, 0);
    }

    @Test
    @WithMockUser(roles = "VIEWER")
    @DisplayName("GET /api/leagues/{id}/seasons returns 200 with list")
    void listByLeague() throws Exception {
        when(seasonService.findPageByLeague(LEAGUE_ID, 0, 10, "name,desc"))
                .thenReturn(new com.league.sportsleague.application.dto.PageResponse<>(List.of(sample()), 0, 10, 1, 1));
        mockMvc.perform(get("/api/leagues/{leagueId}/seasons", LEAGUE_ID)
                        .param("page", "0").param("size", "10").param("sort", "name,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("2026/2027"))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    @WithMockUser(roles = "VIEWER")
    @DisplayName("GET /api/leagues/{id}/seasons/{sid} returns 200")
    void getById() throws Exception {
        when(seasonService.findById(SEASON_ID)).thenReturn(sample());
        mockMvc.perform(get("/api/leagues/{leagueId}/seasons/{id}", LEAGUE_ID, SEASON_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UPCOMING"));
    }

    @Test
    @WithMockUser(roles = "VIEWER")
    @DisplayName("GET seasons/{id} returns 404 ProblemDetail when not found")
    void getByIdNotFound() throws Exception {
        when(seasonService.findById(SEASON_ID)).thenThrow(new EntityNotFoundException("Season", SEASON_ID));
        mockMvc.perform(get("/api/leagues/{leagueId}/seasons/{id}", LEAGUE_ID, SEASON_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource Not Found"));
    }

    @Test
    @WithMockUser(roles = "VIEWER")
    @DisplayName("GET /api/leagues/{id}/seasons/{sid}/player-stats returns 200 for VIEWER")
    void getPlayerStats() throws Exception {
        var entry = new com.league.sportsleague.domain.PlayerStatsEntry(
                UUID.randomUUID(), "Bruno Petkovic", 9, UUID.randomUUID(), "Dinamo", 3, 270, 2, 1, 0, 0);
        when(seasonService.getPlayerStats(SEASON_ID)).thenReturn(
                PlayerStatsResponse.of(SEASON_ID, "2026/2027", java.time.Instant.now(), true, List.of(entry)));
        mockMvc.perform(get("/api/leagues/{leagueId}/seasons/{id}/player-stats", LEAGUE_ID, SEASON_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minutesTracked").value(true))
                .andExpect(jsonPath("$.topScorers[0].playerName").value("Bruno Petkovic"))
                .andExpect(jsonPath("$.entries[0].playerName").value("Bruno Petkovic"))
                .andExpect(jsonPath("$.entries[0].goals").value(2));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST /api/leagues/{id}/seasons creates season and returns 201")
    void create() throws Exception {
        when(seasonService.createSeason(eq(LEAGUE_ID), any())).thenReturn(SEASON_ID);
        var request = new CreateSeasonRequest("2026/2027", 2026, 2027);
        mockMvc.perform(post("/api/leagues/{leagueId}/seasons", LEAGUE_ID).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.containsString(SEASON_ID.toString())));
    }

    @Test
    @WithMockUser(roles = "VIEWER")
    @DisplayName("POST /api/leagues/{id}/seasons returns 403 for VIEWER")
    void createForbiddenForViewer() throws Exception {
        var request = new CreateSeasonRequest("2026/2027", 2026, 2027);
        mockMvc.perform(post("/api/leagues/{leagueId}/seasons", LEAGUE_ID).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST activate returns 204")
    void activate() throws Exception {
        mockMvc.perform(post("/api/leagues/{leagueId}/seasons/{id}/activate", LEAGUE_ID, SEASON_ID).with(csrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST activate returns 409 ProblemDetail on invalid state")
    void activateInvalidState() throws Exception {
        doThrow(new InvalidStateTransitionException("Season", "ACTIVE", "ACTIVE"))
                .when(seasonService).activateSeason(SEASON_ID);
        mockMvc.perform(post("/api/leagues/{leagueId}/seasons/{id}/activate", LEAGUE_ID, SEASON_ID).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Invalid State Transition"));
    }


    private static final UUID ROUND_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");
    private static final UUID FIXTURE_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");

    @Test
    @WithMockUser(roles = "VIEWER")
    @DisplayName("GET rounds returns 200 with list")
    void listRounds() throws Exception {
        when(seasonService.findRounds(SEASON_ID)).thenReturn(List.of(
                new com.league.sportsleague.application.dto.RoundResponse(ROUND_ID, 1, "Round 1", "SCHEDULED", null, null, 0)));
        mockMvc.perform(get("/api/leagues/{l}/seasons/{s}/rounds", LEAGUE_ID, SEASON_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].roundNumber").value(1));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST rounds creates the next round and returns 201")
    void createRound() throws Exception {
        when(seasonService.createRound(eq(SEASON_ID), any())).thenReturn(ROUND_ID);
        mockMvc.perform(post("/api/leagues/{l}/seasons/{s}/rounds", LEAGUE_ID, SEASON_ID).with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.containsString(ROUND_ID.toString())));
    }

    @Test
    @WithMockUser(roles = "OFFICIAL")
    @DisplayName("POST rounds returns 403 for non-admin")
    void createRoundForbidden() throws Exception {
        mockMvc.perform(post("/api/leagues/{l}/seasons/{s}/rounds", LEAGUE_ID, SEASON_ID).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("DELETE round returns 204")
    void deleteRound() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/leagues/{l}/seasons/{s}/rounds/{r}", LEAGUE_ID, SEASON_ID, ROUND_ID).with(csrf()))
                .andExpect(status().isNoContent());
        org.mockito.Mockito.verify(seasonService).deleteRound(SEASON_ID, ROUND_ID);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("DELETE round returns 409 when it holds a finished match")
    void deleteRoundConflict() throws Exception {
        doThrow(new IllegalStateException("Round 1 has finished matches and cannot be deleted."))
                .when(seasonService).deleteRound(SEASON_ID, ROUND_ID);
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/leagues/{l}/seasons/{s}/rounds/{r}", LEAGUE_ID, SEASON_ID, ROUND_ID).with(csrf()))
                .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST round fixtures adds a match and returns 201")
    void addFixture() throws Exception {
        var body = java.util.Map.of(
                "homeTeamId", "22222222-2222-2222-2222-222222222201",
                "awayTeamId", "22222222-2222-2222-2222-222222222202",
                "scheduledTime", "2026-12-05T18:30:00Z");
        mockMvc.perform(post("/api/leagues/{l}/seasons/{s}/rounds/{r}/fixtures", LEAGUE_ID, SEASON_ID, ROUND_ID)
                        .with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated());
        org.mockito.Mockito.verify(seasonService).addFixture(eq(SEASON_ID), eq(ROUND_ID),
                eq(UUID.fromString("22222222-2222-2222-2222-222222222201")),
                eq(UUID.fromString("22222222-2222-2222-2222-222222222202")),
                eq(java.time.Instant.parse("2026-12-05T18:30:00Z")));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("POST round fixtures returns 400 when a team id is missing")
    void addFixtureValidation() throws Exception {
        var body = java.util.Map.of("scheduledTime", "2026-12-05T18:30:00Z");
        mockMvc.perform(post("/api/leagues/{l}/seasons/{s}/rounds/{r}/fixtures", LEAGUE_ID, SEASON_ID, ROUND_ID)
                        .with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("DELETE fixture returns 204")
    void deleteFixture() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/leagues/{l}/seasons/{s}/rounds/{r}/fixtures/{f}",
                                LEAGUE_ID, SEASON_ID, ROUND_ID, FIXTURE_ID).with(csrf()))
                .andExpect(status().isNoContent());
        org.mockito.Mockito.verify(seasonService).deleteFixture(SEASON_ID, ROUND_ID, FIXTURE_ID);
    }
    @Test
    @DisplayName("GET seasons returns 401 for anonymous")
    void anonymousIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/leagues/{leagueId}/seasons", LEAGUE_ID))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("PUT /api/leagues/{id}/seasons/{sid} returns 204 for ADMIN and 403 for OFFICIAL")
    void updateSeason() throws Exception {
        var body = new CreateSeasonRequest("2027/2028", 2027, 2028);
        mockMvc.perform(put("/api/leagues/{leagueId}/seasons/{id}", LEAGUE_ID, SEASON_ID).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isNoContent());
        org.mockito.Mockito.verify(seasonService).updateSeason(SEASON_ID, body);
    }

    @Test
    @WithMockUser(roles = "OFFICIAL")
    @DisplayName("PUT /api/leagues/{id}/seasons/{sid} is forbidden for OFFICIAL")
    void updateSeasonForbiddenForOfficial() throws Exception {
        mockMvc.perform(put("/api/leagues/{leagueId}/seasons/{id}", LEAGUE_ID, SEASON_ID).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSeasonRequest("X", 2026, 2027))))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("PUT season of a completed season answers 409")
    void updateCompletedSeasonConflicts() throws Exception {
        org.mockito.Mockito.doThrow(new com.league.sportsleague.domain.exception.InvalidStateTransitionException(
                        "Season", "COMPLETED", "edit"))
                .when(seasonService).updateSeason(any(), any());
        mockMvc.perform(put("/api/leagues/{leagueId}/seasons/{id}", LEAGUE_ID, SEASON_ID).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateSeasonRequest("X", 2026, 2027))))
                .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("PUT round returns 204, and 400 when the name is blank")
    void updateRound() throws Exception {
        UUID roundId = UUID.randomUUID();
        var ok = new com.league.sportsleague.application.dto.UpdateRoundRequest(
                "Opening day", java.time.LocalDate.of(2026, 8, 1), null);
        mockMvc.perform(put("/api/leagues/{leagueId}/seasons/{id}/rounds/{roundId}", LEAGUE_ID, SEASON_ID, roundId).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ok)))
                .andExpect(status().isNoContent());
        org.mockito.Mockito.verify(seasonService).updateRound(SEASON_ID, roundId, "Opening day",
                java.time.LocalDate.of(2026, 8, 1), null);

        mockMvc.perform(put("/api/leagues/{leagueId}/seasons/{id}/rounds/{roundId}", LEAGUE_ID, SEASON_ID, roundId).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    @DisplayName("PUT match returns 204; a busy team answers 422 and a started match 409")
    void updateFixture() throws Exception {
        UUID roundId = UUID.randomUUID(), fixtureId = UUID.randomUUID();
        var body = new com.league.sportsleague.application.dto.AddFixtureRequest(
                UUID.randomUUID(), UUID.randomUUID(), java.time.Instant.parse("2026-12-01T18:00:00Z"));
        String url = "/api/leagues/{leagueId}/seasons/{id}/rounds/{roundId}/fixtures/{fixtureId}";
        mockMvc.perform(put(url, LEAGUE_ID, SEASON_ID, roundId, fixtureId).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isNoContent());

        org.mockito.Mockito.doThrow(new com.league.sportsleague.domain.exception.BusinessRuleViolationException(
                        "A selected team already plays in Round 1."))
                .when(seasonService).updateFixture(any(), any(), any(), any(), any(), any());
        mockMvc.perform(put(url, LEAGUE_ID, SEASON_ID, roundId, fixtureId).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isUnprocessableContent());

        org.mockito.Mockito.doThrow(new com.league.sportsleague.domain.exception.InvalidStateTransitionException(
                        "Fixture", "FINISHED", "edit"))
                .when(seasonService).updateFixture(any(), any(), any(), any(), any(), any());
        mockMvc.perform(put(url, LEAGUE_ID, SEASON_ID, roundId, fixtureId).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isConflict());
    }
}
