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
  const eventDetails = document.getElementById("event-details");
  const reviewDetails = document.getElementById("review-details");
  const showReview = document.getElementById("show-review");
  const hideReview = document.getElementById("hide-review");
  const bookingProgress = document.querySelector(".booking-progress");
  const bookingSteps = [...document.querySelectorAll("[data-booking-step]")];
  const bookingBack = document.getElementById("booking-back");
  const bookingNext = document.getElementById("booking-next");
  const guestCount = document.getElementById("guest-count");
  const decreaseGuests = document.getElementById("decrease-guests");
  const increaseGuests = document.getElementById("increase-guests");
  const dateButtons = [...document.querySelectorAll("[data-date]")];
  const timePicker = document.getElementById("time-picker");
  const timeButtons = [...document.querySelectorAll(".time-options button")];
  const chooseDateHint = document.getElementById("choose-date-hint");
  const contactButtons = [...document.querySelectorAll("[data-contact-method]")];
  const contactInput = document.getElementById("contact-input");
  const contactLabel = document.getElementById("contact-label");
  const confirmationHint = document.getElementById("confirmation-hint");
  const bookingSummary = document.getElementById("booking-summary");
  const bookingResult = document.getElementById("booking-result");
  const events = [
    {
      title: "TIDIGARE UPPTRÄDANDE",
      name: "The Midnight Quartet",
      date: "25 november",
      hasReview: true
    },
    {
      title: "DAGENS LIVEBAND",
      name: "Bandets namn",
      date: "Speltid meddelas",
      hasReview: false
    },
    {
      title: "KOMMANDE UPPTRÄDANDE",
      name: "Soul Collective",
      date: "27 november · 19:00",
      hasReview: false
    }
  ];
  let selectedEvent = 1;
  let showingReview = false;
  let bookingStep = 1;
  let guests = 2;
  let selectedDate = "";
  let selectedTime = "";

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

  function renderEvent() {
    const event = events[selectedEvent];
    entertainmentTitle.textContent = showingReview ? "GÄSTERNAS RECENSIONER" : event.title;
    eventName.textContent = event.name;
    eventDate.textContent = event.date;
    eventDetails.hidden = showingReview;
    reviewDetails.hidden = !showingReview;
    showReview.hidden = !event.hasReview || showingReview;
    eventNavigation.hidden = false;

    eventButtons.forEach((button) => {
      const active = Number(button.dataset.eventIndex) === selectedEvent;
      if (active) {
        button.setAttribute("aria-current", "true");
      } else {
        button.removeAttribute("aria-current");
      }
    });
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
    bookingNext.textContent = bookingStep === 3 ? "BEKRÄFTA BOKNING" : "FORTSÄTT";
    bookingNext.disabled = bookingStep === 2
      ? !selectedDate || !selectedTime
      : bookingStep === 3
        ? !contactInput.checkValidity()
        : false;
    bookingResult.hidden = true;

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
      : "Bekräftelse skickas via sms";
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

  dateButtons.forEach((button) => {
    button.addEventListener("click", () => {
      selectedDate = button.dataset.date;
      selectedTime = "";
      dateButtons.forEach((dateButton) => {
        dateButton.setAttribute("aria-pressed", String(dateButton === button));
      });
      timeButtons.forEach((timeButton) => timeButton.removeAttribute("aria-pressed"));
      timePicker.hidden = false;
      chooseDateHint.hidden = true;
      updateBooking();
    });
  });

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

  bookingBack.addEventListener("click", () => {
    if (bookingStep > 1) {
      bookingStep -= 1;
      updateBooking();
    }
  });

  bookingNext.addEventListener("click", () => {
    if (bookingStep < 3) {
      bookingStep += 1;
      updateBooking();
      return;
    }
    if (!contactInput.reportValidity()) {
      return;
    }
    bookingResult.hidden = false;
    confirmationHint.hidden = true;
    bookingNext.disabled = true;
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
  updateOnScroll();
})();
