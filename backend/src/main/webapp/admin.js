(() => {
  const navButtons = [...document.querySelectorAll("[data-admin-view]")];
  const views = [...document.querySelectorAll("[data-view]")];
  const performances = [
    { date: "5 dec 2026", day: "Lördag · 19:00", name: "The Midnight Quartet" },
    { date: "9 dec 2026", day: "Onsdag · 19:00", name: "Northern Lights" },
    { date: "25 dec 2026", day: "Fredag · 19:00", name: "Blue Note Trio" }
  ];
  const reviews = ["Fantastisk musik och mysig atmosfär!", "Vi kommer definitivt tillbaka."];
  const dialog = document.getElementById("admin-dialog");
  const dialogForm = document.getElementById("admin-dialog-form");
  const dialogInput = document.getElementById("dialog-input");
  const dialogTitle = document.getElementById("dialog-title");
  const dialogLabel = document.getElementById("dialog-label");
  const purchaseAmountField = document.getElementById("purchase-amount-field");
  const purchaseAmountInput = document.getElementById("purchase-amount-input");
  let dialogAction = null;
  let dialogMode = "";
  let inventoryDialogPending = false;
  let menuType = "dinner";
  let selectedDay = "Ons 2";
  let week = 49;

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

  function showStatus(id, message) {
    const status = document.getElementById(id);
    const menuMessage = id === "menu-status"
      ? document.getElementById("menu-form:menu-status-message")
      : null;
    if (menuMessage) {
      menuMessage.textContent = message;
    } else {
      status.textContent = message;
    }
    status.hidden = false;
  }

  window.menuAjaxStatus = (data) => {
    if (data.status === "success") {
      const status = document.getElementById("menu-status");
      const message = document.getElementById("menu-form:menu-status-message");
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
    container.replaceChildren(...performances.map((performance, index) => {
      const row = document.createElement("article");
      row.className = "performance-row";
      const date = document.createElement("div");
      date.className = "performance-date";
      const dateText = document.createElement("span");
      dateText.textContent = performance.date;
      const day = document.createElement("small");
      day.textContent = performance.day;
      date.append(dateText, day);
      const name = document.createElement("span");
      name.textContent = performance.name;
      const edit = document.createElement("button");
      edit.type = "button";
      edit.className = "button";
      edit.textContent = "Redigera";
      edit.addEventListener("click", () => openDialog(
        "Redigera uppträdande",
        "Bandets namn",
        performance.name,
        (value) => { performance.name = value; renderPerformances(); }
      ));
      const remove = document.createElement("button");
      remove.type = "button";
      remove.className = "button";
      remove.textContent = "Ta bort";
      remove.addEventListener("click", () => {
        performances.splice(index, 1);
        renderPerformances();
      });
      row.append(date, name, edit, remove);
      return row;
    }));
  }

  function renderReviews() {
    const container = document.getElementById("reviews");
    container.replaceChildren(...reviews.map((review, index) => {
      const row = document.createElement("div");
      row.className = "review-row";
      const text = document.createElement("span");
      text.textContent = review;
      const remove = document.createElement("button");
      remove.type = "button";
      remove.className = "button";
      remove.textContent = "Ta bort";
      remove.addEventListener("click", () => {
        reviews.splice(index, 1);
        renderReviews();
      });
      row.append(text, remove);
      return row;
    }));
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
    });
  });

  document.querySelectorAll("[data-menu-type]").forEach((button) => {
    button.addEventListener("click", () => {
      menuType = button.dataset.menuType;
      document.querySelectorAll("[data-menu-type]").forEach((tab) => {
        const selected = tab === button;
        tab.classList.toggle("is-selected", selected);
        tab.setAttribute("aria-selected", String(selected));
      });
      const lunch = menuType === "lunch";
      document.querySelector(".lunch-week-selector").hidden = !lunch;
      document.querySelector(".dish-categories").hidden = lunch;
      document.getElementById("lunch-menu-content").hidden = !lunch;
      document.getElementById("add-lunch-dish").hidden = !lunch;
      document.getElementById("dinner-actions").hidden = lunch;
      document.getElementById("lunch-actions").hidden = !lunch;
      document.getElementById("active-menu-title").textContent = lunch
        ? `Lunch · ${selectedDay}`
        : "Middagsmeny · À la carte";
    });
  });

  document.querySelectorAll(".week-days button").forEach((button) => {
    button.addEventListener("click", () => {
      selectedDay = button.textContent;
      document.querySelectorAll(".week-days button").forEach((day) => {
        day.classList.toggle("is-selected", day === button);
      });
      document.getElementById("active-menu-title").textContent = `Lunch · ${selectedDay}`;
    });
  });

  document.getElementById("add-lunch-dish").addEventListener("click", () => {
    showStatus("menu-status", "Välj en sparad rätt för att lägga till den i menyn.");
  });

  document.getElementById("preview-dinner").addEventListener("click", () => {
    showStatus("menu-status", "Förhandsvisning av middagsmenyn är redo.");
  });
  document.getElementById("preview-lunch").addEventListener("click", () => {
    showStatus("menu-status", `Förhandsvisning för ${selectedDay} är redo.`);
  });

  document.getElementById("previous-week").addEventListener("click", () => {
    week -= 1;
    document.getElementById("schedule-week").textContent = `Vecka ${week} · Arbetspass`;
  });
  document.getElementById("next-week").addEventListener("click", () => {
    week += 1;
    document.getElementById("schedule-week").textContent = `Vecka ${week} · Arbetspass`;
  });

  const schedule = [
    { day: "Mån", shifts: ["Dagpass", "Kvällspass"] },
    { day: "Tis", shifts: ["Dagpass", "Kvällspass"] },
    { day: "Ons", shifts: ["Dagpass", "Kvällspass"] },
    { day: "Tor", shifts: ["Dagpass", "Kvällspass"] },
    { day: "Fre", shifts: ["Dagpass", "Kvällspass"] },
    { day: "Lör", shifts: ["Dagpass", "Kvällspass"] },
    { day: "Sön", shifts: ["Dagpass", "Kvällspass"] }
  ];

  document.getElementById("schedule-grid").replaceChildren(...schedule.map(({ day, shifts }) => {
    const column = document.createElement("section");
    column.className = "schedule-day";
    column.setAttribute("aria-label", `${day}, dag- och kvällspass`);
    const heading = document.createElement("h3");
    heading.textContent = day;
    column.append(heading);
    shifts.forEach((shift) => {
      const isEvening = shift === "Kvällspass";
      const card = document.createElement("div");
      card.className = `shift-card${isEvening ? " evening" : ""}`;
      const title = document.createElement("strong");
      title.textContent = shift;
      const hours = document.createElement("small");
      hours.textContent = isEvening ? "17:30–23:30" : "10:00–17:30";
      const people = document.createElement("div");
      people.className = "shift-people";
      for (let person = 0; person < 2; person += 1) {
        const row = document.createElement("div");
        row.className = "shift-person";
        const label = document.createElement("button");
        label.type = "button";
        label.textContent = "+ Välj person";
        label.addEventListener("click", () => openDialog(
          "Välj personal",
          "Namn",
          "",
          (name) => { label.textContent = name; }
        ));
        const remove = document.createElement("button");
        remove.type = "button";
        remove.textContent = "−";
        remove.setAttribute("aria-label", `Ta bort person från ${day} ${shift}`);
        remove.addEventListener("click", () => row.remove());
        row.append(label, remove);
        people.append(row);
      }
      card.append(title, hours, people);
      column.append(card);
    });
    return column;
  }));

  document.getElementById("add-ingredient").addEventListener("click", () => {
    openDialog("Lägg till ingrediens", "Ingrediens", "",
      (name) => submitInventoryDialog(name, ""), "ingredient");
  });
  document.getElementById("add-shopping-item").addEventListener("click", () => {
    openDialog("Lägg till vara", "Vara", "",
      (name, amount) => submitInventoryDialog(name, amount), "purchase");
  });

  document.getElementById("add-performance").addEventListener("click", () => {
    openDialog("Boka uppträdande", "Bandets namn", "", (name) => {
      performances.push({ date: "Nytt datum", day: "Tid meddelas", name });
      renderPerformances();
    });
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

  renderPerformances();
  renderReviews();
})();
