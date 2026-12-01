package com.cmpt276g12.RecQ.frontend;

import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.FormData;
import com.microsoft.playwright.options.RequestOptions;
import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Epic3BrowserTest {
    private static final ZoneId ZONE = ZoneId.of("America/Vancouver");
    private static final Pattern PORT = Pattern.compile("Tomcat started on port(?:\\(s\\))?:?\\s+(\\d+)");
    private Process server;
    private Path log;
    private String baseUrl;
    private Playwright playwright;
    private Browser browser;
    private BrowserContext context;
    private Page page;

    private void start() throws Exception {
        Path root = Path.of(System.getProperty("recq.root")).toAbsolutePath().normalize();
        Path jar = root.resolve("target/RecQ-0.0.1-SNAPSHOT.jar");
        assertTrue(Files.isRegularFile(jar), "Run ./mvnw -DskipTests package from the repository root first.");
        log = Files.createTempFile("recq-browser-", ".log");
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        ProcessBuilder builder = new ProcessBuilder(java, "-jar", jar.toString(),
            "--server.address=127.0.0.1", "--server.port=0", "--spring.profiles.active=dev",
            "--spring.config.location=classpath:/", "--spring.datasource.url=jdbc:h2:mem:recq-frontend;DB_CLOSE_DELAY=-1",
            "--spring.datasource.username=sa", "--spring.datasource.password=",
            "--spring.jpa.hibernate.ddl-auto=create-drop", "--recq.demo.seed=false");
        builder.redirectErrorStream(true).redirectOutput(log.toFile());
        server = builder.start();
        try {
            waitForServer();
            playwright = Playwright.create();
            browser = playwright.chromium().launch();
            seed();
        } catch (Exception | AssertionError failure) {
            stop();
            throw failure;
        }
    }

    private void waitForServer() throws Exception {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(120);
        while (server.isAlive() && System.nanoTime() < deadline) {
            var matcher = PORT.matcher(Files.readString(log));
            if (matcher.find()) {
                baseUrl = "http://127.0.0.1:" + matcher.group(1);
                try {
                    var request = HttpRequest.newBuilder(URI.create(baseUrl + "/login"))
                        .timeout(Duration.ofSeconds(2)).GET().build();
                    if (client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() == 200) {
                        return;
                    }
                } catch (IOException ignored) {
                }
            }
            Thread.sleep(250);
        }
        throw new IllegalStateException("RecQ test server did not start:\n" + Files.readString(log));
    }

    private void seed() {
        BrowserContext setup = browser.newContext();
        try {
            Page seedPage = setup.newPage();
            staffLogin(seedPage);
            createSport(setup, "Gym A", "Badminton");
            createSport(setup, "Gym A", "Basketball");
            createSport(setup, "Gym B", "Volleyball");
            createSport(setup, "Gym B", "Basketball");
            setOpen(setup, "Gym A", "Badminton", true);
            setOpen(setup, "Gym A", "Basketball", true);
            setOpen(setup, "Gym A", "Basketball", false);
            setOpen(setup, "Gym B", "Volleyball", true);
            seedPage.navigate(baseUrl + "/admin/courts");
            assertThat(seedPage.locator(".venue-tile:visible h2")).hasText(new String[]{"Gym A", "Gym B"});
            assertThat(seedPage.locator(".sport-pill-open")).hasCount(2);
            assertThat(seedPage.locator(".sport-pill-closed")).hasCount(2);
            seedPage.navigate(baseUrl + "/admin/courts/history");
            assertThat(seedPage.locator(".history-row")).hasCount(3);
        } finally {
            setup.close();
        }
    }

    private void createSport(BrowserContext setup, String gym, String sport) {
        APIResponse response = setup.request().post(baseUrl + "/admin/courts/new",
            RequestOptions.create().setForm(FormData.create()
                .set("gym", gym).set("sport", sport).set("courtCount", "2")));
        assertTrue(response.ok() && response.url().contains("/admin/courts/sport?"),
            "Could not create " + gym + " / " + sport + ": " + response.status());
    }

    private void setOpen(BrowserContext setup, String gym, String sport, boolean open) {
        APIResponse response = setup.request().post(baseUrl + "/admin/courts/sport/state",
            RequestOptions.create().setForm(FormData.create()
                .set("gym", gym).set("sport", sport).set("open", Boolean.toString(open))));
        assertTrue(response.ok(), "Could not update " + gym + " / " + sport + ": " + response.status());
    }

    private void staffLogin(Page page) {
        page.navigate(baseUrl + "/dev/staff-login");
        assertThat(page).hasURL(baseUrl + "/admin/courts");
    }

    @BeforeEach
    void openPage() throws Exception {
        start();
        context = browser.newContext();
        page = context.newPage();
        staffLogin(page);
    }

    @AfterEach
    void closePage() throws Exception {
        try {
            if (context != null) context.close();
        } finally {
            stop();
        }
    }

    private void stop() throws Exception {
        try {
            if (playwright != null) {
                if (browser != null) browser.close();
                playwright.close();
            }
        } finally {
            playwright = null;
            browser = null;
            if (server != null && server.isAlive()) {
                server.destroy();
                if (!server.waitFor(10, TimeUnit.SECONDS)) {
                    server.destroyForcibly();
                    server.waitFor(10, TimeUnit.SECONDS);
                }
            }
            if (log != null) Files.deleteIfExists(log);
        }
    }

    private Locator venue(String name) {
        return page.locator(".venue-tile").filter(new Locator.FilterOptions().setHas(
            page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName(name).setExact(true))));
    }

    private void history() {
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Operation History").setExact(true)).click();
        assertThat(page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Operation History"))).isVisible();
    }

    private Map<String, String> submitHistory() {
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Show Results")).click();
        assertThat(page).hasURL(Pattern.compile("/admin/courts/history\\?"));
        Map<String, String> params = new LinkedHashMap<>();
        for (String entry : URI.create(page.url()).getRawQuery().split("&")) {
            String[] pair = entry.split("=", 2);
            params.put(URLDecoder.decode(pair[0], StandardCharsets.UTF_8),
                URLDecoder.decode(pair.length == 2 ? pair[1] : "", StandardCharsets.UTF_8));
        }
        return params;
    }

    @Test
    void searchIgnoresCaseAndSpaces() {
        Locator search = page.getByRole(AriaRole.SEARCHBOX);
        search.fill("gYm a");
        assertThat(page.locator(".venue-tile:visible h2")).hasText(new String[]{"Gym A"});
        assertThat(page.locator("#venue-filter-count")).hasText("1 venue found");
        search.fill("GYMA");
        assertThat(page.locator(".venue-tile:visible h2")).hasText(new String[]{"Gym A"});
    }

    @Test
    void searchBySportHidesUnmatchedSports() {
        page.getByRole(AriaRole.SEARCHBOX).fill("basket ball");
        assertThat(page.locator(".venue-tile:visible h2")).hasText(new String[]{"Gym A", "Gym B"});
        assertThat(venue("Gym A").locator(".sport-pill:visible")).hasText(new String[]{"Basketball"});
        assertThat(venue("Gym B").locator(".sport-pill:visible")).hasText(new String[]{"Basketball"});
    }

    @Test
    void openAndClosedStatusFilters() {
        Locator status = page.locator("#sport-status-filter");
        status.selectOption("open");
        assertThat(page.locator(".sport-pill:visible")).hasText(new String[]{"Badminton", "Volleyball"});
        status.selectOption("closed");
        assertThat(page.locator(".sport-pill:visible")).hasText(new String[]{"Basketball", "Basketball"});
        status.selectOption("all");
        assertThat(page.locator(".sport-pill:visible")).hasCount(4);
    }

    @Test
    void combinedFiltersAndEmptyState() {
        Locator search = page.getByRole(AriaRole.SEARCHBOX);
        Locator status = page.locator("#sport-status-filter");
        search.fill("badminton");
        status.selectOption("closed");
        assertThat(page.locator(".venue-tile:visible")).hasCount(0);
        assertThat(page.locator("#venue-filter-empty")).isVisible();
        assertThat(page.locator("#venue-filter-count")).hasText("0 venues found");
        status.selectOption("open");
        assertThat(page.locator(".venue-tile:visible h2")).hasText(new String[]{"Gym A"});
        assertThat(page.locator("#venue-filter-empty")).isHidden();
        search.fill("");
        status.selectOption("all");
        assertThat(page.locator(".venue-tile:visible")).hasCount(2);
    }

    @Test
    void historyShowsCompletedAndOngoingRecords() {
        history();
        assertThat(page.locator(".history-row")).hasCount(3);
        Locator completed = page.locator(".history-row").filter(new Locator.FilterOptions().setHasText("Basketball"));
        assertThat(completed.getByText("Completed", new Locator.GetByTextOptions().setExact(true))).isVisible();
        assertThat(completed.locator(".history-result strong")).not().hasText("—");
        Locator ongoing = page.locator(".history-row").filter(new Locator.FilterOptions().setHasText("Badminton"));
        assertThat(ongoing.getByText("Ongoing", new Locator.GetByTextOptions().setExact(true))).isVisible();
        assertThat(ongoing.locator(".history-time")).containsText("Still open");
    }

    @Test
    void datePresetsAndVenueFilterSubmit() {
        history();
        page.locator("#history-venue").selectOption("Gym A");
        for (String value : new String[]{"7", "30", "all"}) {
            page.locator("#history-range").selectOption(value);
            assertThat(page.locator("#history-from")).isHidden();
            assertThat(page.locator("#history-to")).isDisabled();
            Map<String, String> params = submitHistory();
            assertEquals(value, params.get("range"));
            assertEquals("Gym A", params.get("gym"));
            assertFalse(params.containsKey("from"));
            assertFalse(params.containsKey("to"));
            assertThat(page.locator("#history-range")).hasValue(value);
            assertThat(page.locator(".history-row")).hasCount(2);
            assertThat(page.locator(".history-meta")).hasText(new Pattern[]{
                Pattern.compile("^Gym A ·"), Pattern.compile("^Gym A ·")});
        }
    }

    @Test
    void customRangeValidationAndReset() {
        history();
        Locator range = page.locator("#history-range");
        Locator from = page.locator("#history-from");
        Locator to = page.locator("#history-to");
        Locator submit = page.locator("#history-submit");
        Locator error = page.locator("#history-filter-error");
        range.selectOption("custom");
        assertThat(from).isVisible();
        assertThat(to).isVisible();
        assertTrue(Boolean.TRUE.equals(from.evaluate("input => input.required")));
        LocalDate today = LocalDate.now(ZONE);
        from.fill(today.toString());
        to.fill(today.minusDays(1).toString());
        assertThat(error).containsText("From must be on or before To");
        assertThat(submit).isDisabled();
        to.fill(today.toString());
        assertThat(error).isHidden();
        assertThat(submit).isEnabled();
        from.fill("");
        assertThat(submit).isDisabled();
        range.selectOption("all");
        assertThat(from).isHidden();
        assertThat(to).isDisabled();
        assertThat(error).isHidden();
        assertThat(submit).isEnabled();
    }

    @Test
    void customRangeSubmissionAndNoResults() {
        history();
        LocalDate today = LocalDate.now(ZONE);
        page.locator("#history-range").selectOption("custom");
        page.locator("#history-venue").selectOption("Gym B");
        page.locator("#history-from").fill(today.minusDays(1).toString());
        page.locator("#history-to").fill(today.toString());
        Map<String, String> params = submitHistory();
        assertEquals("custom", params.get("range"));
        assertEquals("Gym B", params.get("gym"));
        assertEquals(today.minusDays(1).toString(), params.get("from"));
        assertEquals(today.toString(), params.get("to"));
        assertThat(page.locator(".history-row")).hasCount(1);
        assertThat(page.locator(".history-meta")).containsText("Gym B");
        String future = today.plusDays(2).toString();
        page.locator("#history-from").fill(future);
        page.locator("#history-to").fill(future);
        submitHistory();
        assertThat(page.locator(".history-row")).hasCount(0);
        assertThat(page.getByText("No operation records found.")).isVisible();
    }

    @Test
    void openingClosingAndReopeningSportCreatesSeparateHistoryRecords() {
        history();
        assertThat(basketballHistoryAtGymB()).hasCount(0);

        openGymB();
        basketballAtGymB().getByRole(AriaRole.BUTTON,
            new Locator.GetByRoleOptions().setName("Open Sport")).click();
        assertThat(basketballAtGymB().locator(".tag")).hasText("OPEN");
        showHistoryFromVenue();
        assertThat(basketballHistoryAtGymB()).hasCount(1);
        assertThat(basketballHistoryAtGymB().locator(".history-result .tag")).hasText("Ongoing");
        assertThat(basketballHistoryAtGymB().locator(".history-time")).containsText("Still open");

        openGymB();
        basketballAtGymB().getByRole(AriaRole.BUTTON,
            new Locator.GetByRoleOptions().setName("Close Sport")).click();
        assertThat(basketballAtGymB().locator(".tag")).hasText("CLOSED");
        showHistoryFromVenue();
        assertThat(basketballHistoryAtGymB()).hasCount(1);
        assertThat(basketballHistoryAtGymB().locator(".history-result .tag")).hasText("Completed");
        assertThat(basketballHistoryAtGymB().locator(".history-result strong")).not().hasText("—");
        assertThat(basketballHistoryAtGymB().locator(".history-time")).not().containsText("Still open");

        openGymB();
        basketballAtGymB().getByRole(AriaRole.BUTTON,
            new Locator.GetByRoleOptions().setName("Open Sport")).click();
        assertThat(basketballAtGymB().locator(".tag")).hasText("OPEN");
        showHistoryFromVenue();
        assertThat(basketballHistoryAtGymB()).hasCount(2);
        assertThat(basketballHistoryAtGymB().locator(".history-result .tag"))
            .hasText(new String[]{"Ongoing", "Completed"});
        assertThat(basketballHistoryAtGymB().first().locator(".history-time")).containsText("Still open");
    }

    private void openGymB() {
        page.navigate(baseUrl + "/admin/courts/venue?gym=Gym+B");
        assertThat(page.getByRole(AriaRole.HEADING,
            new Page.GetByRoleOptions().setName("Gym B").setExact(true))).isVisible();
    }

    private void showHistoryFromVenue() {
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("All Venues").setExact(true)).click();
        history();
    }

    private Locator basketballAtGymB() {
        return page.locator(".sport-panel").filter(new Locator.FilterOptions().setHas(
            page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Basketball").setExact(true))));
    }

    private Locator basketballHistoryAtGymB() {
        return page.locator(".history-row").filter(new Locator.FilterOptions().setHas(
            page.getByRole(AriaRole.HEADING, new Page.GetByRoleOptions().setName("Basketball").setExact(true))))
            .filter(new Locator.FilterOptions().setHasText("Gym B ·"));
    }

    @Test
    void historyRejectsUnauthenticatedAccess() {
        BrowserContext anonymous = browser.newContext();
        try {
            assertEquals(403, anonymous.request().get(baseUrl + "/admin/courts/history").status());
        } finally {
            anonymous.close();
        }
    }
}
