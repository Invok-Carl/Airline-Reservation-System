
document.addEventListener("DOMContentLoaded", () => {

    const API_BASE = "/api/reservations";

    const elements = {
        listSection: document.getElementById("reservation-list-section"),
        detailsSection: document.getElementById("reservation-details-section"),

        reservationList: document.getElementById("reservation-list"),
        listMessage: document.getElementById("list-message"),
        loading: document.getElementById("reservations-loading"),
        emptyState: document.getElementById("empty-state"),
        refreshButton: document.getElementById("refresh-button"),

        backButton: document.getElementById("back-button"),
        detailsLoading: document.getElementById("details-loading"),
        detailsMessage: document.getElementById("details-message"),
        detailContent: document.getElementById("reservation-detail-content"),

        bookingReferenceHeading:
            document.getElementById("details-booking-reference"),

        detailReference: document.getElementById("detail-reference"),
        detailDate: document.getElementById("detail-date"),
        detailStatus: document.getElementById("detail-status"),
        detailTotal: document.getElementById("detail-total"),
        detailSegments: document.getElementById("detail-segments"),

        cancelButton:
            document.getElementById("cancel-reservation-button"),

        addSegmentSection:
            document.getElementById("add-segment-section"),

        addSegmentMessage:
            document.getElementById("add-segment-message"),

        addSegmentPassenger:
            document.getElementById("add-segment-passenger"),

        addSegmentFlight:
            document.getElementById("add-segment-flight"),

        addSegmentSeat:
            document.getElementById("add-segment-seat"),

        loadAddSegmentSeatsButton:
            document.getElementById("load-add-segment-seats"),

        confirmAddSegmentButton:
            document.getElementById("confirm-add-segment"),

        addSegmentSeatSection:
            document.getElementById("add-segment-seat-section"),

        addSegmentLoading:
            document.getElementById("add-segment-loading")
    };

    let reservations = [];
    let currentReservation = null;

    initialize();

    // --------------------------------------------------
    // Initialization
    // --------------------------------------------------

    function initialize() {
        elements.refreshButton?.addEventListener(
            "click",
            loadReservations
        );

        elements.backButton?.addEventListener(
            "click",
            showReservationList
        );

        elements.cancelButton?.addEventListener(
            "click",
            cancelReservation
        );
        elements.loadAddSegmentSeatsButton?.addEventListener(
            "click",
            loadSeatsForNewSegment
        );

        elements.confirmAddSegmentButton?.addEventListener(
            "click",
            addSegment
        );

        loadReservations();
    }

    // --------------------------------------------------
    // API helper
    // --------------------------------------------------

    async function apiRequest(url, options = {}) {

        const response = await fetch(url, {
            ...options,
            credentials: "same-origin",
            headers: {
                ...(options.body ? {
                    "Content-Type": "application/json"
                } : {}),
                ...options.headers
            }
        });

        const responseText = await response.text();

        let data = null;

        if (responseText) {
            try {
                data = JSON.parse(responseText);
            } catch {
                data = responseText;
            }
        }

        if (!response.ok) {
            const message =
                typeof data === "object" && data !== null
                    ? data.error || data.message
                    : data;

            throw new Error(
                message || `Request failed (${response.status}).`
            );
        }

        return data;
    }

    // --------------------------------------------------
    // Utility functions
    // --------------------------------------------------

    function showMessage(element, message, type = "info") {
        if (!element) return;

        element.textContent = message;
        element.className = `message ${type}`;
        element.classList.remove("hidden");
    }

    function clearMessage(element) {
        if (!element) return;

        element.textContent = "";
        element.classList.add("hidden");
    }

    function setLoading(element, loading) {
        element?.classList.toggle("hidden", !loading);
    }

    function getReservationId(reservation) {
        return Number(
            reservation.reservationId ?? reservation.reservation_id
        );
    }

    function getSegments(reservation) {
        return reservation.segments ?? [];
    }

    function getStatus(reservation) {
        return String(reservation.status ?? "UNKNOWN").toUpperCase();
    }

    // --------------------------------------------------
    // Add segment: load passengers and flights
    // --------------------------------------------------

    async function initializeAddSegmentForm() {

        elements.addSegmentPassenger.innerHTML =
            '<option value="">Select passenger</option>';

        elements.addSegmentFlight.innerHTML =
            '<option value="">Select flight</option>';

        try {
            const [passengerData, flightData] = await Promise.all([
                apiRequest("/api/passengers"),
                apiRequest("/api/flights")
            ]);

            const passengers = Array.isArray(passengerData)
                ? passengerData
                : passengerData?.passengers ?? [];

            const flights = Array.isArray(flightData)
                ? flightData
                : flightData?.flights ?? [];

            passengers.forEach(passenger => {

                const option = document.createElement("option");

                option.value =
                    passenger.passengerId ?? passenger.passenger_id;

                option.textContent =
                    `${passenger.firstName ?? passenger.first_name} ` +
                    `${passenger.lastName ?? passenger.last_name}`;

                elements.addSegmentPassenger.appendChild(option);
            });

            flights.forEach(flight => {

                const option = document.createElement("option");

                option.value = flight.flightId ?? flight.flight_id;

                option.textContent =
                    `Flight ${option.value}: ` +
                    `${flight.departureAirport ?? flight.departure_airport} → ` +
                    `${flight.arrivalAirport ?? flight.arrival_airport}`;

                elements.addSegmentFlight.appendChild(option);
            });

        } catch (error) {
            showMessage(
                elements.addSegmentMessage,
                error.message || "Could not load passengers and flights.",
                "error"
            );
        }
    }


    // --------------------------------------------------
    // Load seats for the selected flight
    // --------------------------------------------------

    async function loadSeatsForNewSegment() {

        clearMessage(elements.addSegmentMessage);

        const flightId = Number(elements.addSegmentFlight.value);

        if (!flightId) {
            showMessage(
                elements.addSegmentMessage,
                "Select a flight first.",
                "error"
            );
            return;
        }

        setLoading(elements.addSegmentLoading, true);

        elements.loadAddSegmentSeatsButton.disabled = true;

        try {
            const data = await apiRequest(
                `/api/flights/${flightId}/available-seats`
            );

            const seats = Array.isArray(data)
                ? data
                : data?.availableSeats ?? data?.available_seats ?? [];

            elements.addSegmentSeat.innerHTML =
                '<option value="">Select seat</option>';

            seats.forEach(seat => {

                const seatId = seat.seatId ?? seat.seat_id;

                const option = document.createElement("option");

                option.value = seatId;

                option.textContent =
                    seat.seatNumber ?? seat.seat_number ?? `Seat ${seatId}`;

                elements.addSegmentSeat.appendChild(option);
            });

            if (seats.length === 0) {
                showMessage(
                    elements.addSegmentMessage,
                    "No available seats for this flight.",
                    "error"
                );

                elements.addSegmentSeatSection.classList.add("hidden");
                return;
            }

            elements.addSegmentSeatSection.classList.remove("hidden");

        } catch (error) {
            showMessage(
                elements.addSegmentMessage,
                error.message || "Could not load available seats.",
                "error"
            );

        } finally {
            setLoading(elements.addSegmentLoading, false);
            elements.loadAddSegmentSeatsButton.disabled = false;
        }
    }


    // --------------------------------------------------
    // Add segment to existing reservation
    // --------------------------------------------------

    async function addSegment() {

        if (!currentReservation) return;

        const reservationId = getReservationId(currentReservation);

        const passengerId = Number(
            elements.addSegmentPassenger.value
        );

        const flightId = Number(
            elements.addSegmentFlight.value
        );

        const seatId = Number(
            elements.addSegmentSeat.value
        );

        if (!passengerId || !flightId || !seatId) {
            showMessage(
                elements.addSegmentMessage,
                "Select a passenger, flight and seat.",
                "error"
            );
            return;
        }

        const confirmed = window.confirm(
            "Add this booking segment to your reservation?"
        );

        if (!confirmed) return;

        elements.confirmAddSegmentButton.disabled = true;

        try {

            const response = await apiRequest(
                `${API_BASE}/${reservationId}/segments`,
                {
                    method: "POST",
                    body: JSON.stringify({
                        passenger_id: passengerId,
                        flight_id: flightId,
                        seat_id: seatId
                    })
                }
            );

            showMessage(
                elements.addSegmentMessage,
                response?.message || "Segment added successfully.",
                "success"
            );

            // Refresh the reservation so its segments and total are current.
            await openReservation(reservationId);

            await loadReservations();

            // Keep the details page visible after refreshing.
            elements.listSection.classList.add("hidden");
            elements.detailsSection.classList.add("active");

        } catch (error) {

            showMessage(
                elements.addSegmentMessage,
                error.message || "Could not add booking segment.",
                "error"
            );

        } finally {
            elements.confirmAddSegmentButton.disabled = false;
        }
    }


    function formatDate(value) {
        if (!value) return "Unavailable";

        const date = new Date(value);

        if (Number.isNaN(date.getTime())) {
            return value;
        }

        return date.toLocaleDateString();
    }

    function formatAmount(value) {
        if (value === null || value === undefined) {
            return "Unavailable";
        }

        const amount = Number(value);

        return Number.isFinite(amount)
            ? amount.toFixed(2)
            : value;
    }

    function createElement(tag, className, text) {
        const element = document.createElement(tag);

        if (className) {
            element.className = className;
        }

        if (text !== undefined) {
            element.textContent = text;
        }

        return element;
    }

    // --------------------------------------------------
    // Load reservations
    // --------------------------------------------------

    async function loadReservations() {

        clearMessage(elements.listMessage);

        setLoading(elements.loading, true);

        elements.reservationList.innerHTML = "";
        elements.emptyState.classList.add("hidden");

        if (elements.refreshButton) {
            elements.refreshButton.disabled = true;
        }

        try {
            const data = await apiRequest(API_BASE);

            reservations = Array.isArray(data)
                ? data
                : data?.reservations ?? [];

            renderReservations();

        } catch (error) {
            console.error("Failed to load reservations:", error);

            showMessage(
                elements.listMessage,
                error.message || "Could not load reservations.",
                "error"
            );

        } finally {
            setLoading(elements.loading, false);

            if (elements.refreshButton) {
                elements.refreshButton.disabled = false;
            }
        }
    }

    // --------------------------------------------------
    // Render reservation list
    // --------------------------------------------------

    function renderReservations() {

        const container = elements.reservationList;

        container.innerHTML = "";

        if (reservations.length === 0) {
            elements.emptyState.classList.remove("hidden");
            return;
        }

        elements.emptyState.classList.add("hidden");

        reservations.forEach(reservation => {

            const reservationId = getReservationId(reservation);
            const status = getStatus(reservation);

            const card = createElement(
                "article",
                "reservation-card"
            );

            const header = createElement(
                "div",
                "reservation-card-header"
            );

            const headingContainer = createElement("div");

            const heading = createElement(
                "h3",
                "",
                `Booking ${reservation.bookingReference ?? reservationId}`
            );

            const date = createElement(
                "p",
                "",
                `Date: ${formatDate(reservation.reservationDate)}`
            );

            headingContainer.append(heading, date);

            const statusBadge = createElement(
                "span",
                `status status-${status.toLowerCase()}`,
                status
            );

            header.append(headingContainer, statusBadge);

            const metadata = createElement(
                "div",
                "reservation-meta"
            );

            const segments = getSegments(reservation);

            metadata.append(
                createMetaItem(
                    "Reservation ID",
                    reservationId
                ),
                createMetaItem(
                    "Booking segments",
                    segments.length
                ),
                createMetaItem(
                    "Total amount",
                    formatAmount(reservation.totalAmount)
                )
            );

            const footer = createElement(
                "div",
                "reservation-card-footer"
            );

            const actions = createElement(
                "div",
                "reservation-actions"
            );

            const viewButton = createElement(
                "button",
                "view-button",
                "View Details"
            );

            viewButton.type = "button";

            viewButton.addEventListener("click", () => {
                openReservation(reservationId);
            });

            actions.appendChild(viewButton);

            if (status === "PENDING" || status === "CONFIRMED") {

                const cancelButton = createElement(
                    "button",
                    "cancel-button",
                    "Cancel Reservation"
                );

                cancelButton.type = "button";

                cancelButton.addEventListener("click", () => {
                    cancelReservation(reservationId);
                });

                actions.appendChild(cancelButton);
            }

            footer.appendChild(actions);

            card.append(header, metadata, footer);

            container.appendChild(card);
        });
    }

    function createMetaItem(label, value) {

        const item = createElement("div", "meta-item");

        const labelElement = createElement(
            "span",
            "meta-label",
            label
        );

        const valueElement = createElement(
            "span",
            "meta-value",
            value
        );

        item.append(labelElement, valueElement);

        return item;
    }

    // --------------------------------------------------
    // View reservation details
    // --------------------------------------------------

    async function openReservation(reservationId) {

        clearMessage(elements.detailsMessage);

        elements.listSection.classList.add("hidden");
        elements.detailsSection.classList.add("active");

        elements.detailContent.classList.add("hidden");

        setLoading(elements.detailsLoading, true);

        currentReservation = null;

        try {
            const reservation = await apiRequest(
                `${API_BASE}/${reservationId}`
            );

            currentReservation = reservation;

            renderReservationDetails(reservation);

            elements.detailContent.classList.remove("hidden");

        } catch (error) {
            console.error("Failed to load reservation:", error);

            showMessage(
                elements.detailsMessage,
                error.message || "Could not load reservation details.",
                "error"
            );

        } finally {
            setLoading(elements.detailsLoading, false);
        }
    }

    function renderReservationDetails(reservation) {

        const status = getStatus(reservation);

        const reference = reservation.bookingReference ?? "Unavailable";

        elements.bookingReferenceHeading.textContent =
            `Booking Reference: ${reference}`;

        elements.detailReference.textContent = reference;

        elements.detailDate.textContent =
            formatDate(reservation.reservationDate);

        elements.detailStatus.textContent = status;

        elements.detailTotal.textContent =
            formatAmount(reservation.totalAmount);

        renderSegments(reservation);

        // Cancellation is allowed for pending and confirmed reservations.
        elements.cancelButton.classList.toggle(
            "hidden",
            status !== "PENDING" && status !== "CONFIRMED"
        );
        const canEdit = status === "PENDING";

        elements.addSegmentSection.classList.toggle(
            "hidden",
            !canEdit
        );

        if (canEdit) {
            initializeAddSegmentForm();
        }
    }

    // --------------------------------------------------
    // Render booking segments
    // --------------------------------------------------

    function renderSegments(reservation) {

        const container = elements.detailSegments;

        container.innerHTML = "";

        const segments = getSegments(reservation);

        if (segments.length === 0) {
            container.textContent =
                "No booking segments found.";

            return;
        }

        segments.forEach(segment => {

            const card = createElement(
                "div",
                "segment-card"
            );

            const heading = createElement(
                "h4",
                "",
                `Segment ${segment.segmentId ?? segment.segment_id}`
            );

            const info = createElement(
                "div",
                "segment-info"
            );

            info.append(
                createMetaItem(
                    "Passenger ID",
                    segment.passengerId ?? segment.passenger_id
                ),
                createMetaItem(
                    "Flight ID",
                    segment.flightId ?? segment.flight_id
                ),
                createMetaItem(
                    "Seat ID",
                    segment.seatId ?? segment.seat_id
                ),
                createMetaItem(
                    "Fare ID",
                    segment.fareId ?? segment.fare_id
                )
            );

            card.append(heading, info);

            // Only pending reservations can have segments removed.
            if (getStatus(reservation) === "PENDING" &&
                segments.length > 1) {

                const removeButton = createElement(
                    "button",
                    "segment-remove-button",
                    "Remove Segment"
                );

                removeButton.type = "button";

                removeButton.addEventListener("click", () => {

                    const segmentId = Number(
                        segment.segmentId ?? segment.segment_id
                    );

                    removeSegment(
                        getReservationId(reservation),
                        segmentId
                    );
                });

                card.appendChild(removeButton);
            }

            container.appendChild(card);
        });
    }

    // --------------------------------------------------
    // Remove a segment
    // --------------------------------------------------

    async function removeSegment(reservationId, segmentId) {

        const confirmed = window.confirm(
            "Are you sure you want to remove this booking segment?"
        );

        if (!confirmed) return;

        clearMessage(elements.detailsMessage);

        try {
            await apiRequest(
                `${API_BASE}/${reservationId}/segments/${segmentId}`,
                {
                    method: "DELETE"
                }
            );

            showMessage(
                elements.detailsMessage,
                "Booking segment removed successfully.",
                "success"
            );

            // Reload details and list to get the updated total and segments.
            await openReservation(reservationId);
            await loadReservations();

            // Return to details after refreshing the list.
            elements.listSection.classList.add("hidden");
            elements.detailsSection.classList.add("active");

        } catch (error) {
            console.error("Failed to remove segment:", error);

            showMessage(
                elements.detailsMessage,
                error.message || "Could not remove booking segment.",
                "error"
            );
        }
    }

    // --------------------------------------------------
    // Cancel reservation
    // --------------------------------------------------

    async function cancelReservation(reservationId = null) {

        const targetId = reservationId ??
            (currentReservation
                ? getReservationId(currentReservation)
                : null);

        if (!targetId) return;

        const confirmed = window.confirm(
            "Are you sure you want to cancel this reservation? " +
            "This action cannot be undone."
        );

        if (!confirmed) return;

        clearMessage(
            currentReservation
                ? elements.detailsMessage
                : elements.listMessage
        );

        try {
            await apiRequest(
                `${API_BASE}/${targetId}/cancel`,
                {
                    method: "PATCH"
                }
            );

            if (currentReservation &&
                getReservationId(currentReservation) === targetId) {

                showMessage(
                    elements.detailsMessage,
                    "Reservation cancelled successfully.",
                    "success"
                );
            } else {
                showMessage(
                    elements.listMessage,
                    "Reservation cancelled successfully.",
                    "success"
                );
            }

            await loadReservations();

            if (currentReservation &&
                getReservationId(currentReservation) === targetId) {

                await openReservation(targetId);
            }

        } catch (error) {
            console.error("Failed to cancel reservation:", error);

            showMessage(
                currentReservation
                    ? elements.detailsMessage
                    : elements.listMessage,
                error.message || "Could not cancel reservation.",
                "error"
            );
        }
    }

    // --------------------------------------------------
    // Navigation
    // --------------------------------------------------

    function showReservationList() {

        currentReservation = null;

        elements.detailsSection.classList.remove("active");
        elements.listSection.classList.remove("hidden");

        clearMessage(elements.detailsMessage);
    }

});
