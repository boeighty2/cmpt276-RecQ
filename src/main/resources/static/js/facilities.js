// SFU RecQ - Epic 2: Facility Discovery

let allCourts = [];

const sportSelect = document.getElementById("sport");
const gymSelect = document.getElementById("gym");

const courtList = document.getElementById("courtList");
const statusMessage = document.getElementById("statusMessage");
const refreshButton = document.getElementById("refreshButton");

// Waiting Count elements
const waitingMessage = document.getElementById("waitingMessage");
const waitingCountList = document.getElementById("waitingCountList");

let waitingRequestId = 0;

// Get court information from Epic 3 API
async function loadCourts() {
    statusMessage.textContent = "Loading court information...";

    try {
        const response = await fetch("/api/courts", {
            cache: "no-store"
        });

        if (!response.ok) {
            throw new Error("Failed to load courts");
        }

        const data = await response.json();

        if (!Array.isArray(data)) {
            throw new Error("Invalid court data");
        }

        allCourts = data;

        updateFilters();
        displayCourts();

    } catch (error) {
        allCourts = [];
        courtList.replaceChildren();

        statusMessage.textContent =
            "Unable to load court information. Please try again.";

        // Clear outdated waiting information
        waitingRequestId++;
        waitingCountList.replaceChildren();

        waitingMessage.textContent =
            "Waiting information is unavailable. Please refresh.";

        console.error(error);
    }
}

// Get waiting count from Epic 4 API
async function loadWaitingCount() {

    const requestId = ++waitingRequestId;

    const gym = gymSelect.value;
    const sport = sportSelect.value;

    waitingCountList.replaceChildren();

    // A specific gym and sport must be selected
    if (!gym || !sport) {
        waitingMessage.textContent =
            "Select a sport and gym to view waiting information.";
        return;
    }

    waitingMessage.textContent =
        "Loading waiting information...";

    try {
        const params = new URLSearchParams({
            gym: gym,
            sport: sport
        });

        const response = await fetch(
            `/api/queue/count?${params.toString()}`,
            { cache: "no-store" }
        );

        if (!response.ok) {
            throw new Error("Failed to load waiting count");
        }

        const data = await response.json();

        // Ignore outdated responses
        if (requestId !== waitingRequestId) {
            return;
        }

        // Check the response data
        if (
            typeof data.queueActive !== "boolean" ||
            !Number.isInteger(data.waitingCount) ||
            data.waitingCount < 0
        ) {
            throw new Error("Invalid waiting count data");
        }

        // Sport is closed or has no active queue
        if (!data.queueActive) {
            waitingMessage.textContent =
                `No active queue for ${gym} - ${sport}.`;
            return;
        }

        // Display the current waiting count
        const count = data.waitingCount;

        waitingMessage.textContent =
            `${gym} - ${sport}: ${count} ` +
            `${count === 1 ? "person" : "people"} waiting.`;

    } catch (error) {

        if (requestId !== waitingRequestId) {
            return;
        }

        waitingMessage.textContent =
            "Unable to load waiting information. Please try again.";

        console.error(error);
    }
}

// Update dropdown options
function updateSelect(select, values, defaultText) {
    const previousValue = select.value;

    select.replaceChildren(new Option(defaultText, ""));

    const uniqueValues = [...new Set(values.filter(Boolean))];

    uniqueValues.sort().forEach(value => {
        select.add(new Option(value, value));
    });

    const exists = [...select.options].some(
        option => option.value === previousValue
    );

    if (exists) {
        select.value = previousValue;
    }
}

// Populate Sport and Gym selections
function updateFilters() {
    updateSelect(
        sportSelect,
        allCourts.map(court => court.sportName),
        "All Sports"
    );

    updateSelect(
        gymSelect,
        allCourts.map(court => court.gymName),
        "All Gyms"
    );
}

