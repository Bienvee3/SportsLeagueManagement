package com.league.sportsleague.web.view;

import com.league.sportsleague.domain.exception.EntityNotFoundException;
import com.league.sportsleague.application.dto.UpdateRoundRequest;
import com.league.sportsleague.application.dto.RoundResponse;
import com.league.sportsleague.application.dto.CreateSeasonRequest;
import com.league.sportsleague.application.dto.FixtureResponse;
import com.league.sportsleague.application.dto.RegisterTeamRequest;
import com.league.sportsleague.domain.exception.DuplicateTeamException;
import com.league.sportsleague.application.service.FixtureService;
import com.league.sportsleague.application.service.LeagueService;
import com.league.sportsleague.application.service.SeasonService;
import com.league.sportsleague.application.service.TeamService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Controller
@RequestMapping("/leagues/{leagueId}/seasons")
public class SeasonViewController {

    private final SeasonService seasonService;
    private final LeagueService leagueService;
    private final TeamService teamService;
    private final FixtureService fixtureService;

    public SeasonViewController(SeasonService seasonService,
                                LeagueService leagueService,
                                TeamService teamService,
                                FixtureService fixtureService) {
        this.seasonService = seasonService;
        this.leagueService = leagueService;
        this.teamService = teamService;
        this.fixtureService = fixtureService;
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable UUID leagueId,
                         @PathVariable UUID id,
                         Model model) {
        var season = seasonService.findById(id);
        var league = leagueService.findById(leagueId);
        var standings = seasonService.getStandings(id);
        var registeredTeams = seasonService.findRegisteredTeams(id);
        var allTeams        = teamService.findAll();
        var registeredIds   = seasonService.findAllSeasonTeamIds(id);
        var availableTeams  = allTeams.stream()
                .filter(t -> !registeredIds.contains(t.id()))
                .filter(t -> t.sportType().equalsIgnoreCase(league.sportType()))
                .toList();
        model.addAttribute("season", season);
        model.addAttribute("league", league);
        model.addAttribute("standings", standings);
        model.addAttribute("registeredTeams", registeredTeams);
        model.addAttribute("availableTeams", availableTeams);
        model.addAttribute("currentPage", "leagues");
        return "seasons/detail";
    }

    @GetMapping("/{id}/calendar")
    public String calendar(@PathVariable UUID leagueId,
                           @PathVariable UUID id,
                           Model model) {
        var season = seasonService.findById(id);
        var fixtures = fixtureService.findAllBySeason(id);
        model.addAttribute("season", season);
        model.addAttribute("league", leagueService.findById(leagueId));
        model.addAttribute("fixtures", fixtures);
        model.addAttribute("rounds", seasonService.findRounds(id));
        model.addAttribute("fixturesByRound", fixtures.stream()
                .collect(java.util.stream.Collectors.groupingBy(FixtureResponse::roundId)));
        model.addAttribute("registeredTeams", seasonService.findRegisteredTeams(id));
        model.addAttribute("currentPage", "calendar");
        return "seasons/calendar";
    }

    @GetMapping("/{id}/stats")
    public String playerStats(@PathVariable UUID leagueId,
                              @PathVariable UUID id,
                              Model model) {
        model.addAttribute("season", seasonService.findById(id));
        model.addAttribute("league", leagueService.findById(leagueId));
        model.addAttribute("stats", seasonService.getPlayerStats(id));
        model.addAttribute("currentPage", "leagues");
        return "seasons/stats";
    }

    // ── ADMIN: rounds and matches (one by one) ───────────────────────────────

