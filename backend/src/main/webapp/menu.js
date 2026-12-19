(() => {
  const menuTabs = document.querySelector(".menu-tabs");
  const tabLinks = [...document.querySelectorAll("[data-menu-tab]")];
  const dinnerSection = document.getElementById("dinner-menu");
  const railLinks = [...document.querySelectorAll("[data-rail-link]")];
  const railSections = [...document.querySelectorAll("#lunch-menu, #dinner-menu, #entertainment, #booking")];
  const menuToggle = document.querySelector(".menu-toggle");
  const siteNavigation = document.getElementById("site-navigation");
  const eventNavigation = document.querySelector(".event-navigation");
  const eventButtons = [...document.querySelectorAll("[data-event-index]")];
  const entertainmentTitle = document.querySelector(".entertainment-title");
  const eventName = document.getElementById("event-name");
  const eventDate = document.getElementById("event-date");
  const eventImagePlaceholder = document.getElementById("event-image-placeholder");
  const eventImage = document.getElementById("event-image");
  const eventAverageRating = document.getElementById("event-average-rating");
  const eventDetails = document.getElementById("event-details");
  const reviewDetails = document.getElementById("review-details");
  const musicReviewHeading = document.getElementById("music-review-heading");
  const musicReviewRating = document.getElementById("review-rating");
  const musicReviewList = document.getElementById("music-review-list");
  const foodReviewAverage = document.getElementById("food-review-average");
  const foodReviewList = document.getElementById("food-review-list");
  const showReview = document.getElementById("show-review");
  const hideReview = document.getElementById("hide-review");
  const bookingProgress = document.querySelector(".booking-progress");
  const bookingSteps = [...document.querySelectorAll("[data-booking-step]")];
  const bookingBack = document.getElementById("booking-back");
  const bookingNext = document.getElementById("booking-next");
  const guestCount = document.getElementById("guest-count");
  const decreaseGuests = document.getElementById("decrease-guests");
  const increaseGuests = document.getElementById("increase-guests");
  const calendarDays = document.getElementById("calendar-days");
  const calendarMonth = document.getElementById("calendar-month");
  const calendarPrev = document.getElementById("calendar-prev");
  const calendarNext = document.getElementById("calendar-next");
  const bookingName = document.getElementById("booking-name");
  const timePicker = document.getElementById("time-picker");
  const timeButtons = [...document.querySelectorAll(".time-options button")];
  const chooseDateHint = document.getElementById("choose-date-hint");
  const contactButtons = [...document.querySelectorAll("[data-contact-method]")];
  const contactInput = document.getElementById("contact-input");
  const contactLabel = document.getElementById("contact-label");
  const confirmationHint = document.getElementById("confirmation-hint");
  const bookingSummary = document.getElementById("booking-summary");
  const bookingResult = document.getElementById("booking-result");
  const eventSlots = [null, null, null];
  const performanceReviewCache = new Map();
  let selectedEvent = 1;
  let showingReview = false;
  let bookingStep = 1;
  let guests = 2;
  let selectedDate = "";
  let selectedTime = "";
  let calendarOffset = 0;
  let bookingSending = false;
  let bookingDone = false;
  const BOOKING_MONTHS_AHEAD = 6;

  eventImage.addEventListener("error", () => {
    eventImage.hidden = true;
    eventImagePlaceholder.hidden = false;
    eventImagePlaceholder.setAttribute("aria-label", "Bandbilden kunde inte laddas");
  });

  function setActiveMenu(menu) {
    menuTabs.dataset.active = menu;
    tabLinks.forEach((link) => {
      const active = link.dataset.menuTab === menu;
      link.classList.toggle("is-active", active);
      if (active) {
        link.setAttribute("aria-current", "true");
      } else {
        link.removeAttribute("aria-current");
      }
    });
  }

  function localDateKey(date) {
    return date.getFullYear() + "-" + String(date.getMonth() + 1).padStart(2, "0")
      + "-" + String(date.getDate()).padStart(2, "0");
  }

  async function requestPublic(url) {
    const response = await fetch(url, { headers: { "Accept": "application/json" } });
    const data = await response.json().catch(() => ({}));
    if (!response.ok) {
      throw new Error(data.error || "Gästernas omdömen kunde inte hämtas.");
    }
    return data;
  }

  function setListMessage(container, text) {
    container.replaceChildren();
    const message = document.createElement("p");
    message.className = "guest-review-empty";
    message.textContent = text;
    container.appendChild(message);
  }

  function renderGuestReviews(container, reviews) {
    container.replaceChildren();
    const latest = Array.isArray(reviews) ? reviews.slice(0, 3) : [];
    if (latest.length === 0) {
      setListMessage(container, "Inga recensioner ännu.");
      return;
    }

    latest.forEach((review) => {
      const card = document.createElement("article");
      card.className = "guest-review";

      const stars = document.createElement("p");
      stars.className = "guest-review-stars";
      stars.textContent = "★".repeat(Number(review.rating) || 0)
        + "☆".repeat(Math.max(0, 5 - (Number(review.rating) || 0)));
      stars.setAttribute("aria-label", (Number(review.rating) || 0) + " av 5 stjärnor");
      card.appendChild(stars);

      const author = document.createElement("p");
      author.className = "guest-review-author";
      const date = review.createdAt ? String(review.createdAt).slice(0, 10) : "";
      author.textContent = (review.guestName || "Gäst") + (date ? " · " + date : "");
      card.appendChild(author);

      if (review.comment) {
        const quote = document.createElement("p");
        quote.className = "guest-review-comment";
        quote.textContent = review.comment;
        card.appendChild(quote);
      }

      if (review.imagePath) {
        const image = document.createElement("img");
        image.className = "guest-review-image";
        image.src = review.imagePath;
        image.alt = "Bild som bifogats till recensionen";
        image.loading = "lazy";
        card.appendChild(image);
      }
      container.appendChild(card);
    });
  }

  function formatPerformanceDate(value) {
    if (!value) return "";
    const parts = String(value).split("T");
    const dateParts = parts[0].split("-").map(Number);
    const date = new Date(dateParts[0], dateParts[1] - 1, dateParts[2]);
    const formattedDate = new Intl.DateTimeFormat("sv-SE", {
      day: "numeric",
      month: "long"
    }).format(date);
    const time = parts[1] ? parts[1].slice(0, 5) : "";
    return formattedDate + (time ? " · " + time : "");
  }

  function musicAverageText(event) {
    const count = Number(event.reviewCount) || 0;
    if (!count || event.averageRating == null) return "Inga recensioner ännu · 0 recensioner";
    const average = Number(event.averageRating).toLocaleString("sv-SE", {
      minimumFractionDigits: 1,
      maximumFractionDigits: 1
    });
    return "Snitt " + average + " av 5 · " + count + (count === 1 ? " recension" : " recensioner");
  }

  async function loadMusicReviews(event) {
    const cached = performanceReviewCache.get(String(event.id));
    if (cached) {
      renderGuestReviews(musicReviewList, cached);
      return;
    }

    setListMessage(musicReviewList, "Hämtar recensioner …");
    try {
      const reviews = await requestPublic("api/public/performances/" + encodeURIComponent(event.id) + "/reviews");
      const list = Array.isArray(reviews) ? reviews : [];
      performanceReviewCache.set(String(event.id), list);
      renderGuestReviews(musicReviewList, list);
    } catch (error) {
      setListMessage(musicReviewList, error.message || "Recensionerna kunde inte hämtas.");
    }
  }

  async function loadPerformances() {
    const today = new Date();
    today.setHours(0, 0, 0, 0);
    const from = new Date(today);
    from.setDate(from.getDate() - 30);
    const to = new Date(today);
    to.setDate(to.getDate() + 60);
    const query = new URLSearchParams({ from: localDateKey(from), to: localDateKey(to) });

    try {
      const response = await requestPublic("api/public/performances?" + query.toString());
      const list = (Array.isArray(response) ? response : [])
        .slice()
        .sort((left, right) => String(left.startsAt).localeCompare(String(right.startsAt)));
      const todayKey = localDateKey(today);
      const previous = list.filter((event) => String(event.startsAt).slice(0, 10) < todayKey);
      const todayEvents = list.filter((event) => String(event.startsAt).slice(0, 10) === todayKey);
      const next = list.filter((event) => String(event.startsAt).slice(0, 10) > todayKey);
      eventSlots[0] = previous.length ? previous[previous.length - 1] : null;
      eventSlots[1] = todayEvents.length ? todayEvents[0] : null;
      eventSlots[2] = next.length ? next[0] : null;
      selectedEvent = eventSlots[1] ? 1 : eventSlots[2] ? 2 : 0;
      renderEvent();
    } catch (error) {
      eventSlots.fill(null);
      renderEvent();
      eventAverageRating.hidden = false;
      eventAverageRating.textContent = error.message || "Uppträdandena kunde inte hämtas.";
    }
  }

  async function loadFoodReviews() {
    setListMessage(foodReviewList, "Hämtar recensioner …");
    try {
      const reviews = await requestPublic("api/public/reviews?type=FOOD");
      const list = Array.isArray(reviews) ? reviews : [];
      if (list.length === 0) {
        foodReviewAverage.textContent = "Inga matrecensioner ännu.";
      } else {
        const average = list.reduce((sum, item) => sum + Number(item.rating || 0), 0) / list.length;
        foodReviewAverage.textContent = "Snitt " + average.toLocaleString("sv-SE", {
          minimumFractionDigits: 1,
          maximumFractionDigits: 1
        }) + " av 5 · " + list.length + (list.length === 1 ? " recension" : " recensioner");
      }
      renderGuestReviews(foodReviewList, list);
    } catch (error) {
      foodReviewAverage.textContent = error.message || "Matrecensionerna kunde inte hämtas.";
      setListMessage(foodReviewList, "Försök igen lite senare.");
    }
  }

  function renderEvent() {
    const event = eventSlots[selectedEvent];
    // API:t anger lokal speltid i Sverige, även när besökaren är utomlands.
    const now = new Date().toLocaleString("sv-SE", { timeZone: "Europe/Stockholm" }).replace(" ", "T");
    const started = event && event.startsAt <= now;
    const hasReviews = started && Number(event.reviewCount) > 0;
    if (!hasReviews) showingReview = false;
    const titles = ["FÖREGÅENDE UPPTRÄDANDE", "DAGENS LIVEBAND", "KOMMANDE UPPTRÄDANDE"];
    entertainmentTitle.textContent = showingReview ? "GÄSTERNAS RECENSIONER" : titles[selectedEvent];
    eventName.textContent = event ? event.bandName : "Inget uppträdande hittades";
    eventDate.textContent = event ? formatPerformanceDate(event.startsAt) : "Nya spelningar visas här när de lagts in.";
    eventAverageRating.hidden = !started || showingReview;
    eventAverageRating.textContent = started ? musicAverageText(event) : "";
    eventImage.hidden = !event || !event.imagePath;
    eventImagePlaceholder.hidden = Boolean(event && event.imagePath);
    eventImagePlaceholder.setAttribute("aria-label", event ? "Bild saknas för " + event.bandName : "Ingen uppträdandebild");
    if (event && event.imagePath) {
      eventImage.src = event.imagePath;
      eventImage.alt = event.bandName + " uppträder på Antons Skafferi";
    } else {
      eventImage.removeAttribute("src");
      eventImage.alt = "";
    }
    eventDetails.hidden = showingReview;
    reviewDetails.hidden = !showingReview;
    showReview.hidden = !hasReviews || showingReview;
    eventNavigation.hidden = false;

    eventButtons.forEach((button) => {
      const index = Number(button.dataset.eventIndex);
      const active = index === selectedEvent;
      button.disabled = !eventSlots[index];
      if (active) {
        button.setAttribute("aria-current", "true");
      } else {
        button.removeAttribute("aria-current");
      }
    });

    if (started) {
      musicReviewHeading.textContent = "Recensioner · " + event.bandName;
      musicReviewRating.textContent = musicAverageText(event);
      if (showingReview) loadMusicReviews(event);
    } else {
      musicReviewHeading.textContent = "Gästernas recensioner";
      musicReviewRating.textContent = "";
      setListMessage(musicReviewList, "Det finns inga uppträdanden att visa.");
    }
  }

  function updateBooking() {
    guestCount.textContent = String(guests);
    decreaseGuests.disabled = guests <= 1;
    increaseGuests.disabled = guests >= 10;
    bookingProgress.dataset.currentStep = String(bookingStep);
    bookingSteps.forEach((step) => {
      step.hidden = Number(step.dataset.bookingStep) !== bookingStep;
    });
    bookingBack.hidden = bookingStep === 1;
    bookingNext.textContent = bookingDone ? "BOKAD ✓" : bookingStep === 3 ? "BEKRÄFTA BOKNING" : "FORTSÄTT";
    if (bookingDone) bookingBack.hidden = true;
    bookingNext.disabled = bookingStep === 2
      ? !selectedDate || !selectedTime
      : bookingStep === 3
        ? bookingDone || bookingSending || !contactInput.checkValidity() || !bookingName.value.trim()
        : false;

    bookingProgress.querySelectorAll("[data-progress-step]").forEach((item) => {
      const step = Number(item.dataset.progressStep);
      if (step < bookingStep) {
        item.dataset.complete = "true";
      } else {
        delete item.dataset.complete;
      }
      if (step === bookingStep) {
        item.setAttribute("aria-current", "step");
      } else {
        item.removeAttribute("aria-current");
      }
    });

    if (bookingStep === 3) {
      const formattedDate = selectedDate
        ? new Intl.DateTimeFormat("sv-SE", { day: "numeric", month: "long", year: "numeric" })
          .format(new Date(`${selectedDate}T12:00:00`))
        : "";
      bookingSummary.textContent = `${guests} gäster · ${formattedDate} · ${selectedTime}`;
    }
  }

  function selectContactMethod(method) {
    contactButtons.forEach((button) => {
      button.setAttribute("aria-pressed", String(button.dataset.contactMethod === method));
    });
    contactInput.type = method === "email" ? "email" : "tel";
    contactInput.autocomplete = method === "email" ? "email" : "tel";
    contactInput.placeholder = method === "email" ? "Din mejladress" : "Ditt telefonnummer";
    contactInput.value = "";
    contactInput.setCustomValidity("");
    contactLabel.textContent = method === "email" ? "Din mejladress" : "Ditt telefonnummer";
    confirmationHint.textContent = method === "email"
      ? "Bekräftelse skickas via mejl"
      : "SMS simuleras. Inget SMS skickas.";
    updateBooking();
  }

  function updateOnScroll() {
    const dinnerTop = dinnerSection.getBoundingClientRect().top;
    setActiveMenu(dinnerTop <= window.innerHeight * 0.42 ? "dinner" : "lunch");

    const activeSection = [...railSections].reverse().find(
      (section) => section.getBoundingClientRect().top <= window.innerHeight * 0.42
    );
    if (activeSection) {
      railLinks.forEach((link) => {
        const active = link.dataset.railLink === activeSection.id;
        link.classList.toggle("is-active", active);
        if (active) {
          link.setAttribute("aria-current", "location");
        } else {
          link.removeAttribute("aria-current");
        }
      });
    }
  }

  let scrollScheduled = false;
  window.addEventListener("scroll", () => {
    if (!scrollScheduled) {
      window.requestAnimationFrame(() => {
        updateOnScroll();
        scrollScheduled = false;
      });
      scrollScheduled = true;
    }
  }, { passive: true });

  tabLinks.forEach((link) => {
    link.addEventListener("click", () => setActiveMenu(link.dataset.menuTab));
  });

  eventButtons.forEach((button) => {
    button.addEventListener("click", () => {
      selectedEvent = Number(button.dataset.eventIndex);
      showingReview = false;
      renderEvent();
    });
  });

  showReview.addEventListener("click", () => {
    showingReview = true;
    renderEvent();
  });

  hideReview.addEventListener("click", () => {
    showingReview = false;
    renderEvent();
    showReview.focus();
  });

  decreaseGuests.addEventListener("click", () => {
    guests = Math.max(1, guests - 1);
    updateBooking();
  });

  increaseGuests.addEventListener("click", () => {
    guests = Math.min(10, guests + 1);
    updateBooking();
  });

  function renderCalendar() {
    const today = new Date();
    today.setHours(0, 0, 0, 0);
    const lastDay = new Date(today);
    lastDay.setMonth(lastDay.getMonth() + BOOKING_MONTHS_AHEAD);
    const first = new Date(today.getFullYear(), today.getMonth() + calendarOffset, 1);
    const daysInMonth = new Date(first.getFullYear(), first.getMonth() + 1, 0).getDate();

    calendarMonth.textContent = new Intl.DateTimeFormat("sv-SE", { month: "long", year: "numeric" }).format(first);
    calendarPrev.disabled = calendarOffset <= 0;
    calendarNext.disabled = calendarOffset >= BOOKING_MONTHS_AHEAD;

    const cells = [];
    const leadingEmpty = (first.getDay() + 6) % 7; // måndag först
    for (let i = 0; i < leadingEmpty; i++) {
      const empty = document.createElement("span");
      empty.className = "calendar-empty";
      cells.push(empty);
    }
    for (let day = 1; day <= daysInMonth; day++) {
      const date = new Date(first.getFullYear(), first.getMonth(), day);
      const key = localDateKey(date);
      const button = document.createElement("button");
      button.type = "button";
      button.textContent = String(day);
      button.dataset.date = key;
      const bookable = date >= today && date <= lastDay;
      if (!bookable) {
        button.disabled = true;
        button.classList.add("is-full");
        button.setAttribute("aria-label", day + " " + calendarMonth.textContent + ", går inte att boka");
      }
      button.setAttribute("aria-pressed", String(key === selectedDate));
      cells.push(button);
    }
    calendarDays.replaceChildren(...cells);
  }

  calendarDays.addEventListener("click", (event) => {
    const button = event.target.closest("button[data-date]");
    if (!button || button.disabled) return;
    selectedDate = button.dataset.date;
    selectedTime = "";
    calendarDays.querySelectorAll("button[data-date]").forEach((dateButton) => {
      dateButton.setAttribute("aria-pressed", String(dateButton === button));
    });
    timeButtons.forEach((timeButton) => timeButton.removeAttribute("aria-pressed"));
    timePicker.hidden = false;
    chooseDateHint.hidden = true;
    updateBooking();
  });

  calendarPrev.addEventListener("click", () => {
    calendarOffset = Math.max(0, calendarOffset - 1);
    renderCalendar();
  });

  calendarNext.addEventListener("click", () => {
    calendarOffset = Math.min(BOOKING_MONTHS_AHEAD, calendarOffset + 1);
    renderCalendar();
  });

  renderCalendar();

  timeButtons.forEach((button) => {
    button.addEventListener("click", () => {
      selectedTime = button.textContent.trim();
      timeButtons.forEach((timeButton) => {
        timeButton.setAttribute("aria-pressed", String(timeButton === button));
      });
      updateBooking();
    });
  });

  contactButtons.forEach((button) => {
    button.addEventListener("click", () => selectContactMethod(button.dataset.contactMethod));
  });

  contactInput.addEventListener("input", updateBooking);
  bookingName.addEventListener("input", updateBooking);

  function showBookingResult(text, isError) {
    bookingResult.textContent = text;
    bookingResult.classList.toggle("is-error", Boolean(isError));
    bookingResult.hidden = false;
  }

  bookingBack.addEventListener("click", () => {
    if (bookingStep > 1) {
      bookingStep -= 1;
      bookingResult.hidden = true;
      updateBooking();
    }
  });

  bookingNext.addEventListener("click", async () => {
    if (bookingStep < 3) {
      bookingStep += 1;
      updateBooking();
      return;
    }
    if (!bookingName.reportValidity() || !contactInput.reportValidity()) {
      return;
    }
    const byEmail = contactInput.type === "email";
    const contact = contactInput.value.trim();
    bookingSending = true;
    updateBooking();
    try {
      const response = await fetch("api/bokningar", {
        method: "POST",
        headers: { "Content-Type": "application/json", "Accept": "application/json" },
        body: JSON.stringify({
          namn: bookingName.value.trim(),
          epost: byEmail ? contact : null,
          telefon: byEmail ? null : contact,
          datum: selectedDate,
          tid: selectedTime,
          antal: guests
        })
      });
      const data = await response.json().catch(() => ({}));
      if (!response.ok) {
        throw new Error(data.message || "Bokningen kunde inte skickas. Försök igen eller ring oss.");
      }
      bookingDone = true;
      confirmationHint.hidden = true;
      showBookingResult("Tack " + data.namn + "! Ditt bord för " + data.antal + " är bokat "
        + data.datum + " kl. " + data.tid + ".", false);
      bookingNext.textContent = "BOKAD ✓";
      bookingNext.disabled = true;
      bookingBack.hidden = true;
      return;
    } catch (e) {
      showBookingResult(e.message || "Bokningen kunde inte skickas.", true);
    } finally {
      bookingSending = false;
    }
    updateBooking();
  });

  menuToggle.addEventListener("click", () => {
    const isExpanded = menuToggle.getAttribute("aria-expanded") === "true";
    menuToggle.setAttribute("aria-expanded", String(!isExpanded));
    menuToggle.setAttribute("aria-label", isExpanded ? "Öppna meny" : "Stäng meny");
    siteNavigation.hidden = isExpanded;
  });

  siteNavigation.addEventListener("click", (event) => {
    if (event.target.closest("a")) {
      siteNavigation.hidden = true;
      menuToggle.setAttribute("aria-expanded", "false");
      menuToggle.setAttribute("aria-label", "Öppna meny");
    }
  });

  document.addEventListener("keydown", (event) => {
    if (event.key === "Escape" && !siteNavigation.hidden) {
      siteNavigation.hidden = true;
      menuToggle.setAttribute("aria-expanded", "false");
      menuToggle.setAttribute("aria-label", "Öppna meny");
      menuToggle.focus();
    }
  });

  renderEvent();
  updateBooking();
  loadPerformances();
  loadFoodReviews();
  updateOnScroll();
})();