// Display courts based on selected filters
function displayCourts() {

    courtList.replaceChildren();

    // Update waiting count when filters change
    loadWaitingCount();

    const filteredCourts = allCourts.filter(court => {
    return (
        (!sportSelect.value ||
            court.sportName === sportSelect.value) &&

        (!gymSelect.value ||
            court.gymName === gymSelect.value)
        );
    });

    if (filteredCourts.length === 0) {
        statusMessage.textContent =
            "No courts found for the selected filters.";
        return;
    }

    statusMessage.textContent =
        `Showing ${filteredCourts.length} court(s).`;

    filteredCourts.forEach(court => {

        const card = document.createElement("article");
        card.className = "court-card";

        const title = document.createElement("h3");
        title.textContent = court.courtName;

        const location = document.createElement("p");
        location.textContent =
            `${court.gymName} | ${court.sportName}`;

        const status = document.createElement("p");
        status.textContent =
            `Status: ${court.status}`;

        status.className =
            `status-${String(court.status).toLowerCase()}`;

        card.append(title, location, status);

        courtList.appendChild(card);
    });
}

// Filter when selections change
sportSelect.addEventListener("change", displayCourts);
gymSelect.addEventListener("change", displayCourts);

// Refresh button
refreshButton.addEventListener("click", loadCourts);

// Load court information when the page opens
loadCourts();

/* // Cut in proposed fix for PR12
// Logout button
const logoutButton = document.getElementById("logoutButton");

logoutButton.addEventListener("click", function() {
    window.location.href = "/logged-out.html";
});
*/

// Iteration 3 - Geoapify Nearby Facility Discovery

const nearbyButton = document.getElementById("nearbyButton");
const nearbyMessage = document.getElementById("nearbyMessage");
const nearbyFacilityList = document.getElementById("nearbyFacilityList");

let nearbyRequestId = 0;

// Search for nearby alternative sports facilities
async function loadNearbyFacilities() {

    const requestId = ++nearbyRequestId;
    const selectedSport = sportSelect.value;

    nearbyFacilityList.replaceChildren();
    nearbyButton.disabled = true;

    nearbyMessage.textContent =
        "Searching for nearby sports facilities...";

    try {
        const params = new URLSearchParams({
            sport: selectedSport
        });

        const response = await fetch(
            `/api/facilities/nearby?${params.toString()}`,
            { cache: "no-store" }
        );

        if (!response.ok) {
            throw new Error("Failed to load nearby facilities");
        }

        const facilities = await response.json();

        // Ignore outdated responses
        if (requestId !== nearbyRequestId) {
            return;
        }

        if (!Array.isArray(facilities)) {
            throw new Error("Invalid nearby facility data");
        }

        if (facilities.length === 0) {
            nearbyMessage.textContent =
                "No nearby sports facilities found for this selection.";
            return;
        }

        nearbyMessage.textContent = selectedSport
            ? `Showing ${facilities.length} nearby facility option(s) for ${selectedSport}.`
            : `Showing ${facilities.length} nearby sports facilities.`;

        facilities.forEach(facility => {

            const card = document.createElement("article");
            card.className = "nearby-card";

            const title = document.createElement("h3");
            title.textContent = facility.name;

            const address = document.createElement("p");
            address.textContent = facility.address;

            const distance = document.createElement("p");
            distance.className = "nearby-distance";
            distance.textContent =
                `Distance: ${facility.distanceKm.toFixed(2)} km`;

            card.append(title, address, distance);

            if (selectedSport) {

                const match = document.createElement("p");

                if (facility.sportMatch) {
                    match.className = "nearby-match";
                    match.textContent =
                        `${selectedSport} listed in source data`;
                } else {
                    match.className = "nearby-unverified";
                    match.textContent =
                        `${selectedSport} availability not verified`;
                }

                card.appendChild(match);
            }

            nearbyFacilityList.appendChild(card);
        });

    } catch (error) {

        if (requestId !== nearbyRequestId) {
            return;
        }

        nearbyFacilityList.replaceChildren();

        nearbyMessage.textContent =
            "Unable to load nearby facilities. Please try again later.";

        console.error(error);

    } finally {

        if (requestId === nearbyRequestId) {
            nearbyButton.disabled = false;
        }
    }
}

// Search when the user clicks the nearby facilities button
nearbyButton.addEventListener("click", loadNearbyFacilities);

// Clear outdated results when the selected sport changes
sportSelect.addEventListener("change", function () {

    nearbyRequestId++;

    nearbyFacilityList.replaceChildren();

    nearbyButton.disabled = false;

    nearbyMessage.textContent =
        "Click the button to find nearby sports facilities.";
});