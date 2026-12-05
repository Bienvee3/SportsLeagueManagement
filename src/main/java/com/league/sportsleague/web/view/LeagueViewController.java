package com.league.sportsleague.web.view;

import java.util.List;
import com.league.sportsleague.application.dto.CreateLeagueRequest;
import com.league.sportsleague.application.dto.UpdateLeagueRequest;
import com.league.sportsleague.application.service.LeagueService;
import com.league.sportsleague.application.service.SeasonService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.UUID;

@Controller
@RequestMapping("/leagues")
public class LeagueViewController {

    private final LeagueService leagueService;
    private final SeasonService seasonService;

    public LeagueViewController(LeagueService leagueService, SeasonService seasonService) {
        this.leagueService = leagueService;
        this.seasonService = seasonService;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("leagues", leagueService.findAll());
        model.addAttribute("currentPage", "leagues");
        return "leagues/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable UUID id, Model model) {
        var league = leagueService.findById(id);
        model.addAttribute("league", league);
        model.addAttribute("seasons", seasonService.findByLeague(id));
        model.addAttribute("tieBreakOptions", com.league.sportsleague.domain.model.enums.TieBreak.values());
        model.addAttribute("currentPage", "leagues");
        return "leagues/detail";
    }

    // ── ADMIN: create ─────────────────────────────────────────────────────────

    @GetMapping("/new")
    @PreAuthorize("hasRole('ADMIN')")
    public String newForm(Model model) {
        model.addAttribute("form", new CreateLeagueRequest("", "", "FOOTBALL", ""));
        model.addAttribute("editMode", false);
        model.addAttribute("currentPage", "leagues");
        return "leagues/form";
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public String create(@org.springframework.web.bind.annotation.ModelAttribute("form") @Valid CreateLeagueRequest form,
                         BindingResult br,
                         Model model,
                         RedirectAttributes ra) {
        if (br.hasErrors()) {
            model.addAttribute("form", form);
            model.addAttribute("editMode", false);
            model.addAttribute("currentPage", "leagues");
            return "leagues/form";
        }
        try {
            UUID id = leagueService.createLeague(form);
            ra.addFlashAttribute("flashKey", "leagues.flash.created");
            return "redirect:/leagues/" + id;
        } catch (Exception e) {
            model.addAttribute("form", form);
            model.addAttribute("editMode", false);
            model.addAttribute("currentPage", "leagues");
            model.addAttribute("errorMsg", e.getMessage());
            return "leagues/form";
        }
    }

    // ── ADMIN: edit ───────────────────────────────────────────────────────────

    @GetMapping("/{id}/edit")
    @PreAuthorize("hasRole('ADMIN')")
    public String editForm(@PathVariable UUID id, Model model) {
        var l = leagueService.findById(id);
        model.addAttribute("league", l);
        model.addAttribute("form", new UpdateLeagueRequest(l.name(), l.country(), l.sportType()));
        model.addAttribute("editMode", true);
        model.addAttribute("currentPage", "leagues");
        return "leagues/form";
    }

    @PostMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public String update(@PathVariable UUID id,
                         @org.springframework.web.bind.annotation.ModelAttribute("form") @Valid UpdateLeagueRequest form,
                         BindingResult br,
                         Model model,
                         RedirectAttributes ra) {
        if (br.hasErrors()) {
            model.addAttribute("league", leagueService.findById(id));
            model.addAttribute("form", form);
            model.addAttribute("editMode", true);
            model.addAttribute("currentPage", "leagues");
            return "leagues/form";
        }
        try {
            leagueService.rename(id, form);
            ra.addFlashAttribute("flashKey", "leagues.flash.updated");
            return "redirect:/leagues/" + id;
        } catch (Exception e) {
            model.addAttribute("league", leagueService.findById(id));
            model.addAttribute("form", form);
            model.addAttribute("editMode", true);
            model.addAttribute("currentPage", "leagues");
            model.addAttribute("errorMsg", e.getMessage());
            return "leagues/form";
        }
    }

    // ── ADMIN: standings tie-breaks ───────────────────────────────────────────

    /** The form sends one select per position; empty positions are skipped, the order is the position order. */
    @PostMapping("/{id}/tie-breaks")
    @PreAuthorize("hasRole('ADMIN')")
    public String configureTieBreaks(@PathVariable UUID id,
                                     @org.springframework.web.bind.annotation.RequestParam(required = false) List<String> order,
                                     RedirectAttributes ra) {
        try {
            List<com.league.sportsleague.domain.model.enums.TieBreak> chosen = (order == null ? List.<String>of() : order).stream()
                    .filter(s -> !s.isBlank())
                    .map(com.league.sportsleague.domain.model.enums.TieBreak::valueOf)
                    .toList();
            leagueService.configureTieBreaks(id, new com.league.sportsleague.application.dto.TieBreakRequest(chosen));
            ra.addFlashAttribute("flashKey", "leagues.flash.tieBreaksUpdated");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/leagues/" + id;
    }

    // ── ADMIN: delete ─────────────────────────────────────────────────────────

    @PostMapping("/{id}/delete")
    @PreAuthorize("hasRole('ADMIN')")
    public String delete(@PathVariable UUID id, RedirectAttributes ra) {
        try {
            leagueService.delete(id);
            ra.addFlashAttribute("flashKey", "leagues.flash.deleted");
            return "redirect:/leagues";
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", "Cannot delete league: " + e.getMessage());
            return "redirect:/leagues/" + id;
        }
    }
}
