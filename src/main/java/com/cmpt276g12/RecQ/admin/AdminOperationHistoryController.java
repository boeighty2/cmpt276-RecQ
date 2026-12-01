package com.cmpt276g12.RecQ.admin;

import com.cmpt276g12.RecQ.facility.SportRun;
import com.cmpt276g12.RecQ.facility.SportRunRepository;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class AdminOperationHistoryController {
    private static final ZoneId ZONE = ZoneId.of("America/Vancouver");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d, uuuu", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a z", Locale.ENGLISH);
    private final SportRunRepository repository;
    private final StaffRoleGuard staffGuard;
    private final Clock clock;

    @Autowired
    public AdminOperationHistoryController(SportRunRepository repository, StaffRoleGuard staffGuard) {
        this(repository, staffGuard, Clock.system(ZONE));
    }

    AdminOperationHistoryController(SportRunRepository repository, StaffRoleGuard staffGuard, Clock clock) {
        this.repository = repository;
        this.staffGuard = staffGuard;
        this.clock = clock;
    }

    @GetMapping("/admin/courts/history")
    public String history(HttpServletRequest request,
                          @RequestParam(name = "range", defaultValue = "all") String range,
                          @RequestParam(name = "gym", defaultValue = "") String gym,
                          @RequestParam(name = "from", defaultValue = "") String from,
                          @RequestParam(name = "to", defaultValue = "") String to,
                          Model model) {
        staffGuard.requireStaff(request);
        LocalDate today = LocalDate.now(clock.withZone(ZONE));
        DateRange dates = dateRange(range, from, to, today);
        List<SportRun> runs = repository.findAll().stream()
            .sorted(Comparator.comparing(SportRun::getOpenedAt).reversed()
                .thenComparing(SportRun::getId, Comparator.nullsLast(Comparator.reverseOrder())))
            .toList();
        model.addAttribute("venues", runs.stream().map(SportRun::getGymName)
            .distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList());
        model.addAttribute("selectedRange", range);
        model.addAttribute("selectedGym", gym);
        model.addAttribute("fromDate", range.equals("custom") ? from : today.withDayOfMonth(1).toString());
        model.addAttribute("toDate", range.equals("custom") ? to : today.toString());
        model.addAttribute("rangeError", dates.error());
        model.addAttribute("records", runs.stream()
            .filter(run -> dates.includes(openingDate(run)))
            .filter(run -> gym.isEmpty() || run.getGymName().equals(gym))
            .map(AdminOperationHistoryController::toRecord).toList());
        return "admin/operation-history";
    }

    private static DateRange dateRange(String range, String from, String to, LocalDate today) {
        return switch (range) {
            case "all" -> new DateRange(null, null, null);
            case "7" -> new DateRange(today.minusDays(6), today, null);
            case "30" -> new DateRange(today.minusDays(29), today, null);
            case "custom" -> customRange(from, to);
            default -> new DateRange(null, null, "Please select a valid date range.");
        };
    }

    private static DateRange customRange(String from, String to) {
        try {
            LocalDate start = LocalDate.parse(from);
            LocalDate end = LocalDate.parse(to);
            if (!start.isAfter(end)) {
                return new DateRange(start, end, null);
            }
        } catch (DateTimeParseException ex) {
            return new DateRange(null, null, "Please select a valid date range. From must be on or before To.");
        }
        return new DateRange(null, null, "Please select a valid date range. From must be on or before To.");
    }

    private record DateRange(LocalDate from, LocalDate to, String error) {
        boolean includes(LocalDate date) {
            return error == null && (from == null || !date.isBefore(from))
                && (to == null || !date.isAfter(to));
        }
    }

    private static LocalDate openingDate(SportRun run) {
        return run.getOpenedAt().atZone(ZONE).toLocalDate();
    }

    private static HistoryRecord toRecord(SportRun run) {
        var start = run.getOpenedAt().atZone(ZONE);
        String opened = TIME.format(start);
        if (run.getClosedAt() == null) {
            return new HistoryRecord(run.getGymName(), run.getSportName(),
                DATE.format(start), opened, "Still open", "—", false);
        }
        var end = run.getClosedAt().atZone(ZONE);
        String closed = start.toLocalDate().equals(end.toLocalDate())
            ? TIME.format(end) : DATE.format(end) + ", " + TIME.format(end);
        long minutes = Duration.between(run.getOpenedAt(), run.getClosedAt()).toMinutes();
        return new HistoryRecord(run.getGymName(), run.getSportName(),
            DATE.format(start), opened, closed, formatDuration(minutes), true);
    }

    private static String formatDuration(long minutes) {
        if (minutes == 0) return "<1m";
        long hours = minutes / 60;
        long remainder = minutes % 60;
        if (hours == 0) return remainder + "m";
        return remainder == 0 ? hours + "h" : hours + "h " + remainder + "m";
    }

    public record HistoryRecord(String gym, String sport, String date, String opened,
                                String closed, String duration, boolean completed) {}
}
