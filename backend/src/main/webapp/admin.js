(() => {
  /* ================================================================
     Gemensamt
     ================================================================ */
  const TOKEN = sessionStorage.getItem("admin_token");
  if (!TOKEN) {
    window.location.href = "admin-login.xhtml";
    return;
  }

  function api(path, opts = {}) {
    return fetch("api/" + path, {
      ...opts,
      headers: { "Content-Type": "application/json", Authorization: "Bearer " + TOKEN, ...(opts.headers || {}) }
    });
  }

  function multipartApi(path, opts = {}) {
    return fetch("api/" + path, {
      ...opts,
      headers: { Authorization: "Bearer " + TOKEN, ...(opts.headers || {}) }
    });
  }

  const navButtons = [...document.querySelectorAll("[data-admin-view]")];
  const views = [...document.querySelectorAll("[data-view]")];
  let performances = [];
  let reviews = [];
  let activeReviewType = "FOOD";
  let editingPerformanceId = null;
  const performanceForm = document.getElementById("performance-form");
  const qrObjectUrls = new Map();
  const dialog = document.getElementById("admin-dialog");
  const dialogForm = document.getElementById("admin-dialog-form");
  const dialogInput = document.getElementById("dialog-input");
  const dialogTitle = document.getElementById("dialog-title");
  const dialogLabel = document.getElementById("dialog-label");
  const purchaseAmountField = document.getElementById("purchase-amount-field");
  const purchaseAmountInput = document.getElementById("purchase-amount-input");
  let dialogAction = null;
  function showStatus(id, message) {
    const status = document.getElementById(id);
    status.textContent = message;
    status.hidden = false;
    setTimeout(() => { status.hidden = true; }, 4000);
  }

  /* ================================================================
     Schema – kopplat till databasen via REST API
     ================================================================ */
  let currentMonday = getMonday(new Date());
  let employees = [];
  let adminNotifications = [];
  const DAY_NAMES = ["Mån", "Tis", "Ons", "Tor", "Fre", "Lör", "Sön"];
  const SHIFT_TYPES = [
    { type: "DAY",     label: "Dagpass",    start: "10:00", end: "17:30", cssClass: "" },
    { type: "EVENING", label: "Kvällspass", start: "17:30", end: "23:30", cssClass: "evening" }
  ];

  function getMonday(d) {
    const date = new Date(d);
    const day = date.getDay();
    const diff = date.getDate() - day + (day === 0 ? -6 : 1);
    date.setDate(diff);
    date.setHours(0, 0, 0, 0);
    return date;
  }

  function addDays(d, n) {
    const r = new Date(d);
    r.setDate(r.getDate() + n);
    return r;
  }

  function isoDate(d) {
    const year = d.getFullYear();
    const month = String(d.getMonth() + 1).padStart(2, "0");
    const day = String(d.getDate()).padStart(2, "0");
    return `${year}-${month}-${day}`;
  }

  function getWeekNumber(d) {
    const date = new Date(Date.UTC(d.getFullYear(), d.getMonth(), d.getDate()));
    date.setUTCDate(date.getUTCDate() + 4 - (date.getUTCDay() || 7));
    const yearStart = new Date(Date.UTC(date.getUTCFullYear(), 0, 1));
    return Math.ceil(((date - yearStart) / 86400000 + 1) / 7);
  }

  async function loadEmployees() {
    try {
      const res = await api("admin/employees");
      if (!res.ok) {
        const data = await res.json().catch(() => ({}));
        throw new Error(data.error || `HTTP ${res.status}`);
      }
      employees = await res.json();
      renderStaff();
      return true;
    } catch (e) {
      const list = document.getElementById("staff-list");
      if (list) list.textContent = "Personal kunde inte hämtas.";
      showStatus("schedule-status", `Kunde inte hämta personal från API:t: ${e.message || "nätverksfel"}`);
      return false;
    }
  }

  function renderStaff() {
    const list = document.getElementById("staff-list");
    if (!list) return;

    const staff = employees.filter((employee) => employee.role !== "ADMIN");
    if (staff.length === 0) {
      const empty = document.createElement("p");
      empty.className = "staff-empty";
      empty.textContent = "Ingen personal har lagts till ännu.";
      list.replaceChildren(empty);
      return;
    }

    const rows = staff.map((employee) => {
      const row = document.createElement("div");
      row.className = "staff-row";
      row.setAttribute("role", "row");

      const name = document.createElement("span");
      name.setAttribute("role", "cell");
      name.textContent = employee.name || "";

      const email = document.createElement("span");
      email.setAttribute("role", "cell");
      email.textContent = employee.email || "";

      const role = document.createElement("span");
      role.setAttribute("role", "cell");
      role.textContent = employee.role === "MANAGER" ? "Manager" : "Servitör";

      const remove = document.createElement("button");
      remove.type = "button";
      remove.className = "button";
      remove.textContent = "Ta bort";
      remove.setAttribute("aria-label", `Ta bort ${employee.name || "personal"}`);
      remove.addEventListener("click", async () => {
        if (!confirm(`Ta bort ${employee.name || "personen"}? Kontot kan då inte längre användas i appen.`)) return;
        remove.disabled = true;
        try {
          const response = await api(`admin/employees/${encodeURIComponent(employee.id)}`, { method: "DELETE" });
          if (!response.ok) {
            const data = await response.json().catch(() => ({}));
            throw new Error(data.error || `HTTP ${response.status}`);
          }
          showStatus("staff-status", `${employee.name || "Personen"} har tagits bort.`);
          await loadEmployees();
        } catch (e) {
          showStatus("staff-status", e.message || "Personalen kunde inte tas bort.");
        } finally {
          remove.disabled = false;
        }
      });

      row.append(name, email, role, remove);
      return row;
    });
    list.replaceChildren(...rows);
  }

  function bindStaffManagement() {
    const addButton = document.getElementById("add-staff");
    const dialog = document.getElementById("staff-dialog");
    const form = document.getElementById("staff-form");
    const error = document.getElementById("staff-form-error");
    if (!addButton || !dialog || !form || !error) return;

    addButton.addEventListener("click", () => {
      error.textContent = "";
      dialog.showModal();
      document.getElementById("staff-name").focus();
    });
    document.getElementById("staff-dialog-cancel").addEventListener("click", () => dialog.close());

    form.addEventListener("submit", async (event) => {
      event.preventDefault();
      error.textContent = "";
      const submit = form.querySelector('button[type="submit"]');
      submit.disabled = true;
      try {
        const response = await api("admin/employees", {
          method: "POST",
          body: JSON.stringify({
            name: document.getElementById("staff-name").value.trim(),
            email: document.getElementById("staff-email").value.trim(),
            password: document.getElementById("staff-password").value
          })
        });
        if (!response.ok) {
          const data = await response.json().catch(() => ({}));
          throw new Error(data.error || `HTTP ${response.status}`);
        }
        dialog.close();
        form.reset();
        await loadEmployees();
        showStatus("staff-status", "Personalkontot skapades.");
      } catch (e) {
        error.textContent = e.message || "Personalkontot kunde inte skapas.";
      } finally {
        submit.disabled = false;
      }
    });
  }

  function renderAdminNotifications() {
    const container = document.getElementById("admin-notifications");
    const badge = document.getElementById("admin-notification-count");
    const unread = adminNotifications.filter((item) => !item.read).length;
    badge.textContent = unread ? String(unread) : "";
    badge.hidden = unread === 0;

    if (adminNotifications.length === 0) {
      const empty = document.createElement("p");
      empty.textContent = "Inga passnotiser ännu.";
      container.replaceChildren(empty);
      return;
    }

    const rows = adminNotifications.map((item) => {
      const row = document.createElement("article");
      row.style.cssText = "padding:14px 0;border-bottom:1px solid #e8e2d8";
      row.style.opacity = item.read ? "0.68" : "1";
      const title = document.createElement("strong");
      title.textContent = item.title;
      const body = document.createElement("p");
      body.textContent = item.body;
      const time = document.createElement("small");
      const date = new Date(item.createdAt);
      time.textContent = Number.isNaN(date.getTime()) ? "" : date.toLocaleString("sv-SE");
      row.append(title, body, time);
      return row;
    });
    container.replaceChildren(...rows);
    document.getElementById("mark-admin-notifications-read").disabled = unread === 0;
  }

  async function loadAdminNotifications() {
    try {
      const res = await api("admin/notifications");
      if (!res.ok) return;
      adminNotifications = await res.json();
      renderAdminNotifications();
    } catch (e) { /* try again on next refresh */ }
  }

  async function markAdminNotificationsRead() {
    const ids = adminNotifications.filter((item) => !item.read).map((item) => item.id);
    if (!ids.length) return;
    try {
      const res = await api("me/notifications/read", {
        method: "POST",
        body: JSON.stringify({ ids })
      });
      if (res.ok) loadAdminNotifications();
    } catch (e) { /* retain unread state until server confirms */ }
  }

  async function loadSchedule() {
    const from = isoDate(currentMonday);
    const to = isoDate(addDays(currentMonday, 6));
    const weekNr = getWeekNumber(currentMonday);
    document.getElementById("schedule-week").textContent = `Vecka ${weekNr} · Arbetspass`;

    let shifts;
    try {
      const res = await api(`admin/shifts?from=${from}&to=${to}`);
      if (!res.ok) {
        const data = await res.json().catch(() => ({}));
        showStatus("schedule-status", data.error || `Kunde inte hämta schema (HTTP ${res.status}).`);
        return;
      }
      shifts = await res.json();
    } catch (e) {
      showStatus("schedule-status", "Kunde inte nå schema-API:t. Kontrollera Payara och MySQL.");
      return;
    }

    renderScheduleGrid(shifts);
  }

  function normalizeScheduleType(type) {
    if (type === "LUNCH") return "DAY";
    if (type === "MIDDAG") return "EVENING";
    return type;
  }

  function renderScheduleGrid(shifts) {
    const grid = document.getElementById("schedule-grid");
    grid.replaceChildren();

    for (let dayIdx = 0; dayIdx < 7; dayIdx++) {
      const dayDate = addDays(currentMonday, dayIdx);
      const dateStr = isoDate(dayDate);
      const dayName = DAY_NAMES[dayIdx];

      const column = document.createElement("section");
      column.className = "schedule-day";
      column.setAttribute("aria-label", `${dayName}`);

      const heading = document.createElement("h3");
      heading.textContent = `${dayName} ${dayDate.getDate()}/${dayDate.getMonth() + 1}`;
      column.append(heading);

      for (const st of SHIFT_TYPES) {
        const dayShifts = shifts.filter(
          (s) => s.date === dateStr && normalizeScheduleType(s.type) === st.type
        );

        const card = document.createElement("div");
        card.className = `shift-card${st.cssClass ? " " + st.cssClass : ""}`;

        const title = document.createElement("strong");
        title.textContent = st.label;
        const hours = document.createElement("small");
        hours.textContent = `${st.start}–${st.end}`;

        const people = document.createElement("div");
        people.className = "shift-people";

        dayShifts.forEach((shift) => {
          people.append(createShiftPersonRow(shift));
        });

        const addBtn = document.createElement("button");
        addBtn.type = "button";
        addBtn.className = "button shift-add-btn";
        addBtn.textContent = "+ Lägg till person";
        addBtn.addEventListener("click", () => {
          openEmployeeSelect(dateStr, st.type, st.start, st.end);
        });

        card.append(title, hours, people, addBtn);
        column.append(card);
      }

      grid.append(column);
    }
  }

  function createShiftPersonRow(shift) {
    const row = document.createElement("div");
    row.className = "shift-person";

    const label = document.createElement("span");
    label.textContent = shift.employeeName || shift.employeeId;
    if (shift.status === "RELEASED") {
      label.style.opacity = "0.5";
      label.textContent += " (utlagd)";
    } else if (shift.status === "SWAPPED") {
      label.textContent += " (bytt)";
    }

    const remove = document.createElement("button");
    remove.type = "button";
    remove.textContent = "×";
    remove.setAttribute("aria-label", `Ta bort ${shift.employeeName || ""}`);
    remove.addEventListener("click", async () => {
      if (!confirm(`Ta bort ${shift.employeeName || "passet"}?`)) return;
      try {
        const res = await api(`admin/shifts/${shift.id}`, { method: "DELETE" });
        if (res.ok) {
          showStatus("schedule-status", "Passet borttaget.");
          loadSchedule();
        } else {
          const data = await res.json().catch(() => ({}));
          showStatus("schedule-status", data.error || "Kunde inte ta bort.");
        }
      } catch (e) {
        showStatus("schedule-status", "Nätverksfel.");
      }
    });

    row.append(label, remove);
    return row;
  }

  async function openEmployeeSelect(dateStr, type, start, end) {
    const sel = document.getElementById("shift-employee-dialog");
    const list = document.getElementById("shift-employee-list");
    const loading = document.createElement("p");
    loading.textContent = "Hämtar personal…";
    list.replaceChildren(loading);
    sel.showModal();

    if (!await loadEmployees()) {
      list.textContent = "Personal kunde inte hämtas. Kontrollera API-anslutningen.";
      return;
    }

    list.replaceChildren();
    const staffOnly = employees.filter((e) => e.role !== "ADMIN" && e.role !== "MANAGER");
    if (staffOnly.length === 0) {
      const p = document.createElement("p");
      p.textContent = "Inga anställda hittades.";
      list.append(p);
    }

    staffOnly.forEach((emp) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "button full-button";
      btn.textContent = emp.name;
      btn.style.marginBottom = "6px";
      btn.addEventListener("click", async () => {
        sel.close();
        try {
          const res = await api("admin/shifts", {
            method: "POST",
            body: JSON.stringify({ employeeId: emp.id, date: dateStr, type, start, end })
          });
          if (res.ok) {
            showStatus("schedule-status", `${emp.name} tilldelad.`);
            loadSchedule();
          } else {
            const data = await res.json().catch(() => ({}));
            showStatus("schedule-status", data.error || "Kunde inte skapa pass.");
          }
        } catch (e) {
          showStatus("schedule-status", "Nätverksfel.");
        }
      });
      list.append(btn);
    });

  }

  document.getElementById("mark-admin-notifications-read")
    .addEventListener("click", markAdminNotificationsRead);

  document.getElementById("shift-dialog-cancel").addEventListener("click", () => {
    document.getElementById("shift-employee-dialog").close();
  });

  document.getElementById("previous-week").addEventListener("click", () => {
    currentMonday = addDays(currentMonday, -7);
    loadSchedule();
  });
  document.getElementById("next-week").addEventListener("click", () => {
    currentMonday = addDays(currentMonday, 7);
    loadSchedule();
  });

  let dialogMode = "";
  let inventoryDialogPending = false;

  function updateInventoryStatus() {
    const status = document.getElementById("inventory-status");
    const message = document.getElementById("inventory-form:inventory-status-message");
    if (status && message) {
      status.hidden = !message.textContent.trim();
    }
  }

  window.inventoryAjaxStatus = (data) => {
    if (data.status === "success") {
      updateInventoryStatus();
      if (inventoryDialogPending) {
        dialog.close();
        inventoryDialogPending = false;
      }
    }
  };
  updateInventoryStatus();

  window.menuAjaxStatus = (data) => {
    if (data.status === "success") {
      const status = document.getElementById("dinner-status");
      const message = document.getElementById("menu-form:dinner-status-message");
      if (status) {
        status.hidden = !message || !message.textContent.trim();
      }
    }
  };

  window.lunchAjaxStatus = (data) => {
    if (data.status === "success") {
      const status = document.getElementById("lunch-status");
      const message = document.getElementById("menu-form:lunch-status-message");
      if (status) {
        status.hidden = !message || !message.textContent.trim();
      }
    }
  };

  window.openCreateDishAjaxStatus = (data) => {
    if (data.status === "success") {
      window.menuAjaxStatus(data);
      document.getElementById("create-dish-dialog").showModal();
    }
  };

  window.createDishAjaxStatus = (data) => {
    if (data.status === "success") {
      window.menuAjaxStatus(data);
      const saved = document.getElementById("menu-form:dish-created-result");
      if (saved && saved.textContent.trim() === "true") {
        const recipeDialog = document.getElementById("recipe-dialog");
        const createDialog = document.getElementById("create-dish-dialog");
        if (recipeDialog.open) {
          recipeDialog.close();
        }
        createDialog.close();
      }
    }
  };

  window.openCreateLunchDishAjaxStatus = (data) => {
    if (data.status === "success") {
      window.lunchAjaxStatus(data);
      document.getElementById("create-lunch-dish-dialog").showModal();
    }
  };

  window.createLunchDishAjaxStatus = (data) => {
    if (data.status === "success") {
      window.lunchAjaxStatus(data);
      const saved = document.getElementById("menu-form:lunch-dish-created-result");
      if (saved && saved.textContent.trim() === "true") {
        document.getElementById("create-lunch-dish-dialog").close();
      }
    }
  };

  window.closeRecipeDialogAjaxStatus = (data) => {
    if (data.status === "success") {
      const messages = document.getElementById("menu-form:recipe-messages");
      if (!messages || !messages.textContent.trim()) {
        document.getElementById("recipe-dialog").close();
      }
    }
  };

  window.openRecipeDialog = () => document.getElementById("recipe-dialog").showModal();


  function renderPerformances() {
    const container = document.getElementById("performances");
    if (performances.length === 0) {
      const empty = document.createElement("p");
      empty.className = "staff-empty";
      empty.textContent = "Inga uppträdanden är bokade ännu.";
      container.replaceChildren(empty);
      return;
    }

    container.replaceChildren(...performances.map((performance) => {
      const row = document.createElement("article");
      row.className = "performance-row";

      const date = document.createElement("div");
      date.className = "performance-date";
      const dateParts = String(performance.startsAt || "").split("T");
      const dateText = document.createElement("span");
      const dateValue = new Date((dateParts[0] || "") + "T12:00:00");
      dateText.textContent = Number.isNaN(dateValue.getTime())
        ? dateParts[0] || ""
        : dateValue.toLocaleDateString("sv-SE", { day: "numeric", month: "short", year: "numeric" });
      const time = document.createElement("small");
      time.textContent = (dateParts[1] || "").slice(0, 5);
      date.append(dateText, time);

      const info = document.createElement("div");
      info.className = "performance-name";
      const name = document.createElement("strong");
      name.textContent = performance.bandName || "Uppträdande";
      info.append(name);
      if (performance.description) {
        const description = document.createElement("small");
        description.textContent = performance.description;
        info.append(description);
      }
      const rating = document.createElement("small");
      rating.className = "performance-rating";
      rating.textContent = performance.reviewCount
        ? "Snitt " + Number(performance.averageRating).toFixed(1) + " · " + performance.reviewCount + " recensioner"
        : "Inga recensioner ännu";
      info.append(rating);
      if (performance.imagePath) {
        const image = document.createElement("img");
        image.className = "performance-thumb";
        image.src = performance.imagePath;
        image.alt = "Bild för " + (performance.bandName || "uppträdandet");
        image.loading = "lazy";
        info.append(image);
      }

      const edit = document.createElement("button");
      edit.type = "button";
      edit.className = "button";
      edit.textContent = "Redigera";
      edit.addEventListener("click", () => openPerformanceForm(performance));

      const remove = document.createElement("button");
      remove.type = "button";
      remove.className = "button";
      remove.textContent = "Ta bort";
      remove.addEventListener("click", async () => {
        if (!window.confirm("Ta bort uppträdandet och dess musikrecensioner?")) return;
        try {
          const response = await api("admin/performances/" + encodeURIComponent(performance.id), {
            method: "DELETE"
          });
          if (!response.ok) throw new Error(await responseMessage(response, "Uppträdandet kunde inte tas bort."));
          showStatus("music-status", "Uppträdandet har tagits bort.");
          await loadPerformances();
        } catch (error) {
          showStatus("music-status", error.message || "Uppträdandet kunde inte tas bort.");
        }
      });

      row.append(date, info, edit, remove);
      return row;
    }));
  }

  function renderReviews() {
    const container = document.getElementById("reviews");
    if (reviews.length === 0) {
      const empty = document.createElement("p");
      empty.className = "staff-empty";
      empty.textContent = "Inga recensioner i den här fliken.";
      container.replaceChildren(empty);
      return;
    }

    container.replaceChildren(...reviews.map((review) => {
      const row = document.createElement("article");
      row.className = "review-row";

      const content = document.createElement("div");
      content.className = "review-content";
      const heading = document.createElement("strong");
      heading.textContent = (review.guestName || "Anonym gäst")
        + (review.bandName ? " · " + review.bandName : "");
      const stars = document.createElement("span");
      stars.className = "review-stars";
      stars.setAttribute("aria-label", review.rating + " av 5 stjärnor");
      stars.textContent = "★".repeat(Math.max(0, Math.min(5, Number(review.rating) || 0)))
        + "☆".repeat(Math.max(0, 5 - (Number(review.rating) || 0)));
      const meta = document.createElement("small");
      meta.className = "review-meta";
      const created = review.createdAt ? new Date(review.createdAt.replace(" ", "T")) : null;
      meta.textContent = (created && !Number.isNaN(created.getTime())
        ? created.toLocaleString("sv-SE") + " · " : "")
        + (review.status === "VISIBLE" ? "Synlig" : "Dold");
      content.append(heading, stars, meta);
      if (review.comment) {
        const comment = document.createElement("p");
        comment.textContent = review.comment;
        content.append(comment);
      }
      if (review.imagePath) {
        const image = document.createElement("img");
        image.className = "review-image";
        image.src = review.imagePath;
        image.alt = "Bild som bifogats recensionen";
        image.loading = "lazy";
        content.append(image);
      }

      const actions = document.createElement("div");
      actions.className = "review-actions";
      const toggle = document.createElement("button");
      toggle.type = "button";
      toggle.className = "button";
      toggle.textContent = review.status === "VISIBLE" ? "Dölj" : "Visa";
      toggle.addEventListener("click", async () => {
        const nextStatus = review.status === "VISIBLE" ? "HIDDEN" : "VISIBLE";
        try {
          const response = await api("admin/reviews/" + encodeURIComponent(review.id), {
            method: "PATCH",
            body: JSON.stringify({ status: nextStatus })
          });
          if (!response.ok) throw new Error(await responseMessage(response, "Recensionens status kunde inte ändras."));
          await loadReviews(activeReviewType);
        } catch (error) {
          showStatus("music-status", error.message || "Recensionens status kunde inte ändras.");
        }
      });

      const remove = document.createElement("button");
      remove.type = "button";
      remove.className = "button";
      remove.textContent = "Ta bort";
      remove.addEventListener("click", async () => {
        if (!window.confirm("Ta bort recensionen permanent?")) return;
        try {
          const response = await api("admin/reviews/" + encodeURIComponent(review.id), {
            method: "DELETE"
          });
          if (!response.ok) throw new Error(await responseMessage(response, "Recensionen kunde inte tas bort."));
          await loadReviews(activeReviewType);
        } catch (error) {
          showStatus("music-status", error.message || "Recensionen kunde inte tas bort.");
        }
      });
      actions.append(toggle, remove);
      row.append(content, actions);
      return row;
    }));
  }

  async function responseMessage(response, fallback) {
    try {
      const body = await response.json();
      return body.error || fallback;
    } catch (_) {
      return fallback;
    }
  }

  async function loadPerformances() {
    try {
      const response = await api("admin/performances");
      if (response.status === 401 || response.status === 403) {
        sessionStorage.removeItem("admin_token");
        window.location.href = "admin-login.xhtml";
        return;
      }
      if (!response.ok) throw new Error(await responseMessage(response, "Uppträdandena kunde inte hämtas."));
      performances = await response.json();
      renderPerformances();
    } catch (error) {
      showStatus("music-status", error.message || "Uppträdandena kunde inte hämtas.");
    }
  }

  async function loadReviews(type) {
    activeReviewType = type;
    document.querySelectorAll("[data-review-type]").forEach((button) => {
      const selected = button.dataset.reviewType === type;
      button.classList.toggle("is-active", selected);
      button.setAttribute("aria-selected", String(selected));
    });
    try {
      const response = await api("admin/reviews?type=" + encodeURIComponent(type));
      if (response.status === 401 || response.status === 403) {
        sessionStorage.removeItem("admin_token");
        window.location.href = "admin-login.xhtml";
        return;
      }
      if (!response.ok) throw new Error(await responseMessage(response, "Recensionerna kunde inte hämtas."));
      reviews = await response.json();
      renderReviews();
    } catch (error) {
      showStatus("music-status", error.message || "Recensionerna kunde inte hämtas.");
    }
  }

  function openPerformanceForm(performance = null) {
    editingPerformanceId = performance ? performance.id : null;
    document.getElementById("performance-form-title").textContent =
      performance ? "Redigera uppträdande" : "Boka uppträdande";
    performanceForm.elements.name.value = performance ? performance.bandName || "" : "";
    performanceForm.elements.description.value = performance ? performance.description || "" : "";
    if (performance && performance.startsAt) {
      const parts = performance.startsAt.split("T");
      performanceForm.elements.date.value = parts[0] || "";
      performanceForm.elements.time.value = (parts[1] || "").slice(0, 5);
    } else {
      performanceForm.reset();
    }
    performanceForm.hidden = false;
    document.getElementById("add-performance").hidden = true;
    performanceForm.elements.name.focus();
  }

  async function loadQrPreview(type) {
    const lower = type.toLowerCase();
    const image = document.getElementById("qr-" + lower + "-image");
    const address = document.getElementById("qr-" + lower + "-url");
    try {
      const response = await api("admin/review-qr.png?type=" + encodeURIComponent(type), {
        headers: { Accept: "image/png, application/json" }
      });
      if (response.status === 401 || response.status === 403) {
        sessionStorage.removeItem("admin_token");
        window.location.href = "admin-login.xhtml";
        return;
      }
      if (!response.ok) throw new Error(await responseMessage(response, "QR-koden kunde inte hämtas."));
      const previous = qrObjectUrls.get(type);
      if (previous) URL.revokeObjectURL(previous);
      const objectUrl = URL.createObjectURL(await response.blob());
      qrObjectUrls.set(type, objectUrl);
      image.src = objectUrl;
      image.hidden = false;
      const menuImage = document.getElementById("menu-qr-" + lower);
      if (menuImage) menuImage.src = objectUrl;
      const printBlock = document.getElementById("menu-print-qr");
      if (printBlock) printBlock.classList.add("has-qr");
      address.textContent = response.headers.get("X-Review-Url") || "";
    } catch (error) {
      address.textContent = error.message || "QR-koden kunde inte hämtas.";
    }
  }

  async function rotateQr(type) {
    if (!window.confirm("Den gamla QR-koden slutar fungera. Byt nyckel och skapa nya utskrifter?")) return;
    try {
      const response = await api("admin/review-qr/rotate?type=" + encodeURIComponent(type), {
        method: "POST",
        body: "{}"
      });
      if (!response.ok) throw new Error(await responseMessage(response, "QR-nyckeln kunde inte bytas."));
      await loadQrPreview(type);
      showStatus("music-status", "QR-nyckeln har bytts. Skriv ut den nya koden.");
    } catch (error) {
      showStatus("music-status", error.message || "QR-nyckeln kunde inte bytas.");
    }
  }



  function openDialog(title, label, value, action, mode = "") {
    dialogTitle.textContent = title;
    dialogLabel.textContent = label;
    dialogInput.value = value || "";
    dialogAction = action;
    dialogMode = mode;
    purchaseAmountField.hidden = mode !== "purchase";
    purchaseAmountInput.required = mode === "purchase";
    purchaseAmountInput.value = "";
    dialog.showModal();
    dialogInput.focus();
  }

  /* ================================================================
     Navigering
     ================================================================ */
  function submitInventoryDialog(name, amount) {
    const nameField = document.getElementById("inventory-dialog-form:ingredient-name");
    const amountField = document.getElementById("inventory-dialog-form:purchase-amount");
    const buttonId = dialogMode === "ingredient"
      ? "inventory-dialog-form:add-ingredient"
      : "inventory-dialog-form:add-purchase";
    const submitButton = document.getElementById(buttonId);
    if (!nameField || !amountField || !submitButton) {
      return;
    }
    nameField.value = name;
    amountField.value = amount || "";
    inventoryDialogPending = true;
    submitButton.click();
  }

  navButtons.forEach((button) => {
    button.addEventListener("click", () => {
      navButtons.forEach((item) => item.classList.toggle("is-active", item === button));
      views.forEach((view) => {
        const active = view.dataset.view === button.dataset.adminView;
        view.hidden = !active;
        view.classList.toggle("is-visible", active);
      });
      if (button.dataset.adminView === "schedule") {
        loadSchedule();
      } else if (button.dataset.adminView === "staff") {
        loadEmployees();
      } else if (button.dataset.adminView === "notifications") {
        loadAdminNotifications();
      }
    });
  });

  document.getElementById("preview-dinner").addEventListener("click", () => {
    const status = document.getElementById("dinner-status");
    const message = document.getElementById("menu-form:dinner-status-message");
    message.textContent = "Förhandsvisning av middagsmenyn är redo.";
    status.hidden = false;
  });

  document.getElementById("print-dinner").addEventListener("click", () => window.print());

  document.getElementById("add-ingredient").addEventListener("click", () => {
    openDialog("Lägg till ingrediens", "Ingrediens", "",
      (name) => submitInventoryDialog(name, ""), "ingredient");
  });
  document.getElementById("add-shopping-item").addEventListener("click", () => {
    openDialog("Lägg till vara", "Vara", "",
      (name, amount) => submitInventoryDialog(name, amount), "purchase");
  });

  document.getElementById("add-performance").addEventListener("click", () => openPerformanceForm());
  document.getElementById("cancel-performance").addEventListener("click", () => {
    performanceForm.reset();
    performanceForm.hidden = true;
    document.getElementById("add-performance").hidden = false;
    editingPerformanceId = null;
  });

  performanceForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    const method = editingPerformanceId ? "PUT" : "POST";
    const path = "admin/performances" + (editingPerformanceId
      ? "/" + encodeURIComponent(editingPerformanceId) : "");
    try {
      const response = await multipartApi(path, {
        method,
        body: new FormData(performanceForm)
      });
      if (!response.ok) throw new Error(await responseMessage(response, "Uppträdandet kunde inte sparas."));
      performanceForm.reset();
      performanceForm.hidden = true;
      document.getElementById("add-performance").hidden = false;
      editingPerformanceId = null;
      showStatus("music-status", "Uppträdandet har sparats.");
      await loadPerformances();
    } catch (error) {
      showStatus("music-status", error.message || "Uppträdandet kunde inte sparas.");
    }
  });

  document.querySelectorAll("[data-review-type]").forEach((button) => {
    button.addEventListener("click", () => loadReviews(button.dataset.reviewType));
  });
  document.querySelectorAll("[data-rotate-qr]").forEach((button) => {
    button.addEventListener("click", () => rotateQr(button.dataset.rotateQr));
  });

  dialogForm.addEventListener("submit", (event) => {
    event.preventDefault();
    const value = dialogInput.value.trim();
    if (value && dialogAction) {
      if (dialogMode === "purchase" && !purchaseAmountInput.checkValidity()) {
        purchaseAmountInput.reportValidity();
        return;
      }
      dialogAction(value, purchaseAmountInput.value);
      if (dialogMode === "ingredient" || dialogMode === "purchase") {
        return;
      }
    }
    dialog.close();
  });
  document.getElementById("dialog-cancel").addEventListener("click", () => dialog.close());

  /* ================================================================
     Admin-användarnamn
     ================================================================ */
  const adminUser = document.querySelector(".admin-user");
  if (adminUser) {
    adminUser.textContent = sessionStorage.getItem("admin_name") || "Administratör";
  }

  /* ================================================================
     Init
     ================================================================ */
  loadPerformances();
  loadReviews("FOOD");
  loadQrPreview("FOOD");
  loadQrPreview("MUSIC");
  bindStaffManagement();
  loadEmployees();
  loadAdminNotifications();
  setInterval(loadAdminNotifications, 15000);
})();