    @PostMapping("/{id}/rounds")
    @PreAuthorize("hasRole('ADMIN')")
    public String createRound(@PathVariable UUID leagueId,
                              @PathVariable UUID id,
                              @RequestParam(required = false)
                              @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                              RedirectAttributes ra) {
        try {
            seasonService.createRound(id, startDate);
            ra.addFlashAttribute("flashKey", "seasons.flash.roundCreated");
        } catch (IllegalStateException | IllegalArgumentException e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/leagues/" + leagueId + "/seasons/" + id + "/calendar";
    }

    @PostMapping("/{id}/rounds/{roundId}/fixtures")
    @PreAuthorize("hasRole('ADMIN')")
    public String addFixture(@PathVariable UUID leagueId,
                             @PathVariable UUID id,
                             @PathVariable UUID roundId,
                             @RequestParam UUID homeTeamId,
                             @RequestParam UUID awayTeamId,
                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime scheduledTime,
                             RedirectAttributes ra) {
        try {
            seasonService.addFixture(id, roundId, homeTeamId, awayTeamId, scheduledTime.toInstant(ZoneOffset.UTC));
            ra.addFlashAttribute("flashKey", "seasons.flash.matchAdded");
        } catch (IllegalStateException | IllegalArgumentException | DuplicateTeamException e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/leagues/" + leagueId + "/seasons/" + id + "/calendar";
    }

    @PostMapping("/{id}/rounds/{roundId}/delete")
    @PreAuthorize("hasRole('ADMIN')")
    public String deleteRound(@PathVariable UUID leagueId,
                              @PathVariable UUID id,
                              @PathVariable UUID roundId,
                              RedirectAttributes ra) {
        try {
            seasonService.deleteRound(id, roundId);
            ra.addFlashAttribute("flashKey", "seasons.flash.roundDeleted");
        } catch (IllegalStateException e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/leagues/" + leagueId + "/seasons/" + id + "/calendar";
    }

    @PostMapping("/{id}/rounds/{roundId}/fixtures/{fixtureId}/delete")
    @PreAuthorize("hasRole('ADMIN')")
    public String deleteFixture(@PathVariable UUID leagueId,
                                @PathVariable UUID id,
                                @PathVariable UUID roundId,
                                @PathVariable UUID fixtureId,
                                RedirectAttributes ra) {
        try {
            seasonService.deleteFixture(id, roundId, fixtureId);
            ra.addFlashAttribute("flashKey", "seasons.flash.matchDeleted");
        } catch (IllegalStateException e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/leagues/" + leagueId + "/seasons/" + id + "/calendar";
    }

    // ── ADMIN: create ─────────────────────────────────────────────────────────

    @GetMapping("/new")
    @PreAuthorize("hasRole('ADMIN')")
    public String newForm(@PathVariable UUID leagueId, Model model) {
        model.addAttribute("league", leagueService.findById(leagueId));
        model.addAttribute("form", new CreateSeasonRequest("", 2026, 2027));
        model.addAttribute("currentPage", "leagues");
        return "seasons/form";
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public String create(@PathVariable UUID leagueId,
                         @ModelAttribute("form") @Valid CreateSeasonRequest form,
                         BindingResult br,
                         Model model,
                         RedirectAttributes ra) {
        if (br.hasErrors()) {
            model.addAttribute("league", leagueService.findById(leagueId));
            model.addAttribute("form", form);
            model.addAttribute("currentPage", "leagues");
            return "seasons/form";
        }
        try {
            UUID id = seasonService.createSeason(leagueId, form);
            ra.addFlashAttribute("flashKey", "seasons.flash.created");
            return "redirect:/leagues/" + leagueId + "/seasons/" + id;
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            model.addAttribute("league", leagueService.findById(leagueId));
            model.addAttribute("form", form);
            model.addAttribute("currentPage", "leagues");
            model.addAttribute("errorMsg", "A season named \"" + form.name() + "\" already exists in this league.");
            return "seasons/form";
        } catch (Exception e) {
            model.addAttribute("league", leagueService.findById(leagueId));
            model.addAttribute("form", form);
            model.addAttribute("currentPage", "leagues");
            model.addAttribute("errorMsg", e.getMessage());
            return "seasons/form";
        }
    }

    // ── ADMIN: edit season ────────────────────────────────────────────────────

    @GetMapping("/{id}/edit")
    @PreAuthorize("hasRole('ADMIN')")
    public String editForm(@PathVariable UUID leagueId, @PathVariable UUID id, Model model) {
        var season = seasonService.findById(id);
        seasonForm(model, leagueId, season.id(), new CreateSeasonRequest(season.name(), season.yearStart(), season.yearEnd()));
        return "seasons/form";
    }

    @PostMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public String update(@PathVariable UUID leagueId,
                         @PathVariable UUID id,
                         @ModelAttribute("form") @Valid CreateSeasonRequest form,
                         BindingResult br,
                         Model model,
                         RedirectAttributes ra) {
        if (br.hasErrors()) {
            seasonForm(model, leagueId, id, form);
            return "seasons/form";
        }
        try {
            seasonService.updateSeason(id, form);
            ra.addFlashAttribute("flashKey", "seasons.flash.updated");
            return "redirect:/leagues/" + leagueId + "/seasons/" + id;
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            seasonForm(model, leagueId, id, form);
            model.addAttribute("errorMsg", "A season named \"" + form.name() + "\" already exists in this league.");
            return "seasons/form";
        } catch (IllegalStateException | IllegalArgumentException | com.league.sportsleague.domain.exception.InvalidStateTransitionException e) {
            seasonForm(model, leagueId, id, form);
            model.addAttribute("errorMsg", e.getMessage());
            return "seasons/form";
        }
    }

    private void seasonForm(Model model, UUID leagueId, UUID seasonId, CreateSeasonRequest form) {
        model.addAttribute("league", leagueService.findById(leagueId));
        model.addAttribute("season", seasonService.findById(seasonId));
        model.addAttribute("form", form);
        model.addAttribute("editMode", true);
        model.addAttribute("currentPage", "leagues");
    }

    // ── ADMIN: edit round and match ───────────────────────────────────────────

    @GetMapping("/{id}/rounds/{roundId}/edit")
    @PreAuthorize("hasRole('ADMIN')")
    public String editRoundForm(@PathVariable UUID leagueId,
                                @PathVariable UUID id,
                                @PathVariable UUID roundId,
                                Model model) {
        var round = findRound(id, roundId);
        roundForm(model, leagueId, id, roundId, new UpdateRoundRequest(round.name(), round.startDate(), round.endDate()));
        return "seasons/round-form";
    }

    @PostMapping("/{id}/rounds/{roundId}")
    @PreAuthorize("hasRole('ADMIN')")
    public String updateRound(@PathVariable UUID leagueId,
                              @PathVariable UUID id,
                              @PathVariable UUID roundId,
                              @ModelAttribute("form") @Valid UpdateRoundRequest form,
                              BindingResult br,
                              Model model,
                              RedirectAttributes ra) {
        if (br.hasErrors()) {
            roundForm(model, leagueId, id, roundId, form);
            return "seasons/round-form";
        }
        try {
            seasonService.updateRound(id, roundId, form.name(), form.startDate(), form.endDate());
            ra.addFlashAttribute("flashKey", "seasons.flash.roundUpdated");
            return "redirect:/leagues/" + leagueId + "/seasons/" + id + "/calendar#round-" + roundId;
        } catch (IllegalStateException | IllegalArgumentException e) {
            roundForm(model, leagueId, id, roundId, form);
            model.addAttribute("errorMsg", e.getMessage());
            return "seasons/round-form";
        }
    }

    private void roundForm(Model model, UUID leagueId, UUID seasonId, UUID roundId, UpdateRoundRequest form) {
        model.addAttribute("league", leagueService.findById(leagueId));
        model.addAttribute("season", seasonService.findById(seasonId));
        model.addAttribute("round", findRound(seasonId, roundId));
        model.addAttribute("form", form);
        model.addAttribute("currentPage", "calendar");
    }

    private RoundResponse findRound(UUID seasonId, UUID roundId) {
        return seasonService.findRounds(seasonId).stream()
                .filter(r -> r.id().equals(roundId))
                .findFirst()
                .orElseThrow(() -> new EntityNotFoundException("Round", roundId));
    }

    @GetMapping("/{id}/rounds/{roundId}/fixtures/{fixtureId}/edit")
    @PreAuthorize("hasRole('ADMIN')")
    public String editFixtureForm(@PathVariable UUID leagueId,
                                  @PathVariable UUID id,
                                  @PathVariable UUID roundId,
                                  @PathVariable UUID fixtureId,
                                  Model model,
                                  RedirectAttributes ra) {
        FixtureResponse fixture = fixtureService.findById(fixtureId);
        if (!"SCHEDULED".equals(fixture.status())) {
            ra.addFlashAttribute("flashKey", "seasons.flash.matchLocked");
            return "redirect:/leagues/" + leagueId + "/seasons/" + id + "/calendar";
        }
        model.addAttribute("league", leagueService.findById(leagueId));
        model.addAttribute("season", seasonService.findById(id));
        model.addAttribute("round", findRound(id, roundId));
        model.addAttribute("fixture", fixture);
        model.addAttribute("registeredTeams", seasonService.findRegisteredTeams(id));
        model.addAttribute("homeTeamId", fixture.homeTeamId());
        model.addAttribute("awayTeamId", fixture.awayTeamId());
        model.addAttribute("kickoff", LocalDateTime.ofInstant(fixture.scheduledTime(), ZoneOffset.UTC)
                .truncatedTo(java.time.temporal.ChronoUnit.MINUTES).toString());
        model.addAttribute("currentPage", "calendar");
        return "seasons/fixture-form";
    }

    @PostMapping("/{id}/rounds/{roundId}/fixtures/{fixtureId}")
    @PreAuthorize("hasRole('ADMIN')")
    public String updateFixture(@PathVariable UUID leagueId,
                                @PathVariable UUID id,
                                @PathVariable UUID roundId,
                                @PathVariable UUID fixtureId,
                                @RequestParam UUID homeTeamId,
                                @RequestParam UUID awayTeamId,
                                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime scheduledTime,
                                RedirectAttributes ra) {
        String calendar = "redirect:/leagues/" + leagueId + "/seasons/" + id + "/calendar#round-" + roundId;
        try {
            seasonService.updateFixture(id, roundId, fixtureId, homeTeamId, awayTeamId, scheduledTime.toInstant(ZoneOffset.UTC));
            ra.addFlashAttribute("flashKey", "seasons.flash.matchUpdated");
        } catch (IllegalStateException | IllegalArgumentException | DuplicateTeamException
                 | com.league.sportsleague.domain.exception.InvalidStateTransitionException e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return calendar;
    }

    // ── ADMIN: lifecycle ──────────────────────────────────────────────────────

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public String activate(@PathVariable UUID leagueId,
                           @PathVariable UUID id,
                           RedirectAttributes ra) {
        seasonService.activateSeason(id);
        ra.addFlashAttribute("flashKey", "seasons.flash.activated");
        return "redirect:/leagues/" + leagueId + "/seasons/" + id;
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("hasRole('ADMIN')")
    public String complete(@PathVariable UUID leagueId,
                           @PathVariable UUID id,
                           RedirectAttributes ra) {
        seasonService.completeSeason(id);
        ra.addFlashAttribute("flashKey", "seasons.flash.completed");
        return "redirect:/leagues/" + leagueId + "/seasons/" + id;
    }

    @PostMapping("/{id}/delete")
    @PreAuthorize("hasRole('ADMIN')")
    public String delete(@PathVariable UUID leagueId,
                         @PathVariable UUID id,
                         RedirectAttributes ra) {
        try {
            seasonService.deleteSeason(id);
            ra.addFlashAttribute("flashKey", "seasons.flash.deleted");
            return "redirect:/leagues/" + leagueId;
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", "Cannot delete season: " + e.getMessage());
            return "redirect:/leagues/" + leagueId + "/seasons/" + id;
        }
    }

    @PostMapping("/{id}/schedule")
    @PreAuthorize("hasRole('ADMIN')")
    public String generateSchedule(@PathVariable UUID leagueId,
                                   @PathVariable UUID id,
                                   RedirectAttributes ra) {
        try {
            seasonService.generateSchedule(id, Instant.now());
            ra.addFlashAttribute("flashKey", "seasons.flash.scheduleGenerated");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", "Could not generate schedule: " + e.getMessage());
        }
        return "redirect:/leagues/" + leagueId + "/seasons/" + id + "/calendar";
    }

    @PostMapping("/{id}/register-team")
    @PreAuthorize("hasRole('ADMIN')")
    public String registerTeam(@PathVariable UUID leagueId,
                               @PathVariable UUID id,
                               @Valid RegisterTeamRequest form,
                               BindingResult br,
                               RedirectAttributes ra) {
        if (br.hasErrors()) {
            ra.addFlashAttribute("errorKey", "seasons.error.invalidTeam");
            return "redirect:/leagues/" + leagueId + "/seasons/" + id;
        }
        seasonService.registerTeam(id, form.teamId(), form.initialSeed());
        ra.addFlashAttribute("flashKey", "seasons.flash.teamRegistered");
        return "redirect:/leagues/" + leagueId + "/seasons/" + id;
    }

    @PostMapping("/{id}/withdraw-team/{teamId}")
    @PreAuthorize("hasRole('ADMIN')")
    public String withdrawTeam(@PathVariable UUID leagueId,
                               @PathVariable UUID id,
                               @PathVariable UUID teamId,
                               RedirectAttributes ra) {
        seasonService.withdrawTeam(id, teamId);
        ra.addFlashAttribute("flashKey", "seasons.flash.teamWithdrawn");
        return "redirect:/leagues/" + leagueId + "/seasons/" + id;
    }
}
